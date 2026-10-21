package com.beykent.servisrandevu.enums;

/**
 * Servis (randevu) turleri.
 *
 * <p>Veritabaninda {@code EnumType.STRING} ile saklanir; boylece sirayi
 * degistirsek bile mevcut kayitlar bozulmaz (ordinal yerine isim tutulur).
 * Etiket ve sure takvim dosyasi ile e-postalarda kullanilir (arayuzdeki SERVICES katalogunun karsiligi).
 */
public enum ServiceType {

    /** Periyodik bakim (yag, filtre vb.) */
    PERIYODIK_BAKIM("Periyodik Bakım", 120),

    /** Ariza tespit ve onarim */
    ARIZA("Arıza Tespiti", 60),

    /** Lastik degisimi / tamiri */
    LASTIK("Lastik", 60),

    /** Kaporta ve boya islemleri (is gunlerce surebilir; takvimde arac teslim saati gosterilir) */
    KAPORTA("Kaporta", 60),

    /** Arac muayene hazirligi / muayene */
    MUAYENE("Muayene Hazırlığı", 60);

    private final String label;
    private final int durationMinutes;

    ServiceType(String label, int durationMinutes) {
        this.label = label;
        this.durationMinutes = durationMinutes;
    }

    /** Musteriye gorunen Turkce ad. */
    public String label() {
        return label;
    }

    /** Takvimde ayrilan sure (dakika). */
    public int durationMinutes() {
        return durationMinutes;
    }
}
