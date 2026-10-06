package com.beykent.servisrandevu.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/**
 * Sayfali sonuclar icin genel (generic) yanit zarfı.
 *
 * <p>Spring'in {@code PageImpl} nesnesini dogrudan serialize etmek kararsiz
 * (unstable) kabul edilir ve uyari uretir. Bu zarf, hem temiz bir JSON sozlesmesi
 * saglar hem de entity Page'ini DTO Page'ine donusturmeyi kolaylastirir.
 *
 * @param <T> icerik tipi (genelde bir Response DTO)
 */
@Getter
@Builder
@AllArgsConstructor
public class PageResponse<T> {

    /** Bu sayfadaki kayitlar. */
    private List<T> content;

    /** Mevcut sayfa numarasi (0 tabanli). */
    private int pageNumber;

    /** Sayfa basina kayit sayisi. */
    private int pageSize;

    /** Toplam kayit sayisi (tum sayfalar). */
    private long totalElements;

    /** Toplam sayfa sayisi. */
    private int totalPages;

    /** Son sayfa mi? */
    private boolean last;

    /**
     * Bir entity {@link Page}'ini, her elemani {@code mapper} ile donusturerek
     * DTO {@link PageResponse}'una cevirir.
     */
    public static <E, D> PageResponse<D> of(Page<E> page, Function<E, D> mapper) {
        return PageResponse.<D>builder()
                .content(page.getContent().stream().map(mapper).toList())
                .pageNumber(page.getNumber())
                .pageSize(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .last(page.isLast())
                .build();
    }
}
