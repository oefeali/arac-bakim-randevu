package com.beykent.servisrandevu.enums;

/**
 * Is kalemi durumu. Yoneticinin dogrudan ekledigi kalem {@code ONAYLANDI} baslar; "ek is" kalemi musteri karar verene kadar
 * {@code ONAY_BEKLIYOR}. Nihai ucret yalnizca {@code ONAYLANDI} kalemlerin toplamidir.
 */
public enum ItemStatus {
    ONAYLANDI,
    ONAY_BEKLIYOR,
    REDDEDILDI
}
