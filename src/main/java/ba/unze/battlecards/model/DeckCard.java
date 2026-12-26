package ba.unze.battlecards.model;

import jakarta.persistence.*;

@Entity
@Table(name = "deck_cards", uniqueConstraints = @UniqueConstraint(columnNames = {"deck_id", "card_id"}))
public class DeckCard {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "deck_id", nullable = false)
    private Deck deck;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "card_id", nullable = false)
    private Card card;

    @Column(nullable = false)
    private int quantity;

    protected DeckCard() {}

    DeckCard(Deck deck, Card card, int quantity) {
        this.deck = deck;
        this.card = card;
        this.quantity = quantity;
    }

    public Card getCard() { return card; }
    public int getQuantity() { return quantity; }

    void setQuantity(int quantity) { this.quantity = quantity; }
}
