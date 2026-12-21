package ba.unze.battlecards.repository;
import ba.unze.battlecards.model.Pack;
import org.springframework.data.jpa.repository.JpaRepository;
public interface PackRepository extends JpaRepository<Pack,Long> {}
