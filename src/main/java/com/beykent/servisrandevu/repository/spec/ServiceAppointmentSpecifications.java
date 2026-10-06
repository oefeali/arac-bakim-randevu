package com.beykent.servisrandevu.repository.spec;

import com.beykent.servisrandevu.entity.Customer;
import com.beykent.servisrandevu.entity.ServiceAppointment;
import com.beykent.servisrandevu.entity.Vehicle;
import com.beykent.servisrandevu.enums.AppointmentStatus;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Servis randevulari icin dinamik filtreleme kosullari (JPA Specification).
 *
 * <p>Her kosul ayri bir {@link Specification} olarak uretilir; servis katmani
 * bunlari {@code Specification.and(...)} ile birlestirerek istege bagli filtreler
 * olusturur. Filtre verilmediyse {@code null} doner ve o kosul yok sayilir.
 */
public final class ServiceAppointmentSpecifications {

    private ServiceAppointmentSpecifications() {
        // yardimci sinif: ornek olusturulamaz
    }

    /** Duruma gore filtre (durum null ise filtre uygulanmaz). */
    public static Specification<ServiceAppointment> hasStatus(AppointmentStatus status) {
        if (status == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    /** Belirli bir gune ait randevular. Tarih null ise uygulanmaz. */
    public static Specification<ServiceAppointment> onDate(LocalDate date) {
        if (date == null) {
            return null;
        }
        return between(date, date);
    }

    /** [from, to] gun araligi (uc gunler dahil). Bos uc serbest birakilir. */
    public static Specification<ServiceAppointment> between(LocalDate from, LocalDate to) {
        if (from == null && to == null) {
            return null;
        }
        return (root, query, cb) -> {
            Path<LocalDateTime> date = root.get("appointmentDate");
            List<Predicate> predicates = new ArrayList<>(2);
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(date, from.atStartOfDay()));
            }
            if (to != null) {
                predicates.add(cb.lessThan(date, to.plusDays(1).atStartOfDay()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    /** Belirli bir ustaya atanmis randevular. */
    public static Specification<ServiceAppointment> forMechanic(Long mechanicId) {
        if (mechanicId == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("mechanic").get("id"), mechanicId);
    }

    /** Belirli bir musterinin araclarina ait randevular (musteri kapsami). */
    public static Specification<ServiceAppointment> ofCustomer(Long customerId) {
        if (customerId == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("vehicle").get("customer").get("id"), customerId);
    }

    /** Iptal edilmemis randevular. */
    public static Specification<ServiceAppointment> notCancelled() {
        return (root, query, cb) -> cb.notEqual(root.get("status"), AppointmentStatus.IPTAL);
    }

    /** Serbest metin: plaka, marka/model, musteri adi/telefonu, aciklama. */
    public static Specification<ServiceAppointment> search(String q) {
        List<String> tokens = SearchUtils.tokens(q);
        if (tokens.isEmpty()) {
            return null;
        }
        return (root, query, cb) -> {
            Join<ServiceAppointment, Vehicle> vehicle = root.join("vehicle");
            Join<Vehicle, Customer> customer = vehicle.join("customer");
            List<Expression<String>> fields = List.of(
                    vehicle.get("plate"), vehicle.get("brand"), vehicle.get("model"),
                    customer.get("firstName"), customer.get("lastName"), customer.get("phone"),
                    root.get("description"));
            return SearchUtils.matchAll(cb, tokens, fields);
        };
    }
}
