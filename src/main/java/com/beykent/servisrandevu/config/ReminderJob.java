package com.beykent.servisrandevu.config;

import com.beykent.servisrandevu.service.ServiceAppointmentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Onayli randevuya 24 saat kala hatirlatma e-postasi (15 dakikada bir). Ayni randevu {@code reminderSentAt} ile bir kez
 * islenir. SMTP ayarli degilse iletiler yalnizca loglanir. {@code app.mail.reminders-enabled=false} ile kapanir (testler kapatir).
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "app.mail", name = "reminders-enabled", havingValue = "true", matchIfMissing = true)
public class ReminderJob {

    private static final Logger log = LoggerFactory.getLogger(ReminderJob.class);

    private final ServiceAppointmentService appointmentService;

    public ReminderJob(ServiceAppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @Scheduled(initialDelayString = "PT2M", fixedDelayString = "PT15M")
    public void sendReminders() {
        try {
            int n = appointmentService.sendDueReminders();
            if (n > 0) {
                log.info("{} randevu için hatırlatma e-postası hazırlandı.", n);
            }
        } catch (RuntimeException e) {
            // zamanlanmis is uygulamayi durdurmamali; bir sonraki turda yeniden denenir
            log.warn("Randevu hatırlatmaları hazırlanamadı ({}).", e.getClass().getSimpleName());
        }
    }
}
