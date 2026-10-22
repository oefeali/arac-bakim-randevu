package com.beykent.servisrandevu.repository;

import com.beykent.servisrandevu.entity.Vehicle;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

/**
 * Arac veritabani erisim katmani.
 */
@Repository
public interface VehicleRepository extends JpaRepository<Vehicle, Long>, JpaSpecificationExecutor<Vehicle> {

    /** Plaka benzersizlik kontrolu (yeni kayit icin). Plaka normalize edilmis gelmelidir. */
    boolean existsByPlate(String plate);

    /** Plaka benzersizlik kontrolu (guncellemede kendi kaydini haric tutarak). */
    boolean existsByPlateAndIdNot(String plate, Long id);

    /** Bir musterinin araclarini sayfali getir (ek uc nokta). */
    @EntityGraph(attributePaths = "customer")
    Page<Vehicle> findByCustomerId(Long customerId, Pageable pageable);

    /** Bir musterinin arac sayisini dondurur. */
    long countByCustomerId(Long customerId);

    /** Eski ornek fotograf adreslerini ({@code /img/cars/cNN.jpg}) yeni SVG cizimlere ({@code cNN.svg}) cevirir. */
    @Modifying
    @Query("update Vehicle v set v.imageUrl = concat(substring(v.imageUrl, 1, length(v.imageUrl) - 4), '.svg') "
            + "where v.imageUrl like '/img/cars/c%.jpg'")
    int migrateLegacyCarPhotos();

    /** Filtreli listeleme: sahibi tek sorguda getirir (N+1 onlenir). */
    @Override
    @EntityGraph(attributePaths = "customer")
    Page<Vehicle> findAll(Specification<Vehicle> spec, Pageable pageable);

    /** Muayenesi veya bakimi {@code limit} gunune kadar (gecikmisler dahil) dolan araclar, sahibiyle (panel hatirlatmasi). */
    @Query("select v from Vehicle v join fetch v.customer where v.inspectionDate <= :limit or v.nextServiceDate <= :limit")
    List<Vehicle> findDueForReminder(@Param("limit") LocalDate limit);
}
