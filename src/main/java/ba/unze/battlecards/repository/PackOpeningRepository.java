package ba.unze.battlecards.repository;
import ba.unze.battlecards.model.PackOpening;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;
public interface PackOpeningRepository extends JpaRepository<PackOpening,Long> {
    List<PackOpening> findByAccountUsernameOrderByOpenedAtDesc(String username);
    boolean existsByAccountIdAndRequestKey(Long accountId, UUID requestKey);
}
