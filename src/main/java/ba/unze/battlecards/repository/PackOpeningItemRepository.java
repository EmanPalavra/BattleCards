package ba.unze.battlecards.repository;

import ba.unze.battlecards.model.PackOpeningItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Collection;
import java.util.List;

public interface PackOpeningItemRepository extends JpaRepository<PackOpeningItem, Long> {
    @Query("select i from PackOpeningItem i where i.opening.id in :ids order by i.opening.id, i.slot")
    List<PackOpeningItem> findForOpenings(@Param("ids") Collection<Long> ids);
}
