package com.beykent.servisrandevu.repository;

import com.beykent.servisrandevu.entity.BookingLock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Randevu zamanlama kilidi (bkz. {@link BookingLock}).
 */
@Repository
public interface BookingLockRepository extends JpaRepository<BookingLock, Long> {

    /** Tek kilit satirini islem bitene kadar kilitler; diger istekler sirada bekler. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from BookingLock l where l.id = 1")
    Optional<BookingLock> lockSingleton();
}