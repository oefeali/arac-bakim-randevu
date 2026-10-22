package com.beykent.servisrandevu.enums;

import java.util.EnumSet;
import java.util.Set;

/**
 * Randevu durumlari ve aralarindaki gecerli gecisler.
 *
 * <p>Durum gecis kurali ({@link #canTransitionTo}) is mantigini enum'in
 * icinde tutar; boylece servis katmani "TAMAMLANDI -> BEKLEMEDE" gibi
 * mantiksiz gecisleri tek bir yerde engelleyebilir (tek sorumluluk).
 *
 * <p>Izin verilen akis:
 * <pre>
 *   BEKLEMEDE   -> ONAYLANDI | IPTAL
 *   ONAYLANDI   -> DEVAM_EDIYOR | GELMEDI | IPTAL
 *   DEVAM_EDIYOR-> TAMAMLANDI | IPTAL
 *   TAMAMLANDI  -> (son durum)
 *   IPTAL       -> (son durum)
 *   GELMEDI     -> (son durum: onayli randevuya musteri gelmedi)
 * </pre>
 */
public enum AppointmentStatus {

    BEKLEMEDE,
    ONAYLANDI,
    DEVAM_EDIYOR,
    TAMAMLANDI,
    IPTAL,
    GELMEDI;

    /** Henuz sonuclanmamis (aktif) durumlar: takvimde yer tutar, silmeyi engeller. */
    public static final Set<AppointmentStatus> ACTIVE =
            EnumSet.of(BEKLEMEDE, ONAYLANDI, DEVAM_EDIYOR);

    /**
     * Bu durumdan hedef duruma gecis yapilabilir mi?
     *
     * @param target gecilmek istenen yeni durum
     * @return izin veriliyorsa {@code true}
     */
    public boolean canTransitionTo(AppointmentStatus target) {
        if (target == null || target == this) {
            return false; // null veya ayni duruma "gecis" anlamsizdir
        }
        return switch (this) {
            case BEKLEMEDE    -> target == ONAYLANDI || target == IPTAL;
            case ONAYLANDI    -> target == DEVAM_EDIYOR || target == GELMEDI || target == IPTAL;
            case DEVAM_EDIYOR -> target == TAMAMLANDI || target == IPTAL;
            case TAMAMLANDI, IPTAL, GELMEDI -> false; // son (terminal) durumlar
        };
    }

    /** Randevu hala duzenlenebilir/silinebilir mi? (yalnizca BEKLEMEDE) */
    public boolean isEditable() {
        return this == BEKLEMEDE;
    }

    /** Randevu sonuclanmamis mi? (BEKLEMEDE / ONAYLANDI / DEVAM_EDIYOR) */
    public boolean isActive() {
        return ACTIVE.contains(this);
    }

    /** Son durum mu? (TAMAMLANDI / IPTAL / GELMEDI) */
    public boolean isTerminal() {
        return !isActive();
    }
}
