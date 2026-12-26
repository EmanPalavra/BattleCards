package ba.unze.battlecards.repository;

import ba.unze.battlecards.model.Pack;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;

public interface PackRepository extends JpaRepository<Pack, Long> {
    @Query("select p from Pack p where p.retired is not true order by p.cover, p.id")
    List<Pack> findActive();

}
