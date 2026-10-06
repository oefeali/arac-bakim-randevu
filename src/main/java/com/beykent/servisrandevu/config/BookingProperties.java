package com.beykent.servisrandevu.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.DayOfWeek;
import java.util.Set;

/**
 * Randevu politikasi ayarlari ({@code app.booking.*}).
 *
 * <p>Varsayilan: 09:00-18:00, saatlik dilimler, 12:00-13:00 ogle arasi, pazar kapali,
 * en fazla 60 gun ilerisine randevu. Saatler tam saat olarak verilir.
 */
@ConfigurationProperties(prefix = "app.booking")
public record BookingProperties(
        @DefaultValue("9") int openHour,
        @DefaultValue("18") int closeHour,
        @DefaultValue("60") int slotMinutes,
        @DefaultValue("12") int breakStartHour,
        @DefaultValue("13") int breakEndHour,
        @DefaultValue("SUNDAY") Set<DayOfWeek> closedDays,
        @DefaultValue("60") int maxAdvanceDays) {

    public BookingProperties {
        if (openHour < 0 || closeHour > 24 || openHour >= closeHour) {
            throw new IllegalStateException("app.booking: openHour < closeHour olmali (0-24).");
        }
        if (slotMinutes < 15 || slotMinutes > 240) {
            throw new IllegalStateException("app.booking.slotMinutes 15-240 araliginda olmali.");
        }
    }
}
