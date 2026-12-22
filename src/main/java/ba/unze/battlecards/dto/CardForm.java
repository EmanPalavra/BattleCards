package ba.unze.battlecards.dto;
import ba.unze.battlecards.model.*;
import jakarta.validation.constraints.*;
public class CardForm {
    @NotBlank @Size(max=80) public String name="";
    @NotBlank @Size(max=30) public String element="Fire";
    @NotNull public Rarity rarity=Rarity.COMMON;
    @Min(0) @Max(3500) public int attack=950;
    @Min(0) @Max(3500) public int defense=650;
    @NotBlank @Size(max=600) public String description="";
    @Min(0) @Max(Card.LAST_ART_INDEX) public int artIndex=6;
    public CardForm(){}
    public CardForm(Card c){name=c.getName();element=c.getElement();rarity=c.getRarity();attack=c.getAttack();defense=c.getDefense();description=c.getDescription();artIndex=c.getArtIndex();}
    public String getName(){return name;} public void setName(String x){name=x;}
    public String getElement(){return element;} public void setElement(String x){element=x;}
    public Rarity getRarity(){return rarity;} public void setRarity(Rarity x){rarity=x;}
    public int getAttack(){return attack;} public void setAttack(int x){attack=x;}
    public int getDefense(){return defense;} public void setDefense(int x){defense=x;}
    public String getDescription(){return description;} public void setDescription(String x){description=x;}
    public int getArtIndex(){return artIndex;} public void setArtIndex(int x){artIndex=x;}
    public Card toCard(){return new Card(name.trim(),element.trim(),rarity,attack,defense,description.trim(),artIndex);}
    public void apply(Card c){c.update(name.trim(),element.trim(),rarity,attack,defense,description.trim(),artIndex);}
}
