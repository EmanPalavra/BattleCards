package ba.unze.battlecards.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "pack_openings", uniqueConstraints = @UniqueConstraint(
    name = "pack_opening_request_once", columnNames = {"account_id", "request_key"}))
public class PackOpening {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private UserAccount account;

    @Column(nullable = false, length = 80)
    private String packName;

    // Retained only for older records whose individual card identities cannot be recovered reliably.
    @Column(length = 1000)
    private String drawnCards;

    @Column(nullable = false)
    private int price;

    @Column(nullable = false)
    private Instant openedAt = Instant.now();

    @Column(name = "request_key")
    private UUID requestKey;

    @OneToMany(mappedBy = "opening", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("slot ASC")
    private List<PackOpeningItem> items = new ArrayList<>();

    protected PackOpening() {}

    public PackOpening(UserAccount account, String packName, List<Card> cards, int price, UUID requestKey) {
        this.account = account;
        this.packName = packName;
        this.price = price;
        this.requestKey = requestKey;
        for (int index = 0; index < cards.size(); index++) {
            items.add(new PackOpeningItem(this, cards.get(index), index + 1));
        }
    }

    public Long getId() { return id; }
    public String getPackName() { return packName; }
    public String getDrawnCards() { return drawnCards; }
    public int getPrice() { return price; }
    public Instant getOpenedAt() { return openedAt; }
    public List<PackOpeningItem> getItems() { return List.copyOf(items); }
}
