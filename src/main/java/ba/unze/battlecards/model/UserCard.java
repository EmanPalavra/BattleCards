package ba.unze.battlecards.model;
import jakarta.persistence.*;
@Entity
@Table(name="user_cards",uniqueConstraints=@UniqueConstraint(columnNames={"account_id","card_id"}))
public class UserCard {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="account_id",nullable=false) private UserAccount account;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="card_id",nullable=false) private Card card;
    @Column(nullable=false) private int quantity=1;
    protected UserCard(){}
    public UserCard(UserAccount account,Card card){this.account=account;this.card=card;}
    public void increment(){quantity++;}
    public Long getId(){return id;} public Card getCard(){return card;} public int getQuantity(){return quantity;}
}
