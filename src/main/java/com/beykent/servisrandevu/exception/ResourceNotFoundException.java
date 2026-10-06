package com.beykent.servisrandevu.exception;

/**
 * Istenen kaynak (musteri, arac, randevu, usta) bulunamadiginda firlatilir.
 * Global handler tarafindan HTTP 404 (Not Found) ile eslestirilir.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }

    /**
     * Standart bicimde "X bulunamadi (id: Y)" mesaji uretmek icin yardimci kurucu.
     *
     * @param resourceName kaynak adi (or. "Musteri")
     * @param fieldName    alan adi (or. "id")
     * @param fieldValue   alan degeri
     */
    public ResourceNotFoundException(String resourceName, String fieldName, Object fieldValue) {
        super("%s bulunamadı. %s: '%s'".formatted(resourceName, fieldName, fieldValue));
    }
}
