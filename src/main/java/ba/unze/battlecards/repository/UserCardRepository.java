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
}
