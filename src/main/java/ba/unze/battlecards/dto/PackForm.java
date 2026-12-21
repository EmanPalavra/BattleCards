package ba.unze.battlecards.dto;
import ba.unze.battlecards.model.Pack;
import ba.unze.battlecards.model.PackCover;
import jakarta.validation.constraints.*;
public class PackForm {
    @NotBlank @Size(max=80) private String name="";
    @NotBlank @Size(max=300) private String description="";
    @Min(1) @Max(10000) private int price=100;
    @Min(1) @Max(10) private int cardCount=3;
    @NotNull private PackCover cover = PackCover.EMBER;
    public PackForm(){}
    public PackForm(Pack p){name=p.getName();description=p.getDescription();price=p.getPrice();cardCount=p.getCardCount();cover=p.getCover();}
    public String getName(){return name;} public void setName(String x){name=x;}
    public String getDescription(){return description;} public void setDescription(String x){description=x;}
    public int getPrice(){return price;} public void setPrice(int x){price=x;}
    public int getCardCount(){return cardCount;} public void setCardCount(int x){cardCount=x;}
    public PackCover getCover(){return cover;} public void setCover(PackCover cover){this.cover=cover;}
    public Pack toPack(){
        Pack pack = new Pack(name.trim(), description.trim(), price, cardCount);
        pack.setCover(cover);
        return pack;
    }
    public void apply(Pack p){
        p.update(name.trim(),description.trim(),price,cardCount);
        p.setCover(cover);
    }
}
