package com.beykent.servisrandevu.repository.spec;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Arama (q) Specification'lari icin ortak yardimcilar.
 *
 * <p>Arama metni bosluklara gore parcalanir; <b>her</b> parca, verilen alanlardan en az
 * birinde gecmelidir (VE mantigi). Boylece "ahmet yilmaz" hem ad hem soyadi eslestirir.
 * {@code %} ve {@code _} karakterleri kacislanir; kullanici joker karakter enjekte edemez.
 */
final class SearchUtils {

    private static final char ESC = '\\';

    private SearchUtils() {
    }

    /** Aramayi kucuk harfe cevirip bosluklara gore parcalar; bos ise bos liste doner. */
    static List<String> tokens(String q) {
        if (q == null || q.isBlank()) {
            return List.of();
        }
        return Arrays.stream(q.trim().toLowerCase(Locale.ROOT).split("\\s+"))
                .filter(t -> !t.isEmpty())
                .limit(6) // asiri uzun aramalari sinirla
                .toList();
    }

    /** Her parca icin (alanlardan biri parcayi icerir) kosulunu VE ile birlestirir. */
    static Predicate matchAll(CriteriaBuilder cb, List<String> tokens, List<Expression<String>> fields) {
        Predicate[] perToken = tokens.stream()
                .map(token -> {
                    String pattern = "%" + escape(token) + "%";
                    Predicate[] anyField = fields.stream()
                            .map(f -> cb.like(cb.lower(f), pattern, ESC))
                            .toArray(Predicate[]::new);
                    return cb.or(anyField);
                })
                .toArray(Predicate[]::new);
        return cb.and(perToken);
    }

    static String escape(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
