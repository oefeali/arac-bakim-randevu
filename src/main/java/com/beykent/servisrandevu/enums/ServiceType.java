package com.beykent.servisrandevu.enums;

/**
 * Servis (randevu) turleri.
 *
 * <p>Veritabaninda {@code EnumType.STRING} ile saklanir; boylece sirayi
 * degistirsek bile mevcut kayitlar bozulmaz (ordinal yerine isim tutulur).
 */
public enum ServiceType {

    /** Periyodik bakim (yag, filtre vb.) */
    PERIYODIK_BAKIM,

    /** Ariza tespit ve onarim */
    ARIZA,

    /** Lastik degisimi / tamiri */
    LASTIK,

    /** Kaporta ve boya islemleri */
    KAPORTA,

    /** Arac muayene hazirligi / muayene */
    MUAYENE
}
