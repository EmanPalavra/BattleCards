package ba.unze.battlecards.repository;
import ba.unze.battlecards.model.Card;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface CardRepository extends JpaRepository<Card,Long> {
    Optional<Card> findFirstByNameIgnoreCaseOrderByIdAsc(String name);
}
