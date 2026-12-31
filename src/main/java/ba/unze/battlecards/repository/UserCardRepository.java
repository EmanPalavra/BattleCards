package ba.unze.battlecards.repository;
import ba.unze.battlecards.model.UserCard;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;
public interface UserCardRepository extends JpaRepository<UserCard,Long> {
    @Query("select uc from UserCard uc join fetch uc.card where uc.account.username=:username order by uc.card.name")
    List<UserCard> findCollection(@Param("username") String username);
    Optional<UserCard> findByAccountIdAndCardId(Long accountId,Long cardId);
    boolean existsByCardId(Long cardId);
    long countByAccountUsername(String username);

    interface CardQuantity {
        Long getCardId();
        int getQuantity();
    }

    @Query("select uc.card.id as cardId, uc.quantity as quantity from UserCard uc "
        + "where uc.account.username = :username and uc.card.id in :ids")
    List<CardQuantity> findQuantities(@Param("username") String username, @Param("ids") Collection<Long> ids);

    @Query("select count(uc) from UserCard uc where uc.account.username = :username and uc.card.retired is not true")
    long countActiveOwned(@Param("username") String username);

    @Query("select coalesce(sum(uc.quantity), 0) from UserCard uc where uc.account.username = :username")
    long totalCopies(@Param("username") String username);

    interface CollectionTotals {
        long getActiveOwned();
        long getCopies();
    }

    @Query("select coalesce(sum(case when uc.card.retired is not true then 1 else 0 end), 0) as activeOwned, "
        + "coalesce(sum(uc.quantity), 0) as copies from UserCard uc where uc.account.username = :username")
    CollectionTotals collectionTotals(@Param("username") String username);
}
