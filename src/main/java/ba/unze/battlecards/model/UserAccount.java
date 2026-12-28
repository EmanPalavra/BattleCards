package ba.unze.battlecards.model;
import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;
@Entity
@Table(name="accounts")
public class UserAccount {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false,unique=true,length=40) private String username;
    @Column(nullable=false,length=100) private String passwordHash;
    @Column(nullable=false,length=20) private String role = "USER";
    @Column(nullable=false) private int coins = 500;
    @Column(columnDefinition="bytea") private byte[] avatar;
    private Integer milestoneFlags;
    @ElementCollection
    @CollectionTable(name = "profile_favorite_cards", joinColumns = @JoinColumn(name = "account_id"))
    @OrderColumn(name = "display_slot")
    @Column(name = "card_id", nullable = false)
    private List<Long> favoriteCardIds = new ArrayList<>();
    protected UserAccount() {}
    public UserAccount(String username,String passwordHash,String role) {
        this.username=username; this.passwordHash=passwordHash; this.role=role;
    }
    public Long getId(){return id;}
    public String getUsername(){return username;}
    public String getPasswordHash(){return passwordHash;}
    public void changePasswordHash(String hash) { this.passwordHash = hash; }
    public String getRole(){return role;}
    public int getCoins(){return coins;}
    public List<Long> getFavoriteCardIds() { return List.copyOf(favoriteCardIds); }
    public void setFavoriteCardIds(List<Long> ids) {
        favoriteCardIds.clear();
        favoriteCardIds.addAll(ids);
    }
    public byte[] getAvatar(){return avatar;}
    public boolean hasAvatar(){return avatar != null;}
    public void setAvatar(byte[] avatar){this.avatar = avatar;}
    public boolean hasMilestone(CollectionMilestone milestone) {
        int flags = milestoneFlags == null ? 0 : milestoneFlags;
        return (flags & milestone.getFlag()) != 0;
    }

    public boolean awardMilestone(CollectionMilestone milestone) {
        if (hasMilestone(milestone) || coins > Integer.MAX_VALUE - milestone.getCoins()) return false;
        coins += milestone.getCoins();
        milestoneFlags = (milestoneFlags == null ? 0 : milestoneFlags) | milestone.getFlag();
        return true;
    }
    public void claimDailyCoins() {
        coins = Math.addExact(coins, 250);
    }
    public int awardArenaCoins(int amount) {
        if (amount < 0) throw new IllegalArgumentException("Reward cannot be negative.");
        int credited = Math.min(amount, Integer.MAX_VALUE - coins);
        coins += credited;
        return credited;
    }
    public void spend(int amount){
        if(amount<0 || amount>coins) throw new IllegalArgumentException("Nemaš dovoljno novčića.");
        coins-=amount;
    }
}
