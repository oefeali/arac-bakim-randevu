package com.beykent.servisrandevu.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Tum hatalar icin tutarli yanit modeli.
 *
 * <p>Spesifikasyon geregi: {@code { timestamp, status, error, message, path }}.
 * Validation hatalarinda ek olarak alan bazli ({@link FieldValidationError})
 * detaylar {@code validationErrors} altinda doner. Bos liste JSON'a dahil edilmez.
 */
@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public class ErrorResponse {

    /** Hatanin olustugu zaman. */
    private LocalDateTime timestamp;

    /** HTTP durum kodu (or. 404). */
    private int status;

    /** HTTP durum aciklamasi (or. "Not Found"). */
    private String error;

    /** Insan tarafindan okunabilir hata mesaji. */
    private String message;

    /** Istegin yapildigi yol (or. /api/v1/customers/99). */
    private String path;

    /** Yalnizca validation hatalarinda dolu olan alan bazli hata listesi. */
    private List<FieldValidationError> validationErrors;

    /**
     * Tek bir alana ait dogrulama hatasi.
     */
    @Getter
    @Builder
    public static class FieldValidationError {
        /** Hatali alan adi (or. "plate"). */
        private String field;
        /** Reddedilen deger. */
        private Object rejectedValue;
        /** Hata mesaji (or. "bos olamaz"). */
        private String message;
    }
}
