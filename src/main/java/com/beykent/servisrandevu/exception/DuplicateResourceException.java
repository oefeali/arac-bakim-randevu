package com.beykent.servisrandevu.exception;

/**
 * Benzersiz olmasi gereken bir kaynak yinelendiginde firlatilir
 * (or. ayni plaka, ayni arac+tarih randevu cakismasi).
 * Global handler tarafindan HTTP 409 (Conflict) ile eslestirilir.
 */
public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}
