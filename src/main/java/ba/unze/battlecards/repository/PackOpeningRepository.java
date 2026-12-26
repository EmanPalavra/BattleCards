package ba.unze.battlecards.repository;

import ba.unze.battlecards.model.PackOpening;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface PackOpeningRepository extends JpaRepository<PackOpening, Long> {
    List<PackOpening> findByAccountUsernameOrderByOpenedAtDesc(String username);
    Page<PackOpening> findByAccountUsernameOrderByOpenedAtDescIdDesc(String username, Pageable pageable);
    boolean existsByAccountIdAndRequestKey(Long accountId, UUID requestKey);
}
