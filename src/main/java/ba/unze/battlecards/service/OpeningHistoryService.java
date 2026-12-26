package ba.unze.battlecards.service;

import ba.unze.battlecards.model.PackOpening;
import ba.unze.battlecards.model.PackOpeningItem;
import ba.unze.battlecards.repository.PackOpeningItemRepository;
import ba.unze.battlecards.repository.PackOpeningRepository;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class OpeningHistoryService {
    private final PackOpeningRepository openings;
    private final PackOpeningItemRepository items;

    public OpeningHistoryService(PackOpeningRepository openings, PackOpeningItemRepository items) {
        this.openings = openings;
        this.items = items;
    }

    @Transactional(readOnly = true)
    public Page<HistoryEntry> history(String username, int page) {
        var result = PageSupport.fetch(page, 20,
            pageable -> openings.findByAccountUsernameOrderByOpenedAtDescIdDesc(username, pageable));
        var ids = result.getContent().stream().map(PackOpening::getId).toList();
        // Fetch pulls for the page in one query rather than triggering a query per opening.
        Map<Long, List<PackOpeningItem>> byOpening = ids.isEmpty() ? Map.of()
            : items.findForOpenings(ids).stream().collect(Collectors.groupingBy(PackOpeningItem::getOpeningId));
        return result.map(opening -> {
            var pulls = byOpening.getOrDefault(opening.getId(), List.of());
            String names = pulls.isEmpty() ? opening.getDrawnCards()
                : pulls.stream().map(PackOpeningItem::getCardName).collect(Collectors.joining(", "));
            return new HistoryEntry(opening.getPackName(), names, opening.getPrice(), opening.getOpenedAt());
        });
    }

    public record HistoryEntry(String packName, String drawnCards, int price, Instant openedAt) {}
}
