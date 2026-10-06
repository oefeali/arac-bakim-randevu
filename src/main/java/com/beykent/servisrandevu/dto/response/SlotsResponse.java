package com.beykent.servisrandevu.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;

/**
 * Bir gunun randevu saatleri ve doluluk durumu (GET /appointments/slots).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SlotsResponse {

    private LocalDate date;

    /** Servis o gun acik mi? (kapali gunde {@code slots} bostur) */
    private boolean open;

    /** Bir saat diliminde es zamanli alinabilecek azami randevu (musait usta sayisi, en az 1). */
    private int capacity;

    private List<Slot> slots;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Slot {
        /** "HH:mm" */
        private String time;
        private boolean available;
        /** Kalan kontenjan. */
        private int remaining;
        /** Musait degilse neden: GECMIS, DOLU, ARAC_MESGUL. Musaitse null. */
        private String reason;
    }
}