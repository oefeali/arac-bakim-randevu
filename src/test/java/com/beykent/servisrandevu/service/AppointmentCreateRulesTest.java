package com.beykent.servisrandevu.service;

import com.beykent.servisrandevu.dto.request.ServiceAppointmentRequest;
import com.beykent.servisrandevu.dto.response.ServiceAppointmentResponse;
import com.beykent.servisrandevu.dto.response.SlotsResponse;
import com.beykent.servisrandevu.enums.AppointmentStatus;
import com.beykent.servisrandevu.exception.BusinessRuleException;
import com.beykent.servisrandevu.exception.DuplicateResourceException;
import com.beykent.servisrandevu.exception.ResourceNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Randevu olusturma, saat dilimleri ve sahiplik kurallari.
 */
class AppointmentCreateRulesTest extends AppointmentServiceTestBase {

    // ---------------- create ----------------

    @Test
    @DisplayName("musteri: gecerli istek BEKLEMEDE olarak kaydedilir; ucret/usta yok sayilir")
    void customerCreates() {
        asCustomer(10L);
        ServiceAppointmentRequest req = request(TOMORROW_10);
        req.setEstimatedCost(new BigDecimal("1"));
        req.setMechanicId(7L);

        ServiceAppointmentResponse response = service.create(req);

        assertThat(response.getStatus()).isEqualTo(AppointmentStatus.BEKLEMEDE);
        assertThat(response.getEstimatedCost()).isNull();
        assertThat(response.getMechanicId()).isNull();
        verify(mechanicRepository, never()).findById(anyLong());
    }

    @Test
    @DisplayName("musteri: baskasinin araci icin randevu 404 verir")
    void customerCannotBookOthersVehicle() {
        asCustomer(99L);
        assertThatThrownBy(() -> service.create(request(TOMORROW_10)))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("yonetici: ucret ve musait usta atanabilir")
    void adminCreatesWithMechanic() {
        asAdmin();
        when(mechanicRepository.findById(7L)).thenReturn(Optional.of(mechanic(7, true)));
        ServiceAppointmentRequest req = request(TOMORROW_10);
        req.setMechanicId(7L);
        req.setEstimatedCost(new BigDecimal("2500"));

        ServiceAppointmentResponse response = service.create(req);

        assertThat(response.getMechanicId()).isEqualTo(7L);
        assertThat(response.getEstimatedCost()).isEqualByComparingTo("2500");
    }

    @Test
    @DisplayName("ayni arac + saat cakismasi 409 (DuplicateResource)")
    void vehicleConflict() {
        asCustomer(10L);
        when(appointmentRepository.existsVehicleBusy(1L, TOMORROW_10, -1L)).thenReturn(true);
        assertThatThrownBy(() -> service.create(request(TOMORROW_10)))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    @DisplayName("kapasite dolu ise 409 (musait usta sayisi kadar randevu)")
    void capacityFull() {
        asCustomer(10L);
        when(appointmentRepository.countTakenAt(TOMORROW_10, -1L)).thenReturn(2L);
        assertThatThrownBy(() -> service.create(request(TOMORROW_10)))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("dolu");
    }

    @Test
    @DisplayName("gecmis zaman reddedilir")
    void pastRejected() {
        asCustomer(10L);
        assertThatThrownBy(() -> service.create(request(NOW.minusHours(1))))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("Geçmiş");
    }

    @Test
    @DisplayName("kapali gun (pazar) reddedilir")
    void sundayRejected() {
        asCustomer(10L);
        LocalDateTime sunday = LocalDateTime.of(2026, 10, 11, 10, 0);
        assertThatThrownBy(() -> service.create(request(sunday)))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("kapalıdır");
    }

    @Test
    @DisplayName("ogle arasi / dilim disi saat reddedilir")
    void offGridRejected() {
        asCustomer(10L);
        assertThatThrownBy(() -> service.create(request(NOW.plusDays(1).withHour(12))))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> service.create(request(NOW.plusDays(1).withHour(10).withMinute(30))))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> service.create(request(NOW.plusDays(1).withHour(20))))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    @DisplayName("60 gunden uzak tarih reddedilir")
    void tooFarRejected() {
        asCustomer(10L);
        assertThatThrownBy(() -> service.create(request(NOW.plusDays(90).withHour(10))))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    @DisplayName("yonetici: musait olmayan usta atanamaz")
    void unavailableMechanic() {
        asAdmin();
        when(mechanicRepository.findById(7L)).thenReturn(Optional.of(mechanic(7, false)));
        ServiceAppointmentRequest req = request(TOMORROW_10);
        req.setMechanicId(7L);
        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("müsait değil");
    }

    @Test
    @DisplayName("yonetici: ayni saatte baska isi olan usta atanamaz")
    void busyMechanic() {
        asAdmin();
        when(mechanicRepository.findById(7L)).thenReturn(Optional.of(mechanic(7, true)));
        when(appointmentRepository.existsMechanicBusy(7L, TOMORROW_10, -1L)).thenReturn(true);
        ServiceAppointmentRequest req = request(TOMORROW_10);
        req.setMechanicId(7L);
        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    @DisplayName("var olmayan arac 404")
    void vehicleNotFound() {
        asAdmin();
        when(vehicleRepository.findById(1L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.create(request(TOMORROW_10)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("getById: var olmayan id 404")
    void getByIdNotFound() {
        asAdmin();
        when(appointmentRepository.findById(123L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getById(123L)).isInstanceOf(ResourceNotFoundException.class);
    }

    // ---------------- getSlots ----------------

    @Test
    @DisplayName("slots: kapali gun open=false, slot yok")
    void slotsClosedDay() {
        asCustomer(10L);
        SlotsResponse r = service.getSlots(LocalDate.of(2026, 10, 11), null);
        assertThat(r.isOpen()).isFalse();
        assertThat(r.getSlots()).isEmpty();
    }

    @Test
    @DisplayName("slots: acik gun 8 dilim, ogle arasi yok; dolu ve arac-mesgul saatler isaretlenir")
    void slotsOpenDay() {
        asCustomer(10L);
        LocalDate day = LocalDate.of(2026, 10, 6);
        LocalDateTime nine = day.atTime(9, 0);
        LocalDateTime ten = day.atTime(10, 0);
        when(appointmentRepository.findTakenDates(day.atStartOfDay(), day.plusDays(1).atStartOfDay()))
                .thenReturn(List.of(nine, nine)); // kapasite 2 -> 09:00 dolu
        when(appointmentRepository.findVehicleTakenDates(1L, day.atStartOfDay(), day.plusDays(1).atStartOfDay()))
                .thenReturn(List.of(ten));

        SlotsResponse r = service.getSlots(day, 1L);

        assertThat(r.isOpen()).isTrue();
        assertThat(r.getCapacity()).isEqualTo(2);
        assertThat(r.getSlots()).extracting(SlotsResponse.Slot::getTime)
                .containsExactly("09:00", "10:00", "11:00", "13:00", "14:00", "15:00", "16:00", "17:00");
        assertThat(r.getSlots().get(0).getReason()).isEqualTo("DOLU");
        assertThat(r.getSlots().get(1).getReason()).isEqualTo("ARAC_MESGUL");
        assertThat(r.getSlots().get(2).isAvailable()).isTrue();
    }

    @Test
    @DisplayName("slots: bugun sabah 08:00 iken tum dilimler gelecekte, hepsi musait")
    void slotsTodayAllFuture() {
        asCustomer(10L);
        SlotsResponse r = service.getSlots(NOW.toLocalDate(), null);
        assertThat(r.getSlots()).allMatch(SlotsResponse.Slot::isAvailable);
    }

    @Test
    @DisplayName("slots: baskasinin araci icin sorgu 404")
    void slotsOthersVehicle() {
        asCustomer(99L);
        assertThatThrownBy(() -> service.getSlots(LocalDate.of(2026, 10, 6), 1L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
