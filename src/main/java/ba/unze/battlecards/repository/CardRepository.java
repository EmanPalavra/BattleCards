package ba.unze.battlecards.repository;
import ba.unze.battlecards.model.Card;
import org.springframework.data.jpa.repository.JpaRepository;
public interface CardRepository extends JpaRepository<Card,Long> {}
