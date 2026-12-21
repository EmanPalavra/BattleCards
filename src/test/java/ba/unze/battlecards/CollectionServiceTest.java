package ba.unze.battlecards;
import ba.unze.battlecards.model.*;
import ba.unze.battlecards.repository.*;
import ba.unze.battlecards.service.CollectionService;
import org.junit.jupiter.api.Test;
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
        var entry=new Card("Test card","Fire",Rarity.COMMON,30,45,"Test",0);
        when(accounts.findForUpdate("test")).thenReturn(Optional.of(account));
        when(packs.findById(1L)).thenReturn(Optional.of(new Pack("Origins","Test",100,2)));
        when(cards.findAll()).thenReturn(List.of(entry));
        when(inventory.findByAccountIdAndCardId(null,null)).thenReturn(Optional.empty());
        var service=new CollectionService(accounts,cards,packs,inventory,history);
        assertEquals(2,service.openPack("test",1L).size());
        assertEquals(400,account.getCoins());
        verify(inventory,times(2)).save(any(UserCard.class));
        verify(history).save(any(PackOpening.class));
    }
    @Test void cannotOverspend(){
        var account=new UserAccount("test","hash","USER");
        assertThrows(IllegalArgumentException.class,()->account.spend(501));
        assertEquals(500,account.getCoins());
    }
}
