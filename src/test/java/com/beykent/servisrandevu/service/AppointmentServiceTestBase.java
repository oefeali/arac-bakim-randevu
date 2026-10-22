package com.beykent.servisrandevu.service;

import org.springframework.context.ApplicationEventPublisher;
import com.beykent.servisrandevu.config.SiteProperties;
import com.beykent.servisrandevu.notification.AppointmentMails;
import com.beykent.servisrandevu.config.BookingProperties;
import com.beykent.servisrandevu.dto.request.ServiceAppointmentRequest;
import com.beykent.servisrandevu.entity.Customer;
import com.beykent.servisrandevu.entity.Mechanic;
import com.beykent.servisrandevu.entity.ServiceAppointment;
import com.beykent.servisrandevu.entity.Vehicle;
import com.beykent.servisrandevu.enums.AppointmentStatus;
import com.beykent.servisrandevu.enums.ServiceType;
import com.beykent.servisrandevu.mapper.ServiceAppointmentMapper;
import com.beykent.servisrandevu.repository.BookingLockRepository;
import com.beykent.servisrandevu.repository.MechanicRepository;
import com.beykent.servisrandevu.repository.ServiceAppointmentRepository;
import com.beykent.servisrandevu.repository.VehicleRepository;
import com.beykent.servisrandevu.security.CurrentUser;
import com.beykent.servisrandevu.service.impl.ServiceAppointmentServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;

/**
 * Randevu servisi testleri icin ortak kurulum.
 *
 * <p>Zaman sabitlenmistir (Pazartesi 2026-10-05 08:00); repository'ler ve oturum kullanicisi mock'tur.
 * Politika ({@link BookingPolicy}) gercek nesnedir, boylece kurallar uctan uca test edilir.
 * Iki musait usta = bir saat diliminde en fazla 2 randevu.
 */
@ExtendWith(MockitoExtension.class)
abstract class AppointmentServiceTestBase {

    static final ZoneId ZONE = ZoneId.of("Europe/Istanbul");
    /** Sabit "simdi": Pazartesi 08:00 */
    static final LocalDateTime NOW = LocalDateTime.of(2026, 10, 5, 8, 0);
    /** Yarin (Sali) 10:00: gecerli bir randevu saati. */
    static final LocalDateTime TOMORROW_10 = NOW.plusDays(1).withHour(10);

    @Mock ServiceAppointmentRepository appointmentRepository;
    @Mock VehicleRepository vehicleRepository;
    @Mock MechanicRepository mechanicRepository;
    @Mock CurrentUser currentUser;
    @Mock BookingLockRepository bookingLock;
    @Mock GuestPolicy guestPolicy;
    @Mock ApplicationEventPublisher events;
    @Mock com.beykent.servisrandevu.repository.AppointmentItemRepository itemRepository;

    ServiceAppointmentServiceImpl service;
    Vehicle vehicle;

    @BeforeEach
    void baseSetUp() {
        Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        BookingPolicy policy = new BookingPolicy(
                new BookingProperties(9, 18, 60, 12, 13, Set.of(DayOfWeek.SUNDAY), 60, 2), clock);
        service = new ServiceAppointmentServiceImpl(appointmentRepository, vehicleRepository, mechanicRepository,
                new ServiceAppointmentMapper(policy), currentUser, policy, bookingLock, guestPolicy,
                new SiteProperties("AutoServis", "", "", ""), events,
                new AppointmentMails(new SiteProperties("AutoServis", "", "", "")),
                new WorkshopSchedule(appointmentRepository, mechanicRepository, policy), itemRepository);

        Customer owner = Customer.builder().id(10L).firstName("Ahmet").lastName("Yilmaz").phone("5321112233").build();
        vehicle = Vehicle.builder().id(1L).plate("34 ABC 34").brand("Toyota").model("Corolla").customer(owner).build();
        lenient().when(vehicleRepository.findById(1L)).thenReturn(Optional.of(vehicle));
        lenient().when(mechanicRepository.countByAvailableTrue()).thenReturn(2L);
        lenient().when(appointmentRepository.save(any(ServiceAppointment.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    void asCustomer(long customerId) {
        lenient().when(currentUser.isAdmin()).thenReturn(false);
        lenient().when(currentUser.customerId()).thenReturn(customerId);
    }

    void asAdmin() {
        lenient().when(currentUser.isAdmin()).thenReturn(true);
    }

    ServiceAppointmentRequest request(LocalDateTime date) {
        return ServiceAppointmentRequest.builder()
                .appointmentDate(date).serviceType(ServiceType.PERIYODIK_BAKIM)
                .description("Yag degisimi").vehicleId(1L).build();
    }

    ServiceAppointment existing(AppointmentStatus status) {
        return ServiceAppointment.builder().id(5L).status(status).vehicle(vehicle)
                .appointmentDate(TOMORROW_10).serviceType(ServiceType.ARIZA).build();
    }

    /** Atolyedeki mevcut isler (cakisma sorgusunun dondurdugu): kapasite/arac/usta denetimi bunlarla yapilir. */
    void existingJobs(ServiceAppointment... jobs) {
        lenient().when(appointmentRepository.findActiveStartingBetween(any(), any())).thenReturn(List.of(jobs));
    }

    /** {@code id} numarali, verilen arac/usta ile {@code at} saatindeki 1 dilimlik is. */
    ServiceAppointment job(long id, Vehicle v, Mechanic m, LocalDateTime at) {
        return ServiceAppointment.builder().id(id).vehicle(v).mechanic(m).appointmentDate(at)
                .serviceType(ServiceType.MUAYENE).status(AppointmentStatus.BEKLEMEDE).build();
    }

    Vehicle otherVehicle(long id) {
        return Vehicle.builder().id(id).plate("06 X " + id).brand("A").model("B").customer(vehicle.getCustomer()).build();
    }

    Mechanic mechanic(long id, boolean available) {
        return Mechanic.builder().id(id).firstName("Hasan").lastName("Celik").available(available).build();
    }
}
