package com.beykent.servisrandevu.repository.spec;

import com.beykent.servisrandevu.entity.AppUser;
import com.beykent.servisrandevu.entity.Customer;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;

/**
 * Kullanici hesaplari icin arama kosulu (e-posta, bagli musterinin adi).
 */
public final class UserSpecifications {

    private UserSpecifications() {
    }

    public static Specification<AppUser> search(String q) {
        List<String> tokens = SearchUtils.tokens(q);
        if (tokens.isEmpty()) {
            return null;
        }
        return (root, query, cb) -> {
            Join<AppUser, Customer> customer = root.join("customer", JoinType.LEFT);
            List<Expression<String>> fields = List.of(
                    root.get("email"), customer.get("firstName"), customer.get("lastName"));
            return SearchUtils.matchAll(cb, tokens, fields);
        };
    }
}
