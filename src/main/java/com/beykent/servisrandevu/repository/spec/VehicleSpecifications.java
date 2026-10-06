package com.beykent.servisrandevu.repository.spec;

import com.beykent.servisrandevu.entity.Customer;
import com.beykent.servisrandevu.entity.Vehicle;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;

/**
 * Arac listeleme kosullari: sahibine gore kapsam + serbest metin arama.
 */
public final class VehicleSpecifications {

    private VehicleSpecifications() {
    }

    /** Yalnizca bu musterinin araclari (musteri rolu kapsami). */
    public static Specification<Vehicle> ofCustomer(Long customerId) {
        if (customerId == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("customer").get("id"), customerId);
    }

    /** Plaka, marka, model veya sahibinin adi/soyadi icinde arar. */
    public static Specification<Vehicle> search(String q) {
        List<String> tokens = SearchUtils.tokens(q);
        if (tokens.isEmpty()) {
            return null;
        }
        return (root, query, cb) -> {
            Join<Vehicle, Customer> customer = root.join("customer");
            List<Expression<String>> fields = List.of(
                    root.get("plate"), root.get("brand"), root.get("model"),
                    customer.get("firstName"), customer.get("lastName"));
            return SearchUtils.matchAll(cb, tokens, fields);
        };
    }
}
