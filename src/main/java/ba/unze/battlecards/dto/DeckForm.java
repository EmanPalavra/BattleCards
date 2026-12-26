package ba.unze.battlecards.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.LinkedHashMap;
import java.util.Map;

public class DeckForm {
    @NotBlank(message = "Give your deck a name.")
    @Size(max = 48)
    @Pattern(regexp = "[^\\p{Cntrl}]+")
    private String name = "";

    @Size(max = 200)
    private Map<Long, Integer> counts = new LinkedHashMap<>();

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Map<Long, Integer> getCounts() { return counts; }
    public void setCounts(Map<Long, Integer> counts) { this.counts = counts; }
}
