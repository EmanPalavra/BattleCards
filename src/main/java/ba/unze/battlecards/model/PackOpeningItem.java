package ba.unze.battlecards.model;

import jakarta.persistence.*;

@Entity
@Table(name = "pack_opening_items", uniqueConstraints = @UniqueConstraint(
    name = "pack_opening_item_slot_unique", columnNames = {"opening_id", "slot"}))
public class PackOpeningItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "opening_id", nullable = false)
    private PackOpening opening;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "card_id")
    private Card card;

    @Column(nullable = false)
    private int slot;

    @Column(nullable = false, length = 80)
    private String cardName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Rarity rarity;

    protected PackOpeningItem() {}

    PackOpeningItem(PackOpening opening, Card card, int slot) {
        this.opening = opening;
        this.card = card;
        this.slot = slot;
        // Snapshot display values so history remains accurate after edits or deletion.
        this.cardName = card.getName();
        this.rarity = card.getRarity();
    }

    public Long getOpeningId() { return opening.getId(); }
    public int getSlot() { return slot; }
    public String getCardName() { return cardName; }
    public Rarity getRarity() { return rarity; }
}
