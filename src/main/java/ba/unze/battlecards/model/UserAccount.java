package ba.unze.battlecards.model;
import jakarta.persistence.*;
@Entity
@Table(name="accounts")
public class UserAccount {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false,unique=true,length=40) private String username;
    @Column(nullable=false,length=100) private String passwordHash;
    @Column(nullable=false,length=20) private String role = "USER";
    @Column(nullable=false) private int coins = 500;
    @Column(columnDefinition="bytea") private byte[] avatar;
    protected UserAccount() {}
    public UserAccount(String username,String passwordHash,String role) {
        this.username=username; this.passwordHash=passwordHash; this.role=role;
    }
    public Long getId(){return id;}
    public String getUsername(){return username;}
    public String getPasswordHash(){return passwordHash;}
    public String getRole(){return role;}
    public int getCoins(){return coins;}
    public byte[] getAvatar(){return avatar;}
    public boolean hasAvatar(){return avatar != null;}
    public void setAvatar(byte[] avatar){this.avatar = avatar;}
    public void claimDailyCoins() {
        coins = Math.addExact(coins, 250);
    }
    public void spend(int amount){
        if(amount<0 || amount>coins) throw new IllegalArgumentException("Nemaš dovoljno novčića.");
        coins-=amount;
    }
}
