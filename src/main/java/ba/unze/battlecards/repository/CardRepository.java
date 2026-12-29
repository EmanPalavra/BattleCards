package ba.unze.battlecards.repository;

import ba.unze.battlecards.model.Card;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CardRepository extends JpaRepository<Card, Long> {
    String FAMILY = """
        case lower(btrim(element))
            when 'fire' then 'ember'
            when 'ice' then 'tide'
            when 'water' then 'tide'
            when 'shadow' then 'hollow'
            when 'dark' then 'hollow'
            when 'nature' then 'ironwood'
            when 'earth' then 'ironwood'
            else lower(btrim(element))
        end
        """;
    String FILTER = """
        from cards
        where (:includeRetired = true or retired is not true)
          and (:query = '' or position(:query in lower(name)) > 0)
          and (:rarity = '' or rarity = :rarity)
          and (:element = '' or
        """ + FAMILY + " = :element)";
    String ORDER = """
        order by case rarity
            when 'ASTRAL_RARE' then 7 when 'ULTIMATE_RARE' then 6
            when 'SECRET_RARE' then 5 when 'ULTRA_RARE' then 4
            when 'SUPER_RARE' then 3 when 'RARE' then 2 else 1 end desc,
            lower(name), id
        """;

    @Query(value = "select * " + FILTER + " " + ORDER,
           countQuery = "select count(*) " + FILTER, nativeQuery = true)
    Page<Card> search(@Param("query") String query, @Param("rarity") String rarity,
                      @Param("element") String element, @Param("includeRetired") boolean includeRetired,
                      Pageable pageable);

    String TYPE_FILTER = """
          and (:type = '' or (:type = 'MONSTER' and tactic_key is null)
            or (:type = 'MAGIC' and tactic_key in ('WAR_CHANT','MENDING_SIGIL','TIDAL_INSIGHT','EMBER_PULSE'))
            or (:type = 'TRAP' and tactic_key in ('AEGIS_SEAL','SNARE_RUNE','MIRROR_WARD','THORN_REBUKE')))
        """;
    @Query(value = "select * " + FILTER + TYPE_FILTER + " " + ORDER,
           countQuery = "select count(*) " + FILTER + TYPE_FILTER, nativeQuery = true)
    Page<Card> searchTyped(@Param("query") String query, @Param("rarity") String rarity,
                           @Param("element") String element, @Param("includeRetired") boolean includeRetired,
                           @Param("type") String type, Pageable pageable);

    @Query("select c from Card c where c.retired is not true order by c.name, c.id")
    List<Card> findActive();

    @Query(value = "select * from cards where retired is not true and rarity in ('ASTRAL_RARE', 'ULTIMATE_RARE') " + ORDER,
           nativeQuery = true)
    List<Card> findFeaturedCards();

    @Query("select c from Card c where c.retired is not true or exists "
        + "(select uc.id from UserCard uc where uc.card = c and uc.account.username = :username)")
    List<Card> findActiveOrOwned(@Param("username") String username);

    @Query("select distinct c.element from Card c where c.retired is not true order by c.element")
    List<String> findActiveElements();

    @Query("select count(c) from Card c where c.retired is not true")
    long countActive();

    @Query("select c from Card c where c.id = :id and c.retired is not true")
    Optional<Card> findActiveById(@Param("id") Long id);

    @Query("select c from Card c where c.retired is not true and c.designIndex in :indices")
    List<Card> findActiveByDesignIndexIn(@Param("indices") Collection<Integer> indices);

    Optional<Card> findFirstByNameIgnoreCaseOrderByIdAsc(String name);
}
