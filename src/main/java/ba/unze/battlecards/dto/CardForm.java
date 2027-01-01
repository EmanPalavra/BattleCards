package ba.unze.battlecards.dto;

import ba.unze.battlecards.model.Card;
import ba.unze.battlecards.model.Rarity;
import jakarta.validation.constraints.*;

public class CardForm {
    @NotBlank
    @Size(max = 80)
    @Pattern(regexp = "[^\\p{Cntrl}]+")
    private String name = "";

    @NotBlank
    @Size(max = 30)
    @Pattern(regexp = "[\\p{L}][\\p{L}\\p{N} -]*")
    private String element = "";

    @NotNull
    private Rarity rarity;

    @NotNull @Min(0) @Max(3500)
    private Integer attack;

    @NotNull @Min(0) @Max(3500)
    private Integer defense;

    @NotBlank @Size(max = 600)
    private String description = "";

    @NotNull @Min(0) @Max(Card.LAST_MAJOR_EXPANSION_ART_INDEX)
    private Integer artIndex;

    public CardForm() {}

    public CardForm(Card card) {
        name = card.getName();
        element = card.getElement();
        rarity = card.getRarity();
        attack = card.getAttack();
        defense = card.getDefense();
        description = card.getDescription();
        artIndex = card.getArtIndex();
    }

    public static CardForm defaults() {
        var form = new CardForm();
        form.element = "Fire";
        form.rarity = Rarity.COMMON;
        form.attack = 950;
        form.defense = 650;
        form.artIndex = 6;
        return form;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getElement() { return element; }
    public void setElement(String element) { this.element = element; }

    public Rarity getRarity() { return rarity; }
    public void setRarity(Rarity rarity) { this.rarity = rarity; }

    public Integer getAttack() { return attack; }
    public void setAttack(Integer attack) { this.attack = attack; }

    public Integer getDefense() { return defense; }
    public void setDefense(Integer defense) { this.defense = defense; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Integer getArtIndex() { return artIndex; }
    public void setArtIndex(Integer artIndex) { this.artIndex = artIndex; }

    public Card toCard() {
        return Card.custom(name.strip(), element.strip(), rarity, attack, defense, description.strip(), artIndex);
    }

    public void apply(Card card) {
        card.update(name.strip(), element.strip(), rarity, attack, defense, description.strip(), artIndex);
    }
}
