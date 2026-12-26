package ba.unze.battlecards.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Entity
@Table(name = "decks")
public class Deck {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private UserAccount account;

    @Column(nullable = false, length = 48)
    private String name;

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    @OneToMany(mappedBy = "deck", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<DeckCard> entries = new ArrayList<>();

    protected Deck() {}

    public Deck(UserAccount account, String name) {
        this.account = account;
        this.name = name;
    }

    public void update(String name, Map<Card, Integer> quantities) {
        this.name = name;
        this.updatedAt = Instant.now();
        // Keep existing rows when editing quantities, avoiding delete/insert uniqueness conflicts.
        entries.removeIf(entry -> quantities.keySet().stream().noneMatch(card -> card.getId().equals(entry.getCard().getId())));
        for (var item : quantities.entrySet()) {
            var existing = entries.stream().filter(entry -> entry.getCard().getId().equals(item.getKey().getId())).findFirst();
            if (existing.isPresent()) existing.get().setQuantity(item.getValue());
            else entries.add(new DeckCard(this, item.getKey(), item.getValue()));
        }
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public Instant getUpdatedAt() { return updatedAt; }
    public List<DeckCard> getEntries() { return List.copyOf(entries); }
}
