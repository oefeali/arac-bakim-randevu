package com.beykent.servisrandevu.service;

import com.beykent.servisrandevu.config.BookingProperties;
import com.beykent.servisrandevu.enums.ServiceType;
import com.beykent.servisrandevu.exception.BusinessRuleException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BookingPolicyTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Istanbul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 10, 5, 8, 0); // Pazartesi

    private BookingPolicy policy(BookingProperties props) {
        return new BookingPolicy(props, Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE));
    }

    private BookingPolicy defaults() {
        return policy(new BookingProperties(9, 18, 60, 12, 13, Set.of(DayOfWeek.SUNDAY), 60, 2));
    }

    @Test
    @DisplayName("varsayilan: 09-18 saatlik, 12:00 ogle arasi haric -> 8 dilim")
    void defaultSlots() {
        assertThat(defaults().slotTimes()).containsExactly(
                LocalTime.of(9, 0), LocalTime.of(10, 0), LocalTime.of(11, 0), LocalTime.of(13, 0),
                LocalTime.of(14, 0), LocalTime.of(15, 0), LocalTime.of(16, 0), LocalTime.of(17, 0));
    }

    @Test
    @DisplayName("30 dakikalik dilim ve ogle arasi olmadan dogru uretilir")
    void halfHourSlots() {
        BookingPolicy p = policy(new BookingProperties(9, 11, 30, 0, 0, Set.of(), 30, 2));
        assertThat(p.slotTimes()).containsExactly(
                LocalTime.of(9, 0), LocalTime.of(9, 30), LocalTime.of(10, 0), LocalTime.of(10, 30));
    }

    @Test
    @DisplayName("gecerli zaman kabul edilir")
    void validAccepted() {
        assertThatCode(() -> defaults().assertBookable(NOW.plusDays(1).withHour(10))).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("kural ihlalleri BusinessRuleException firlatir")
    void violations() {
        BookingPolicy p = defaults();
        assertThatThrownBy(() -> p.assertBookable(NOW)).isInstanceOf(BusinessRuleException.class);            // simdi = gecmis sayilir
        assertThatThrownBy(() -> p.assertBookable(NOW.minusDays(1))).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> p.assertBookable(NOW.plusDays(61).withHour(10))).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> p.assertBookable(LocalDateTime.of(2026, 10, 11, 10, 0))).isInstanceOf(BusinessRuleException.class); // pazar
        assertThatThrownBy(() -> p.assertBookable(NOW.plusDays(1).withHour(12))).isInstanceOf(BusinessRuleException.class);         // ogle
        assertThatThrownBy(() -> p.assertBookable(NOW.plusDays(1).withHour(10).withSecond(5))).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    @DisplayName("is gunu kontrolu")
    void businessDays() {
        BookingPolicy p = defaults();
        assertThat(p.isBusinessDay(LocalDate.of(2026, 10, 10))).isTrue();  // cumartesi acik
        assertThat(p.isBusinessDay(LocalDate.of(2026, 10, 11))).isFalse(); // pazar kapali
    }

    @Test
    @DisplayName("gecersiz yapilandirma baslangicta reddedilir")
    void invalidProps() {
        assertThatThrownBy(() -> new BookingProperties(18, 9, 60, 12, 13, Set.of(), 60, 2))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new BookingProperties(9, 18, 5, 12, 13, Set.of(), 60, 2))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new BookingProperties(9, 18, 60, 12, 13, Set.of(), 60, 73))
                .isInstanceOf(IllegalStateException.class);
    }

    // ---------------- is suresi: kaplanan dilimler ----------------

    private static LocalDateTime at(int day, int hour) {
        return LocalDateTime.of(2026, 10, day, hour, 0); // 2026-10-05 Pazartesi, 11 Pazar
    }

    @Test
    @DisplayName("1 saatlik is yalnizca kendi dilimini kaplar")
    void oneSlotJob() {
        assertThat(defaults().occupiedSlots(at(6, 10), ServiceType.MUAYENE)).containsExactly(at(6, 10));
        assertThat(defaults().endOf(at(6, 10), ServiceType.MUAYENE)).isEqualTo(at(6, 11));
    }

    @Test
    @DisplayName("2 saatlik bakim 11:00'de baslarsa ogle arasini atlar: 11:00 + 13:00, bitis 14:00")
    void skipsLunchBreak() {
        assertThat(defaults().occupiedSlots(at(6, 11), ServiceType.PERIYODIK_BAKIM)).containsExactly(at(6, 11), at(6, 13));
        assertThat(defaults().endOf(at(6, 11), ServiceType.PERIYODIK_BAKIM)).isEqualTo(at(6, 14));
    }

    @Test
    @DisplayName("gunun son diliminde baslayan 2 saatlik is ertesi is gunu acilisinda devam eder")
    void spillsToNextDay() {
        assertThat(defaults().occupiedSlots(at(6, 17), ServiceType.PERIYODIK_BAKIM)).containsExactly(at(6, 17), at(7, 9));
    }

    @Test
    @DisplayName("cumartesi 17:00 bakim pazari (kapali) atlar, pazartesi 09:00'da biter")
    void skipsClosedDay() {
        assertThat(defaults().occupiedSlots(at(10, 17), ServiceType.PERIYODIK_BAKIM)).containsExactly(at(10, 17), at(12, 9));
        assertThat(defaults().endOf(at(10, 17), ServiceType.PERIYODIK_BAKIM)).isEqualTo(at(12, 10));
    }

    @Test
    @DisplayName("kaporta 2 tam is gunu: 16 dilim, sabah 09:00 baslarsa ertesi gun 18:00 biter")
    void bodyworkTwoDays() {
        List<LocalDateTime> slots = defaults().occupiedSlots(at(6, 9), ServiceType.KAPORTA);
        assertThat(slots).hasSize(16).startsWith(at(6, 9)).endsWith(at(7, 17)).doesNotContain(at(6, 12), at(7, 12));
        assertThat(defaults().endOf(at(6, 9), ServiceType.KAPORTA)).isEqualTo(at(7, 18));
    }

    @Test
    @DisplayName("geriye bakis en uzun isin takvim suresini kapsar")
    void lookbackCoversLongestJob() {
        BookingPolicy p = defaults();
        assertThat(p.lookbackDays()).isGreaterThanOrEqualTo(3);
        // en kotu durum: tek acik gunlu hafta
        BookingPolicy sparse = policy(new BookingProperties(9, 18, 60, 12, 13,
                Set.of(DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
                60, 2));
        LocalDateTime start = at(5, 9);
        LocalDateTime last = sparse.occupiedSlots(start, ServiceType.KAPORTA).get(15);
        assertThat(start.plusDays(sparse.lookbackDays())).isAfter(last);
    }
}
