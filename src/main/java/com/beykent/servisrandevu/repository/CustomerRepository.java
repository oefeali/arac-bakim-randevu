package com.beykent.servisrandevu.repository;

import com.beykent.servisrandevu.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Musteri veritabani erisim katmani.
 *
 * <p>{@link JpaRepository} temel CRUD + sayfalama (Pageable) metotlarini hazir saglar;
 * {@link JpaSpecificationExecutor} ile arama (ad/telefon/e-posta) dinamik olarak eklenir.
 */
@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long>, JpaSpecificationExecutor<Customer> {

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    Optional<Customer> findFirstByEmailIgnoreCase(String email);

    /**
     * Verilen musterilerin arac sayilarini tek sorguda getirir ([musteriId, adet]).
     * Her musteri icin ayri sorgu (N+1) atmamak icin kullanilir.
     */
    @Query("select v.customer.id, count(v) from Vehicle v where v.customer.id in :ids group by v.customer.id")
    List<Object[]> countVehiclesByCustomerIds(@Param("ids") Collection<Long> ids);
}
