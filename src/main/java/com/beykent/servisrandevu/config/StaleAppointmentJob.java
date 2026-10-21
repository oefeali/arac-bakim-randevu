package com.beykent.servisrandevu.config;

import com.beykent.servisrandevu.service.ServiceAppointmentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Randevu gunu gecmis ama onaylanmamis talepleri periyodik iptal eder; boylece panel ve musteri ekrani "aktif" diye
 * eski talepleri saymaz. {@code app.booking.expire-stale-enabled=false} ile kapatilir (testler kapatir).
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "app.booking", name = "expire-stale-enabled", havingValue = "true", matchIfMissing = true)
public class StaleAppointmentJob {

    private static final Logger log = LoggerFactory.getLogger(StaleAppointmentJob.class);

    private final ServiceAppointmentService appointmentService;

    public StaleAppointmentJob(ServiceAppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT15M")
    public void expireStalePending() {
        try {
            int n = appointmentService.expireStalePending();
            if (n > 0) {
                log.info("Onaylanmadan günü geçen {} talep otomatik iptal edildi.", n);
            }
        } catch (RuntimeException e) {
            // zamanlanmis is uygulamayi durdurmamali; bir sonraki turda yeniden denenir
            log.warn("Eski taleplerin iptali başarısız ({}).", e.getClass().getSimpleName());
        }
    }
}
