package ba.unze.battlecards.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import java.util.List;
import java.util.function.Function;

public final class PageSupport {
    private PageSupport() {}

    public static <T> Page<T> fetch(int page, int size, Function<Pageable, Page<T>> query) {
        var result = query.apply(PageRequest.of(Math.min(Math.max(page, 0), 10000), size));
        if (result.getNumber() > 0 && result.getNumber() >= result.getTotalPages()) {
            return query.apply(PageRequest.of(Math.max(0, result.getTotalPages() - 1), size));
        }
        return result;
    }

    public static <T> Page<T> slice(List<T> ordered, int page, int size) {
        int lastPage = ordered.isEmpty() ? 0 : (ordered.size() - 1) / size;
        var pageable = PageRequest.of(Math.min(Math.min(Math.max(page, 0), 10000), lastPage), size);
        int start = (int) pageable.getOffset();
        return new PageImpl<>(ordered.subList(start, Math.min(start + size, ordered.size())), pageable, ordered.size());
    }
}
