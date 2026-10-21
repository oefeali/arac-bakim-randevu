package com.beykent.servisrandevu.integration;

import com.beykent.servisrandevu.entity.ServiceAppointment;
import com.beykent.servisrandevu.entity.Vehicle;
import com.beykent.servisrandevu.enums.AppointmentStatus;
import com.beykent.servisrandevu.enums.ServiceType;
import com.beykent.servisrandevu.service.ServiceAppointmentService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Onaylanmamis eski taleplerin otomatik iptali: gunu gecmis BEKLEMEDE talepler IPTAL olur, gerisine dokunulmaz.
 * Gecmis tarihli randevu API ile acilamadigi icin kayitlar dogrudan veritabanina yazilir.
 */
class StaleAppointmentIntegrationTest extends AbstractIntegrationTest {

    @Autowired ServiceAppointmentService appointmentService;

    @Test
    @DisplayName("gunu gecmis BEKLEMEDE talepler iptal edilir; bugunku, gelecekteki ve onayli kayitlar korunur")
    void expiresOnlyStalePending() throws Exception {
        Account acc = registerCustomer();
        Vehicle v = em.find(Vehicle.class, createVehicle(acc.token(), null));
        LocalDate today = LocalDate.now();

        long yesterday = save(v, today.minusDays(1).atTime(10, 0), AppointmentStatus.BEKLEMEDE, null);
        long withNote = save(v, today.minusDays(2).atTime(11, 0), AppointmentStatus.BEKLEMEDE, "Parça bekleniyor");
        long todayMidnight = save(v, today.atStartOfDay(), AppointmentStatus.BEKLEMEDE, null);
        long future = save(v, slot(bookableDay(3), 10), AppointmentStatus.BEKLEMEDE, null);
        long approvedYesterday = save(v, today.minusDays(1).atTime(14, 0), AppointmentStatus.ONAYLANDI, null);

        int expired = appointmentService.expireStalePending();

        assertThat(expired).isGreaterThanOrEqualTo(2);
        assertThat(load(yesterday).getStatus()).isEqualTo(AppointmentStatus.IPTAL);
        assertThat(load(yesterday).getAdminNote()).contains("otomatik iptal");
        assertThat(load(withNote).getStatus()).isEqualTo(AppointmentStatus.IPTAL);
        assertThat(load(withNote).getAdminNote()).isEqualTo("Parça bekleniyor");
        assertThat(load(todayMidnight).getStatus()).isEqualTo(AppointmentStatus.BEKLEMEDE);
        assertThat(load(future).getStatus()).isEqualTo(AppointmentStatus.BEKLEMEDE);
        assertThat(load(approvedYesterday).getStatus()).isEqualTo(AppointmentStatus.ONAYLANDI);
    }

    private long save(Vehicle v, LocalDateTime when, AppointmentStatus status, String note) {
        ServiceAppointment a = ServiceAppointment.builder().vehicle(v).appointmentDate(when)
                .serviceType(ServiceType.PERIYODIK_BAKIM).status(status).adminNote(note).build();
        em.persist(a);
        em.flush();
        return a.getId();
    }

    private ServiceAppointment load(long id) {
        em.clear();
        return em.find(ServiceAppointment.class, id);
    }
}
