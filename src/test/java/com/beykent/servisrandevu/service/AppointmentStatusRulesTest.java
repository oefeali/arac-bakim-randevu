package com.beykent.servisrandevu.service;

import com.beykent.servisrandevu.dto.request.AppointmentManageRequest;
import com.beykent.servisrandevu.dto.request.AppointmentStatusUpdateRequest;
import com.beykent.servisrandevu.dto.response.ServiceAppointmentResponse;
import com.beykent.servisrandevu.entity.ServiceAppointment;
import com.beykent.servisrandevu.enums.AppointmentStatus;
import com.beykent.servisrandevu.exception.BusinessRuleException;
import com.beykent.servisrandevu.exception.ResourceNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Durum gecisleri, guncelleme, yonetici alanlari ve silme kurallari (yetkiye gore).
 */
class AppointmentStatusRulesTest extends AppointmentServiceTestBase {

    // ---------------- updateStatus ----------------

    @Test
    @DisplayName("musteri: yalnizca IPTAL'e gecebilir; diger durumlar 403")
    void customerOnlyCancel() {
        asCustomer(10L);
        when(appointmentRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(existing(AppointmentStatus.BEKLEMEDE)));
        assertThatThrownBy(() -> service.updateStatus(5L, new AppointmentStatusUpdateRequest(AppointmentStatus.ONAYLANDI)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("musteri: ONAYLANDI randevusunu iptal edebilir")
    void customerCancels() {
        asCustomer(10L);
        when(appointmentRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(existing(AppointmentStatus.ONAYLANDI)));
        ServiceAppointmentResponse r = service.updateStatus(5L, new AppointmentStatusUpdateRequest(AppointmentStatus.IPTAL));
        assertThat(r.getStatus()).isEqualTo(AppointmentStatus.IPTAL);
    }

    @Test
    @DisplayName("musteri: devam eden isi iptal edemez")
    void customerCannotCancelInProgress() {
        asCustomer(10L);
        when(appointmentRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(existing(AppointmentStatus.DEVAM_EDIYOR)));
        assertThatThrownBy(() -> service.updateStatus(5L, new AppointmentStatusUpdateRequest(AppointmentStatus.IPTAL)))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    @DisplayName("musteri: baskasinin randevusu 404 (varligi sizdirilmaz)")
    void customerOthersAppointment() {
        asCustomer(99L);
        when(appointmentRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(existing(AppointmentStatus.BEKLEMEDE)));
        assertThatThrownBy(() -> service.updateStatus(5L, new AppointmentStatusUpdateRequest(AppointmentStatus.IPTAL)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("yonetici: gecersiz gecis (TAMAMLANDI -> BEKLEMEDE) reddedilir")
    void invalidTransition() {
        asAdmin();
        when(appointmentRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(existing(AppointmentStatus.TAMAMLANDI)));
        assertThatThrownBy(() -> service.updateStatus(5L, new AppointmentStatusUpdateRequest(AppointmentStatus.BEKLEMEDE)))
                .isInstanceOf(BusinessRuleException.class);
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("yonetici: onaylarken usta + ucret + not tek adimda atanir")
    void approveWithMechanic() {
        asAdmin();
        when(appointmentRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(existing(AppointmentStatus.BEKLEMEDE)));
        when(mechanicRepository.findById(7L)).thenReturn(Optional.of(mechanic(7, true)));
        AppointmentStatusUpdateRequest req = AppointmentStatusUpdateRequest.builder()
                .status(AppointmentStatus.ONAYLANDI).mechanicId(7L)
                .estimatedCost(new BigDecimal("3000")).adminNote("Parca siparis edildi").build();

        ServiceAppointmentResponse r = service.updateStatus(5L, req);

        assertThat(r.getStatus()).isEqualTo(AppointmentStatus.ONAYLANDI);
        assertThat(r.getMechanicId()).isEqualTo(7L);
        assertThat(r.getEstimatedCost()).isEqualByComparingTo("3000");
        assertThat(r.getAdminNote()).isEqualTo("Parca siparis edildi");
    }

    @Test
    @DisplayName("yonetici: usta atanmadan is baslatilamaz")
    void startNeedsMechanic() {
        asAdmin();
        when(appointmentRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(existing(AppointmentStatus.ONAYLANDI)));
        assertThatThrownBy(() -> service.updateStatus(5L, new AppointmentStatusUpdateRequest(AppointmentStatus.DEVAM_EDIYOR)))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("Usta atanmadan");
    }

    @Test
    @DisplayName("yonetici: ustasi olan is baslatilabilir")
    void startWithMechanic() {
        asAdmin();
        ServiceAppointment a = existing(AppointmentStatus.ONAYLANDI);
        a.setMechanic(mechanic(7, true));
        when(appointmentRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(a));
        ServiceAppointmentResponse r = service.updateStatus(5L, new AppointmentStatusUpdateRequest(AppointmentStatus.DEVAM_EDIYOR));
        assertThat(r.getStatus()).isEqualTo(AppointmentStatus.DEVAM_EDIYOR);
    }

    // ---------------- zaman kurallari: gecmise onay, gelmedi, iptal son suresi ----------------

    @Test
    @DisplayName("yonetici: gunu gecmis randevu onaylanamaz")
    void approvePastDayRejected() {
        asAdmin();
        when(appointmentRepository.findByIdForUpdate(5L))
                .thenReturn(Optional.of(existingAt(AppointmentStatus.BEKLEMEDE, NOW.minusDays(1).withHour(10))));
        assertThatThrownBy(() -> service.updateStatus(5L, new AppointmentStatusUpdateRequest(AppointmentStatus.ONAYLANDI)))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("Tarihi geçmiş");
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("yonetici: ayni gun saati gecmis randevu onaylanabilir (musteri kapida)")
    void approveSameDayPastHourAllowed() {
        asAdmin();
        when(appointmentRepository.findByIdForUpdate(5L))
                .thenReturn(Optional.of(existingAt(AppointmentStatus.BEKLEMEDE, NOW.withHour(7))));
        assertThat(service.updateStatus(5L, new AppointmentStatusUpdateRequest(AppointmentStatus.ONAYLANDI)).getStatus())
                .isEqualTo(AppointmentStatus.ONAYLANDI);
    }

    @Test
    @DisplayName("yonetici: randevu saati gelmeden 'Gelmedi' isaretlenemez")
    void noShowBeforeTimeRejected() {
        asAdmin();
        when(appointmentRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(existing(AppointmentStatus.ONAYLANDI)));
        assertThatThrownBy(() -> service.updateStatus(5L, new AppointmentStatusUpdateRequest(AppointmentStatus.GELMEDI)))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("saati gelmeden");
    }

    @Test
    @DisplayName("yonetici: saati gecmis onayli randevu 'Gelmedi' olur")
    void noShowAfterTime() {
        asAdmin();
        when(appointmentRepository.findByIdForUpdate(5L))
                .thenReturn(Optional.of(existingAt(AppointmentStatus.ONAYLANDI, NOW.minusDays(1).withHour(10))));
        assertThat(service.updateStatus(5L, new AppointmentStatusUpdateRequest(AppointmentStatus.GELMEDI)).getStatus())
                .isEqualTo(AppointmentStatus.GELMEDI);
    }

    @Test
    @DisplayName("musteri: onayli randevuyu saatine 2 saatten az kala iptal edemez")
    void customerCancelApprovedWithinCutoffRejected() {
        asCustomer(10L);
        when(appointmentRepository.findByIdForUpdate(5L))
                .thenReturn(Optional.of(existingAt(AppointmentStatus.ONAYLANDI, NOW.plusHours(1))));
        assertThatThrownBy(() -> service.updateStatus(5L, new AppointmentStatusUpdateRequest(AppointmentStatus.IPTAL)))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("2 saatten az");
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("musteri: henuz onaylanmamis talebini son anda da iptal edebilir")
    void customerCancelPendingWithinCutoffAllowed() {
        asCustomer(10L);
        when(appointmentRepository.findByIdForUpdate(5L))
                .thenReturn(Optional.of(existingAt(AppointmentStatus.BEKLEMEDE, NOW.plusHours(1))));
        assertThat(service.updateStatus(5L, new AppointmentStatusUpdateRequest(AppointmentStatus.IPTAL)).getStatus())
                .isEqualTo(AppointmentStatus.IPTAL);
    }

    @Test
    @DisplayName("yonetici: son sure kuralina tabi degildir")
    void adminCancelWithinCutoffAllowed() {
        asAdmin();
        when(appointmentRepository.findByIdForUpdate(5L))
                .thenReturn(Optional.of(existingAt(AppointmentStatus.ONAYLANDI, NOW.plusHours(1))));
        assertThat(service.updateStatus(5L, new AppointmentStatusUpdateRequest(AppointmentStatus.IPTAL)).getStatus())
                .isEqualTo(AppointmentStatus.IPTAL);
    }

    private ServiceAppointment existingAt(AppointmentStatus status, LocalDateTime when) {
        ServiceAppointment a = existing(status);
        a.setAppointmentDate(when);
        return a;
    }

    // ---------------- update / manage / delete ----------------

    @Test
    @DisplayName("update: BEKLEMEDE olmayan randevu guncellenemez")
    void updateNotEditable() {
        asCustomer(10L);
        when(appointmentRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(existing(AppointmentStatus.ONAYLANDI)));
        assertThatThrownBy(() -> service.update(5L, request(TOMORROW_10)))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    @DisplayName("update: musteri saati degistirir; yeni saat politika ve kapasiteyle denetlenir")
    void updateChangesTime() {
        asCustomer(10L);
        when(appointmentRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(existing(AppointmentStatus.BEKLEMEDE)));
        LocalDateTime newTime = NOW.plusDays(2).withHour(14);

        ServiceAppointmentResponse r = service.update(5L, request(newTime));

        assertThat(r.getAppointmentDate()).isEqualTo(newTime);
        // yeni saatin dilimleri cevresindeki isler sorgulandi (kendi kaydi haric tutulur)
        verify(appointmentRepository).findActiveStartingBetween(any(), any());
    }

    @Test
    @DisplayName("manage: yonetici usta atar, ucret ve not yazar")
    void manageAssigns() {
        asAdmin();
        when(appointmentRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(existing(AppointmentStatus.ONAYLANDI)));
        when(mechanicRepository.findById(7L)).thenReturn(Optional.of(mechanic(7, true)));
        ServiceAppointmentResponse r = service.manage(5L,
                new AppointmentManageRequest(7L, new BigDecimal("4200"), "  Not  "));
        assertThat(r.getMechanicId()).isEqualTo(7L);
        assertThat(r.getAdminNote()).isEqualTo("Not");
    }

    @Test
    @DisplayName("manage: sonuclanmis randevu duzenlenemez")
    void manageTerminal() {
        asAdmin();
        when(appointmentRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(existing(AppointmentStatus.TAMAMLANDI)));
        assertThatThrownBy(() -> service.manage(5L, new AppointmentManageRequest(null, null, null)))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    @DisplayName("manage: musteri erisemez (403)")
    void manageCustomerForbidden() {
        asCustomer(10L);
        assertThatThrownBy(() -> service.manage(5L, new AppointmentManageRequest(null, null, null)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("delete: musteri silemez")
    void customerCannotDelete() {
        asCustomer(10L);
        assertThatThrownBy(() -> service.delete(5L)).isInstanceOf(AccessDeniedException.class);
        verify(appointmentRepository, never()).delete(any(ServiceAppointment.class));
    }

    @Test
    @DisplayName("delete: yonetici BEKLEMEDE ve IPTAL siler; devam eden isi silemez")
    void adminDeleteRules() {
        asAdmin();
        ServiceAppointment pending = existing(AppointmentStatus.BEKLEMEDE);
        when(appointmentRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(pending));
        service.delete(5L);
        verify(appointmentRepository).delete(pending);

        ServiceAppointment cancelled = existing(AppointmentStatus.IPTAL);
        when(appointmentRepository.findByIdForUpdate(6L)).thenReturn(Optional.of(cancelled));
        service.delete(6L);
        verify(appointmentRepository).delete(cancelled);

        when(appointmentRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(existing(AppointmentStatus.DEVAM_EDIYOR)));
        assertThatThrownBy(() -> service.delete(7L)).isInstanceOf(BusinessRuleException.class);
    }
}
