package com.beykent.servisrandevu.security;

import com.beykent.servisrandevu.exception.TooManyRequestsException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RateLimiterTest {

    @Test
    @DisplayName("pencere icinde sinir asilinca 429; pencere kayinca yeniden izin; anahtarlar bagimsiz")
    void slidingWindow() {
        LoginAttemptServiceTest.MutableClock clock = new LoginAttemptServiceTest.MutableClock();
        RateLimiter rl = new RateLimiter(clock);
        Duration hour = Duration.ofHours(1);

        rl.hit("signup", "1.1.1.1", 2, hour);
        rl.hit("signup", "1.1.1.1", 2, hour);
        assertThatThrownBy(() -> rl.hit("signup", "1.1.1.1", 2, hour)).isInstanceOf(TooManyRequestsException.class);

        assertThatCode(() -> rl.hit("signup", "2.2.2.2", 2, hour)).doesNotThrowAnyException(); // baska anahtar
        assertThatCode(() -> rl.hit("upload", "1.1.1.1", 2, hour)).doesNotThrowAnyException(); // baska kova

        clock.advance(Duration.ofMinutes(61));
        assertThatCode(() -> rl.hit("signup", "1.1.1.1", 2, hour)).doesNotThrowAnyException();
    }
}