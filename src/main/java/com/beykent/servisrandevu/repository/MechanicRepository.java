package com.beykent.servisrandevu.repository;

import com.beykent.servisrandevu.entity.Mechanic;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Usta veritabani erisim katmani.
 */
@Repository
public interface MechanicRepository extends JpaRepository<Mechanic, Long> {

    /** Musait ustalari sayfali getir (ek uc nokta). */
    Page<Mechanic> findByAvailableTrue(Pageable pageable);

    /** Musait usta sayisi: bir saat diliminin es zamanli randevu kapasitesini belirler. */
    long countByAvailableTrue();
}
