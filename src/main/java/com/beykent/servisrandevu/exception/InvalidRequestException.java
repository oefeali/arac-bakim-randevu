package com.beykent.servisrandevu.exception;

/**
 * Istek Bean Validation'dan gecse de baglam geregi gecersizse firlatilir
 * (or. yonetici arac eklerken musteri secmemis). HTTP 400 (Bad Request) ile eslestirilir.
 */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
