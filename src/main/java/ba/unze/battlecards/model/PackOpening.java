package ba.unze.battlecards.model;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@Entity
@Table(name="pack_openings", uniqueConstraints=@UniqueConstraint(
    name="pack_opening_request_once",columnNames={"account_id","request_key"}))
public class PackOpening {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="account_id",nullable=false) private UserAccount account;
    // Čuvamo nazive iz trenutka otvaranja jer se paket i kartice kasnije mogu preimenovati.
    @Column(nullable=false,length=80) private String packName;
    @Column(nullable=false,length=1000) private String drawnCards;
    @Column(nullable=false) private int price;
    @Column(nullable=false) private Instant openedAt=Instant.now();
    @Column(name="request_key") private UUID requestKey;
    protected PackOpening(){}
    public PackOpening(UserAccount account,String packName,String drawnCards,int price,UUID requestKey){
        this.account=account;this.packName=packName;this.drawnCards=drawnCards;this.price=price;
        this.requestKey=requestKey;
    }
    public Long getId(){return id;} public String getPackName(){return packName;} public String getDrawnCards(){return drawnCards;}
    public int getPrice(){return price;} public Instant getOpenedAt(){return openedAt;}
}
