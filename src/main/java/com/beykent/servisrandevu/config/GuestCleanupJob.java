package com.beykent.servisrandevu.config;

import com.beykent.servisrandevu.service.GuestService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Suresi dolan misafir hesaplarini periyodik siler. Yalnizca misafir girisi aciksa ({@code app.demo.guest-enabled=true})
 * etkindir; kapaliyken zamanlayici hic kurulmaz.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "app.demo", name = "guest-enabled", havingValue = "true")
public class GuestCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(GuestCleanupJob.class);

    private final GuestService guestService;

    public GuestCleanupJob(GuestService guestService) {
        this.guestService = guestService;
    }

    @Scheduled(initialDelayString = "PT2M", fixedDelayString = "PT10M")
    public void purgeExpiredGuests() {
        try {
            guestService.purgeExpired();
        } catch (RuntimeException e) {
            // temizlik hatasi uygulamayi durdurmamali; bir sonraki turda yeniden denenir
            log.warn("Demo: misafir temizliği başarısız ({}).", e.getClass().getSimpleName());
        }
    }
}
