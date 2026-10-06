package com.beykent.servisrandevu.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Genel uygulama bean'leri.
 */
@Configuration
public class AppConfig {

    /**
     * Zaman kaynagi. {@code LocalDateTime.now()} yerine bu bean kullanilir; boylece
     * zamana bagli kurallar (gecmis tarih, ilerisi siniri) testlerde sabit saatle denenebilir.
     */
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
