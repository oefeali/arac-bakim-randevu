package com.beykent.servisrandevu.repository.spec;

import com.beykent.servisrandevu.entity.Customer;
import jakarta.persistence.criteria.Expression;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;

/**
 * Musteri arama kosulu: ad, soyad, telefon, e-posta.
 */
public final class CustomerSpecifications {

    private CustomerSpecifications() {
    }

    public static Specification<Customer> search(String q) {
        List<String> tokens = SearchUtils.tokens(q);
        if (tokens.isEmpty()) {
            return null;
        }
        return (root, query, cb) -> {
            List<Expression<String>> fields = List.of(
                    root.get("firstName"), root.get("lastName"), root.get("phone"), root.get("email"));
            return SearchUtils.matchAll(cb, tokens, fields);
        };
    }
}
