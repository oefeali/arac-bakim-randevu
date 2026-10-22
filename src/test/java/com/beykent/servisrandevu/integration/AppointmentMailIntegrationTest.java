package com.beykent.servisrandevu.integration;

import com.beykent.servisrandevu.entity.ServiceAppointment;
import com.beykent.servisrandevu.entity.Vehicle;
import com.beykent.servisrandevu.enums.AppointmentStatus;
import com.beykent.servisrandevu.enums.ServiceType;
import com.beykent.servisrandevu.notification.MailEvent;
import com.beykent.servisrandevu.service.ServiceAppointmentService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Randevu e-postalari: hangi olayda hangi ileti uretilir. Test islemi geri alindigi icin AFTER_COMMIT dinleyicisi
 * (gercek gonderim) burada calismaz; yayinlanan olaylar {@link RecordApplicationEvents} ile dogrulanir.
 */
@RecordApplicationEvents
class AppointmentMailIntegrationTest extends AbstractIntegrationTest {

    @Autowired ApplicationEvents events;
    @Autowired ServiceAppointmentService appointmentService;

    private List<MailEvent> mailsTo(String email) {
        return events.stream(MailEvent.class).filter(m -> email.equals(m.to())).toList();
    }

    private void setStatus(String token, long id, Map<String, Object> req) throws Exception {
        mvc.perform(auth(patch("/api/v1/appointments/" + id + "/status"), token)
                .contentType(MediaType.APPLICATION_JSON).content(body(req))).andExpect(status().isOk());
    }

    @Test
    @DisplayName("onayda ve tamamlamada musteriye e-posta olusur; talep ve baslatma e-posta uretmez")
    void approvalAndCompletionMails() throws Exception {
        Account acc = registerCustomer();
        String admin = adminToken();
        long mech = createMechanic(admin, true);
        long id = book(acc.token(), createVehicle(acc.token(), null), slot(bookableDay(3), 10));
        assertThat(mailsTo(acc.email())).isEmpty();

        setStatus(admin, id, Map.of("status", "ONAYLANDI", "mechanicId", mech, "estimatedCost", 3500));
        List<MailEvent> afterApprove = mailsTo(acc.email());
        assertThat(afterApprove).hasSize(1);
        assertThat(afterApprove.get(0).subject()).contains("onaylandı");
        assertThat(afterApprove.get(0).body()).contains("Muayene Hazırlığı").contains("3.500"); // bookRaw varsayilan hizmeti

        setStatus(admin, id, Map.of("status", "DEVAM_EDIYOR"));
        assertThat(mailsTo(acc.email())).hasSize(1);

        setStatus(admin, id, Map.of("status", "TAMAMLANDI"));
        List<MailEvent> all = mailsTo(acc.email());
        assertThat(all).hasSize(2);
        assertThat(all.get(1).subject()).contains("hazır");
    }

    @Test
    @DisplayName("musterinin iptali e-posta uretmez")
    void cancelSendsNothing() throws Exception {
        Account acc = registerCustomer();
        long id = book(acc.token(), createVehicle(acc.token(), null), slot(bookableDay(3), 11));
        setStatus(acc.token(), id, Map.of("status", "IPTAL"));
        assertThat(mailsTo(acc.email())).isEmpty();
    }

    @Test
    @DisplayName("24 saat icindeki onayli randevuya hatirlatma BIR KEZ gider; uzak ve bekleyen randevuya gitmez")
    void remindsOnceWithin24Hours() throws Exception {
        Account acc = registerCustomer();
        Vehicle v = em.find(Vehicle.class, createVehicle(acc.token(), null));
        LocalDateTime now = LocalDateTime.now();
        long soon = save(v, now.plusHours(5), AppointmentStatus.ONAYLANDI);
        save(v, now.plusHours(6), AppointmentStatus.BEKLEMEDE);
        save(v, now.plusDays(3), AppointmentStatus.ONAYLANDI);

        assertThat(appointmentService.sendDueReminders()).isGreaterThanOrEqualTo(1);
        List<MailEvent> mails = mailsTo(acc.email());
        assertThat(mails).hasSize(1);
        assertThat(mails.get(0).subject()).contains("hatırlatma");
        flushAndClear();
        assertThat(em.find(ServiceAppointment.class, soon).getReminderSentAt()).isNotNull();

        appointmentService.sendDueReminders();
        assertThat(mailsTo(acc.email())).hasSize(1);
    }

    @Test
    @DisplayName("24 saatten az kala onaylanan randevuya ayrica hatirlatma gonderilmez")
    void lateApprovalSkipsReminder() throws Exception {
        Account acc = registerCustomer();
        Vehicle v = em.find(Vehicle.class, createVehicle(acc.token(), null));
        long id = save(v, LocalDateTime.now().plusHours(4), AppointmentStatus.BEKLEMEDE);

        setStatus(adminToken(), id, Map.of("status", "ONAYLANDI"));
        appointmentService.sendDueReminders();
        assertThat(mailsTo(acc.email())).hasSize(1); // yalnizca onay e-postasi
    }

    private long save(Vehicle v, LocalDateTime when, AppointmentStatus st) {
        ServiceAppointment a = ServiceAppointment.builder().vehicle(v).appointmentDate(when.withSecond(0).withNano(0))
                .serviceType(ServiceType.PERIYODIK_BAKIM).status(st).build();
        em.persist(a);
        em.flush();
        return a.getId();
    }
}
