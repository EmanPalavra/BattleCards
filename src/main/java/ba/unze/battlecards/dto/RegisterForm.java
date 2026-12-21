package ba.unze.battlecards.dto;
import jakarta.validation.constraints.*;
public class RegisterForm {
    @NotBlank @Pattern(regexp="[A-Za-z0-9_]{3,30}", message="Koristi 3–30 slova, cifara ili donju crtu.") private String username="";
    @NotBlank @Size(min=8,max=72,message="Lozinka mora imati 8–72 znaka.") private String password="";
    public String getUsername(){return username;} public void setUsername(String x){username=x;}
    public String getPassword(){return password;} public void setPassword(String x){password=x;}
}
