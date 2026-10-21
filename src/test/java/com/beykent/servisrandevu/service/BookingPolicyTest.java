package com.beykent.servisrandevu.service;

import com.beykent.servisrandevu.config.BookingProperties;
import com.beykent.servisrandevu.exception.BusinessRuleException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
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
}
