package com.beykent.servisrandevu.security;

import com.beykent.servisrandevu.config.SecurityProperties;
import com.beykent.servisrandevu.exception.TooManyRequestsException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoginAttemptServiceTest {

    /** Elle ilerletilebilen saat. */
    static class MutableClock extends Clock {
        Instant now = Instant.parse("2026-10-05T08:00:00Z");

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }

        void advance(Duration d) {
            now = now.plus(d);
        }
    }

    private static SecurityProperties props() {
        return new SecurityProperties(5, 20, 15, 20, 60, 0, 65536, 30);
    }

    @Test
    @DisplayName("5 hatali denemeden sonra (e-posta+IP) kilitlenir; sure dolunca acilir")
    void locksAfterFiveFailuresThenUnlocks() {
        MutableClock clock = new MutableClock();
        LoginAttemptService svc = new LoginAttemptService(clock, props());
        String ip = "a@b.com|1.2.3.4", acct = "a@b.com";

        for (int i = 0; i < 4; i++) {
            svc.recordFailure(ip, acct);
            assertThatCode(() -> svc.assertNotLocked(ip, acct)).doesNotThrowAnyException();
        }
        svc.recordFailure(ip, acct); // 5.
        assertThatThrownBy(() -> svc.assertNotLocked(ip, acct)).isInstanceOf(TooManyRequestsException.class);

        clock.advance(Duration.ofMinutes(16));
        assertThatCode(() -> svc.assertNotLocked(ip, acct)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("IP degistirmek HESAP tavanini asmaz: 20 hatadan sonra hangi IP'den gelinirse gelinsin kilitli")
    void accountCeilingHoldsWhenIpRotates() {
        LoginAttemptService svc = new LoginAttemptService(new MutableClock(), props());
        String acct = "victim@example.com";
        for (int i = 0; i < 20; i++) {
            String ip = acct + "|10.0.0." + i; // her seferinde baska IP
            svc.assertNotLocked(ip, acct);     // 20. denemeye kadar kilit yok
            svc.recordFailure(ip, acct);
        }
        assertThatThrownBy(() -> svc.assertNotLocked(acct + "|203.0.113.77", acct)).isInstanceOf(TooManyRequestsException.class);
    }

    @Test
    @DisplayName("basarili giris sayaclari sifirlar; baska hesap etkilenmez")
    void resetAndIsolation() {
        LoginAttemptService svc = new LoginAttemptService(new MutableClock(), props());
        for (int i = 0; i < 4; i++) svc.recordFailure("x|ip", "x");
        svc.reset("x|ip", "x");
        for (int i = 0; i < 4; i++) svc.recordFailure("x|ip", "x");
        assertThatCode(() -> svc.assertNotLocked("x|ip", "x")).doesNotThrowAnyException();

        for (int i = 0; i < 5; i++) svc.recordFailure("y|ip", "y");
        assertThatThrownBy(() -> svc.assertNotLocked("y|ip", "y")).isInstanceOf(TooManyRequestsException.class);
        assertThatCode(() -> svc.assertNotLocked("x|ip", "x")).doesNotThrowAnyException();
    }
}