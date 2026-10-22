package com.beykent.servisrandevu.enums;

import java.util.List;
import java.util.Locale;

/**
 * Servis (randevu) turleri.
 *
 * <p>Veritabaninda {@code EnumType.STRING} ile saklanir; boylece sirayi
 * degistirsek bile mevcut kayitlar bozulmaz (ordinal yerine isim tutulur).
 * Etiket takvim dosyasi ile e-postalarda; sure kapasite hesabinda (BookingPolicy.occupiedSlots) kullanilir.
 */
public enum ServiceType {

    /** Periyodik bakim (yag, filtre vb.) */
    PERIYODIK_BAKIM("Periyodik Bakım", 120, "motor", "mekanik"),

    /** Ariza tespit ve onarim */
    ARIZA("Arıza Tespiti", 60, "motor", "elektrik", "mekanik"),

    /** Lastik degisimi / tamiri */
    LASTIK("Lastik", 60, "lastik"),

    /** Kaporta ve boya islemleri: 2 tam is gunu (16 calisma saati) ayrilir */
    KAPORTA("Kaporta", 960, "kaporta", "boya"),

    /** Arac muayene hazirligi / muayene */
    MUAYENE("Muayene Hazırlığı", 60, "mekanik", "motor");

    private static final Locale TR = Locale.forLanguageTag("tr-TR");

    private final String label;
    private final int durationMinutes;
    private final List<String> specialties;

    ServiceType(String label, int durationMinutes, String... specialties) {
        this.label = label;
        this.durationMinutes = durationMinutes;
        this.specialties = List.of(specialties);
    }

    /** Musteriye gorunen Turkce ad. */
    public String label() {
        return label;
    }

    /** Isin atolyede kapladigi calisma suresi (dakika); dilimlere BookingPolicy boler. */
    public int durationMinutes() {
        return durationMinutes;
    }

    /** Bu hizmete uygun usta uzmanliklari (kucuk harf; arayuzdeki core.js SPECIALTIES ile ayni). */
    public List<String> specialties() {
        return specialties;
    }

    /** Ustanin serbest metin uzmanligi bu hizmete uyuyor mu? (Turkce kucuk harf, "icerir") */
    public boolean matchesSpecialization(String specialization) {
        if (specialization == null || specialization.isBlank()) {
            return false;
        }
        String s = specialization.toLowerCase(TR);
        return specialties.stream().anyMatch(s::contains);
    }
}
