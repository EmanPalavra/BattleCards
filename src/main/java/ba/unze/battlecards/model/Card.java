package ba.unze.battlecards.model;
import jakarta.persistence.*;
@Entity
@Table(name="cards")
public class Card {
    public static final int FIRST_EXPANSION_ART_INDEX = 66;
    public static final int LAST_ART_INDEX = 75;

    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false,length=80) private String name;
    @Column(nullable=false,length=30) private String element;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) private Rarity rarity;
    @Column(nullable=false) private int attack;
    @Column(nullable=false) private int defense;
    @Column(nullable=false,length=600) private String description;
    // Indeks slike u atlasu, redom slijeva nadesno i od vrha prema dnu.
    @Column(nullable=false) private int artIndex;
    private Boolean retired;
    protected Card(){}
    public Card(String name,String element,Rarity rarity,int attack,int defense,String description,int artIndex){
        update(name,element,rarity,attack,defense,description,artIndex);
    }
    public void update(String name,String element,Rarity rarity,int attack,int defense,String description,int artIndex){
        this.name=name;this.element=element;this.rarity=rarity;this.attack=attack;this.defense=defense;this.description=description;this.artIndex=artIndex;
    }
    public Long getId(){return id;} public String getName(){return name;} public String getElement(){return element;}
    public Rarity getRarity(){return rarity;} public int getAttack(){return attack;} public int getDefense(){return defense;}
    public String getDescription(){return description;} public int getArtIndex(){return artIndex;}
    public boolean isRetired() { return Boolean.TRUE.equals(retired); }
    public void retire() { retired = true; }
    public CardDesign.Family getFamily() {
        CardDesign design = CardDesign.of(artIndex);
        return design == null ? CardDesign.Family.BEAST : design.family();
    }

    public String getSetCode() {
        if (artIndex < 6) return "OR";
        return artIndex < FIRST_EXPANSION_ART_INDEX ? "FE" : "FE-X";
    }

    public int getRank() {
        int total = attack + defense;
        if (total >= 4900) return 6;
        if (total >= 4050) return 5;
        if (total >= 3200) return 4;
        if (total >= 2400) return 3;
        if (total >= 1600) return 2;
        return 1;
    }
}
