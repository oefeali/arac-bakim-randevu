package com.beykent.servisrandevu.exception;

/**
 * Bir is kurali ihlal edildiginde firlatilir
 * (or. gecersiz durum gecisi, BEKLEMEDE olmayan randevuyu silme/guncelleme).
 * Global handler tarafindan HTTP 409 (Conflict) ile eslestirilir.
 */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
