package ba.unze.battlecards.repository;

import ba.unze.battlecards.model.Deck;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DeckRepository extends JpaRepository<Deck, Long> {
    @Query("select distinct d from Deck d left join fetch d.entries e left join fetch e.card where d.account.username = :username order by d.updatedAt desc, d.id desc")
    List<Deck> findOwned(@Param("username") String username);

    @Query("select distinct d from Deck d left join fetch d.entries e left join fetch e.card where d.id = :id and d.account.username = :username")
    Optional<Deck> findOwnedById(@Param("id") long id, @Param("username") String username);

    long countByAccountUsername(String username);
}
