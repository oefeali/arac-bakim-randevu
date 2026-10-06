package com.beykent.servisrandevu.config;

import com.beykent.servisrandevu.entity.BookingLock;
import com.beykent.servisrandevu.repository.BookingLockRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/**
 * Randevu kilit satirini ({@link BookingLock}) yoksa olusturur. Tum profillerde calisir; birden fazla
 * sunucu ayni anda acilirsa ikinci eklemenin benzersizlik hatasi zararsizdir (satir zaten var).
 */
@Component
@Order(0)
public class BookingLockInitializer implements ApplicationRunner {

    private final BookingLockRepository repository;

    public BookingLockInitializer(BookingLockRepository repository) {
        this.repository = repository;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!repository.existsById(BookingLock.SINGLETON_ID)) {
            try {
                repository.saveAndFlush(new BookingLock(BookingLock.SINGLETON_ID));
            } catch (DataIntegrityViolationException alreadyCreatedByAnotherNode) {
                // baska sunucu olusturdu: sorun yok
            }
        }
    }
}