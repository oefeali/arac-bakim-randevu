package com.beykent.servisrandevu.service;

import com.beykent.servisrandevu.config.BookingProperties;
import com.beykent.servisrandevu.enums.ServiceType;
import com.beykent.servisrandevu.exception.BusinessRuleException;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Arrays;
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
    private final int lookbackDays;

    public BookingPolicy(BookingProperties props, Clock clock) {
        this.props = props;
        this.clock = clock;
        this.slotTimes = buildSlots(props);
        int longest = Arrays.stream(ServiceType.values()).mapToInt(t -> slotCount(t.durationMinutes())).max().orElse(1);
        int perDay = Math.max(1, slotTimes.size());
        // her is gunu en kotu 7 takvim gunu surer (haftada tek acik gun)
        this.lookbackDays = (longest + perDay - 1) / perDay * 7 + 1;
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

    /** Sure kac dilim kaplar (en az 1). */
    private int slotCount(int minutes) {
        return Math.max(1, (minutes + props.slotMinutes() - 1) / props.slotMinutes());
    }

    /**
     * Isin kapladigi calisma dilimleri: baslangictan itibaren ardisik dilimler; ogle arasi ve kapali gunler atlanir,
     * gun sonuna sigmayan kisim sonraki is gununun acilisindan devam eder. Izgara disi (eski) baslangicta ilk dilim
     * baslangictan sonraki ilk dilimdir.
     */
    public List<LocalDateTime> occupiedSlots(LocalDateTime start, ServiceType type) {
        return occupiedSlots(start, type == null ? props.slotMinutes() : type.durationMinutes());
    }

    private List<LocalDateTime> occupiedSlots(LocalDateTime start, int minutes) {
        int need = slotCount(minutes);
        if (slotTimes.isEmpty()) {
            return List.of(start);
        }
        List<LocalDateTime> out = new ArrayList<>(need);
        LocalDate day = start.toLocalDate();
        LocalTime from = start.toLocalTime();
        for (int guard = 0; out.size() < need && guard < 3660; guard++) {
            if (isBusinessDay(day)) {
                for (LocalTime t : slotTimes) {
                    if (!t.isBefore(from) && out.size() < need) {
                        out.add(day.atTime(t));
                    }
                }
            }
            day = day.plusDays(1);
            from = LocalTime.MIN;
        }
        return out.isEmpty() ? List.of(start) : out;
    }

    /** Isin bitisi: son kapladigi dilimin sonu. */
    public LocalDateTime endOf(LocalDateTime start, ServiceType type) {
        List<LocalDateTime> slots = occupiedSlots(start, type);
        return slots.get(slots.size() - 1).plusMinutes(props.slotMinutes());
    }

    /** Baslangici bu kadar gun once olan bir is bugune hala uzanabilir (cakisma sorgusunun geriye bakisi). */
    public int lookbackDays() {
        return lookbackDays;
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