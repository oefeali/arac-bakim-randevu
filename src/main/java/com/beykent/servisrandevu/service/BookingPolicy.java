package com.beykent.servisrandevu.service;

import com.beykent.servisrandevu.config.BookingProperties;
import com.beykent.servisrandevu.exception.BusinessRuleException;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Randevu alma politikasi: calisma saatleri, ogle arasi, kapali gunler, ileri tarih siniri.
 *
 * <p>Kurallar {@link BookingProperties} ile ayarlanir; zaman {@link Clock} ile okunur (testte sabitlenebilir).
 * Kapasite (ayni saatte kac randevu) burada degil, veritabani sorgusu gerektirdiginden
 * randevu servisinde denetlenir.
 */
@Component
public class BookingPolicy {

    private static final Locale TR = Locale.forLanguageTag("tr-TR");

    private final BookingProperties props;
    private final Clock clock;
    private final List<LocalTime> slotTimes;

    public BookingPolicy(BookingProperties props, Clock clock) {
        this.props = props;
        this.clock = clock;
        this.slotTimes = buildSlots(props);
    }

    private static List<LocalTime> buildSlots(BookingProperties p) {
        List<LocalTime> slots = new ArrayList<>();
        int end = p.closeHour() * 60;
        for (int m = p.openHour() * 60; m + p.slotMinutes() <= end; m += p.slotMinutes()) {
            boolean inBreak = p.breakStartHour() < p.breakEndHour()
                    && m >= p.breakStartHour() * 60 && m < p.breakEndHour() * 60;
            if (!inBreak) {
                slots.add(LocalTime.of(m / 60, m % 60));
            }
        }
        return List.copyOf(slots);
    }

    /** Gunun randevu baslangic saatleri (ogle arasi haric). */
    public List<LocalTime> slotTimes() {
        return slotTimes;
    }

    public boolean isBusinessDay(LocalDate date) {
        return !props.closedDays().contains(date.getDayOfWeek());
    }

    public int maxAdvanceDays() {
        return props.maxAdvanceDays();
    }

    /** Musteri onayli randevuyu saatine bu kadar saatten az kala iptal edemez. */
    public int cancelCutoffHours() {
        return props.cancelCutoffHours();
    }

    public LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    /** Verilen zamana randevu alinabilir mi? Degilse {@link BusinessRuleException} (409) firlatir. */
    public void assertBookable(LocalDateTime dateTime) {
        LocalDateTime now = now();
        if (!dateTime.isAfter(now)) {
            throw new BusinessRuleException("Geçmiş bir zamana randevu verilemez.");
        }
        if (dateTime.isAfter(now.plusDays(props.maxAdvanceDays()))) {
            throw new BusinessRuleException(
                    "En fazla %d gün sonrasına randevu alınabilir.".formatted(props.maxAdvanceDays()));
        }
        if (!isBusinessDay(dateTime.toLocalDate())) {
            throw new BusinessRuleException("Servisimiz %s günü kapalıdır."
                    .formatted(dateTime.getDayOfWeek().getDisplayName(TextStyle.FULL, TR)));
        }
        LocalTime time = dateTime.toLocalTime();
        boolean onGrid = time.getSecond() == 0 && time.getNano() == 0 && slotTimes.contains(time);
        if (!onGrid) {
            throw new BusinessRuleException(
                    "Randevu saati çalışma saatleri içinde ve geçerli bir dilim başlangıcı olmalıdır (örn. %s)."
                            .formatted(slotTimes.isEmpty() ? "-" : slotTimes.get(0)));
        }
    }
}