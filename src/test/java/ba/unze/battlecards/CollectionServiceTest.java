package ba.unze.battlecards;
import ba.unze.battlecards.model.*;
import ba.unze.battlecards.repository.*;
import ba.unze.battlecards.service.CollectionService;
import ba.unze.battlecards.service.BoosterDraw;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
class CollectionServiceTest {
    @Test void openingCostsCoinsAndAddsCards(){
        var accounts=mock(UserAccountRepository.class);
        var cards=mock(CardRepository.class);
        var packs=mock(PackRepository.class);
        var inventory=mock(UserCardRepository.class);
        var history=mock(PackOpeningRepository.class);
        var account=new UserAccount("test","hash","USER");
        var catalogue = Arrays.stream(Rarity.values()).map(rarity -> card(rarity.ordinal() + 1, rarity)).toList();
        when(accounts.findForUpdate("test")).thenReturn(Optional.of(account));
        when(packs.findById(1L)).thenReturn(Optional.of(new Pack("Origins","Test",100,2)));
        when(cards.findActive()).thenReturn(catalogue);
        when(inventory.save(any(UserCard.class))).thenAnswer(call -> call.getArgument(0));
        var service=new CollectionService(accounts,cards,packs,inventory,history,
            new BoosterDraw("10000,0,0,0,0,0"));
        var drawn = service.openPack("test",1L,UUID.randomUUID());
        assertEquals(2,drawn.pulls().size());
        assertEquals(Rarity.COMMON, drawn.pulls().getFirst().card().getRarity());
        assertNotEquals(Rarity.COMMON, drawn.pulls().getLast().card().getRarity());
        assertEquals(400,account.getCoins());
        verify(inventory,times(2)).save(any(UserCard.class));
        var captured = org.mockito.ArgumentCaptor.forClass(PackOpening.class);
        verify(history).save(captured.capture());
        assertEquals(2, captured.getValue().getItems().size());
        assertEquals(1, captured.getValue().getItems().getFirst().getSlot());
        assertEquals(drawn.pulls().getFirst().card().getName(), captured.getValue().getItems().getFirst().getCardName());
    }

    @Test void marksOnlyTheFirstCopyAndPaysMilestonesOnce() {
        var accounts = mock(UserAccountRepository.class);
        var cards = mock(CardRepository.class);
        var packs = mock(PackRepository.class);
        var inventory = mock(UserCardRepository.class);
        var history = mock(PackOpeningRepository.class);
        var user = new UserAccount("test", "hash", "USER");
        var owned = new ArrayList<UserCard>();
        for (int id = 1; id <= 8; id++) owned.add(new UserCard(user, card(id, Rarity.COMMON)));
        when(accounts.findForUpdate("test")).thenReturn(Optional.of(user));
        when(cards.findActive()).thenReturn(List.of(card(9, Rarity.COMMON), card(10, Rarity.ASTRAL_RARE)));
        when(packs.findById(1L)).thenReturn(Optional.of(new Pack("Test", "Test", 90, 5)));
        when(inventory.findCollection("test")).thenReturn(owned);
        when(inventory.save(any(UserCard.class))).thenAnswer(call -> {
            UserCard entry = call.getArgument(0);
            owned.add(entry);
            return entry;
        });
        var service = new CollectionService(accounts, cards, packs, inventory, history,
            new BoosterDraw("0,0,0,0,0,10000"));

        var first = service.openPack("test", 1L, UUID.randomUUID());
        assertEquals(List.of(true, false, false, false, true),
            first.pulls().stream().map(CollectionService.Pull::newCard).toList());
        assertEquals(List.of(1, 2, 3, 4, 1), first.pulls().stream().map(CollectionService.Pull::copies).toList());
        assertEquals(List.of(CollectionMilestone.TEN_CARDS, CollectionMilestone.FIRST_ASTRAL), first.rewards());
        assertEquals(860, user.getCoins());

        var second = service.openPack("test", 1L, UUID.randomUUID());
        assertEquals(0, second.getNewCount());
        assertEquals(5, second.pulls().getFirst().copies());
        assertTrue(second.rewards().isEmpty());
        assertEquals(770, user.getCoins());
    }

    private static Card card(long id, Rarity rarity) {
        Card card = new Card("Test " + id, "Fire", rarity, 30, 45, "Test", 0);
        ReflectionTestUtils.setField(card, "id", id);
        return card;
    }
    @Test void cannotOverspend(){
        var account=new UserAccount("test","hash","USER");
        assertThrows(IllegalArgumentException.class,()->account.spend(501));
        assertEquals(500,account.getCoins());
    }
}
