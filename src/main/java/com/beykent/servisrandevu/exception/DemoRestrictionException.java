package com.beykent.servisrandevu.exception;

/**
 * Misafir (demo) hesabina kapali bir islem istendiginde firlatilir (dosya yukleme, parola, hesap silme).
 * Global handler tarafindan HTTP 403 (Forbidden) ile eslestirilir.
 */
public class DemoRestrictionException extends RuntimeException {

    public DemoRestrictionException(String message) {
        super(message);
    }
}
