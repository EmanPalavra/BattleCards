package ba.unze.battlecards.dto;

import ba.unze.battlecards.model.Pack;
import ba.unze.battlecards.model.PackCover;
import jakarta.validation.constraints.*;

public class PackForm {
    @NotBlank @Size(max = 80)
    @Pattern(regexp = "[^\\p{Cntrl}]+")
    private String name = "";

    @NotBlank @Size(max = 300)
    private String description = "";

    @NotNull @Min(1) @Max(10000)
    private Integer price;

    @NotNull @Min(1) @Max(10)
    private Integer cardCount;

    @NotNull
    private PackCover cover;

    public PackForm() {}

    public PackForm(Pack pack) {
        name = pack.getName();
        description = pack.getDescription();
        price = pack.getPrice();
        cardCount = pack.getCardCount();
        cover = pack.getCover();
    }

    public static PackForm defaults() {
        var form = new PackForm();
        form.price = 100;
        form.cardCount = 3;
        form.cover = PackCover.EMBER;
        return form;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Integer getPrice() { return price; }
    public void setPrice(Integer price) { this.price = price; }

    public Integer getCardCount() { return cardCount; }
    public void setCardCount(Integer cardCount) { this.cardCount = cardCount; }

    public PackCover getCover() { return cover; }
    public void setCover(PackCover cover) { this.cover = cover; }

    public Pack toPack() {
        Pack pack = new Pack(name.strip(), description.strip(), price, cardCount);
        pack.setCover(cover);
        return pack;
    }

    public void apply(Pack pack) {
        pack.update(name.strip(), description.strip(), price, cardCount);
        pack.setCover(cover);
    }
}
