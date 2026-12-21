package ba.unze.battlecards.model;
import jakarta.persistence.*;
@Entity
@Table(name="packs")
public class Pack {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false,length=80) private String name;
    @Column(nullable=false,length=300) private String description;
    @Column(nullable=false) private int price;
    @Column(nullable=false) private int cardCount;
    @Enumerated(EnumType.STRING)
    private PackCover cover;
    private Boolean retired;
    protected Pack(){}
    public Pack(String name,String description,int price,int cardCount){update(name,description,price,cardCount);}
    public void update(String name,String description,int price,int cardCount){
        this.name=name; this.description=description; this.price=price; this.cardCount=cardCount;
    }
    public Long getId(){return id;} public String getName(){return name;} public String getDescription(){return description;}
    public int getPrice(){return price;} public int getCardCount(){return cardCount;}
    public PackCover getCover() { return cover == null ? PackCover.EMBER : cover; }
    public void setCover(PackCover cover) { this.cover = cover; }
    public boolean isRetired() { return Boolean.TRUE.equals(retired); }
    public void retire() { retired = true; }
}
