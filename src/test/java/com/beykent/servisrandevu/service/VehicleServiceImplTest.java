package com.beykent.servisrandevu.service;

import com.beykent.servisrandevu.dto.request.VehicleRequest;
import com.beykent.servisrandevu.dto.response.VehicleResponse;
import com.beykent.servisrandevu.entity.Customer;
import com.beykent.servisrandevu.entity.Vehicle;
import com.beykent.servisrandevu.enums.AppointmentStatus;
import com.beykent.servisrandevu.exception.BusinessRuleException;
import com.beykent.servisrandevu.exception.DuplicateResourceException;
import com.beykent.servisrandevu.exception.InvalidRequestException;
import com.beykent.servisrandevu.exception.ResourceNotFoundException;
import com.beykent.servisrandevu.mapper.ServiceAppointmentMapper;
import com.beykent.servisrandevu.mapper.VehicleMapper;
import com.beykent.servisrandevu.repository.CustomerRepository;
import com.beykent.servisrandevu.repository.ServiceAppointmentRepository;
import com.beykent.servisrandevu.repository.VehicleRepository;
import com.beykent.servisrandevu.security.CurrentUser;
import com.beykent.servisrandevu.service.impl.VehicleServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Arac is kurallari birim testleri: plaka normalizasyonu/benzersizligi, sahiplik, silme korumalari.
 */
@ExtendWith(MockitoExtension.class)
class VehicleServiceImplTest {

    @Mock private VehicleRepository vehicleRepository;
    @Mock private CustomerRepository customerRepository;
    @Mock private ServiceAppointmentRepository appointmentRepository;
    @Mock private CurrentUser currentUser;
    @Mock private GuestPolicy guestPolicy;

    private VehicleServiceImpl service;
    private Customer owner;

    @BeforeEach
    void setUp() {
        service = new VehicleServiceImpl(vehicleRepository, customerRepository, appointmentRepository,
                new VehicleMapper(), new ServiceAppointmentMapper(new com.beykent.servisrandevu.service.BookingPolicy(
                        new com.beykent.servisrandevu.config.BookingProperties(9, 18, 60, 12, 13, java.util.Set.of(), 60, 2),
                        java.time.Clock.systemDefaultZone())), currentUser, guestPolicy);
        owner = Customer.builder().id(1L).firstName("Ahmet").lastName("Yilmaz").build();
        lenient().when(customerRepository.findById(1L)).thenReturn(Optional.of(owner));
        lenient().when(vehicleRepository.save(any(Vehicle.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private void asAdmin() {
        lenient().when(currentUser.isAdmin()).thenReturn(true);
    }

    private void asCustomer(long customerId) {
        lenient().when(currentUser.isAdmin()).thenReturn(false);
        lenient().when(currentUser.customerId()).thenReturn(customerId);
    }

    private VehicleRequest request(Long customerId) {
        return VehicleRequest.builder()
                .plate("34abc34").brand("Toyota").model("Corolla")
                .modelYear(2020).mileage(50000).customerId(customerId)
                .build();
    }

    @Test
    @DisplayName("create: plaka normalize edilir ve yinelenen plaka 409 verir")
    void create_duplicatePlate() {
        asAdmin();
        when(vehicleRepository.existsByPlate("34 ABC 34")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request(1L)))
                .isInstanceOf(DuplicateResourceException.class);
        verify(vehicleRepository, never()).save(any());
    }

    @Test
    @DisplayName("create: yonetici sahibi secmezse 400")
    void create_adminMustPickOwner() {
        asAdmin();
        assertThatThrownBy(() -> service.create(request(null)))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    @DisplayName("create: yonetici var olmayan musteri secerse 404")
    void create_customerNotFound() {
        asAdmin();
        when(customerRepository.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.create(request(9L)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("create: yonetici gecerli istekle kaydeder; plaka standart bicimde saklanir")
    void create_adminSuccess() {
        asAdmin();
        VehicleResponse response = service.create(request(1L));

        assertThat(response.getPlate()).isEqualTo("34 ABC 34");
        assertThat(response.getCustomerId()).isEqualTo(1L);
        assertThat(response.getCustomerName()).isEqualTo("Ahmet Yilmaz");
    }

    @Test
    @DisplayName("create: musteri hesabi icin istekteki customerId yok sayilir, arac kendisine kaydedilir")
    void create_customerForcedToSelf() {
        asCustomer(1L);
        VehicleResponse response = service.create(request(777L)); // baskasinin id'si gonderilse de

        assertThat(response.getCustomerId()).isEqualTo(1L);
        verify(customerRepository, never()).findById(777L);
    }

    @Test
    @DisplayName("getById: musteri baskasinin aracini goremez (404)")
    void getById_othersVehicle() {
        Vehicle v = Vehicle.builder().id(5L).plate("34 X 11").customer(owner).build();
        when(vehicleRepository.findById(5L)).thenReturn(Optional.of(v));
        asCustomer(2L);

        assertThatThrownBy(() -> service.getById(5L)).isInstanceOf(ResourceNotFoundException.class);

        asCustomer(1L);
        assertThat(service.getById(5L).getId()).isEqualTo(5L);
    }

    @Test
    @DisplayName("update: musteri sahibi degistiremez (customerId yok sayilir)")
    void update_customerCannotChangeOwner() {
        Vehicle v = Vehicle.builder().id(5L).plate("34 X 11").customer(owner).build();
        when(vehicleRepository.findById(5L)).thenReturn(Optional.of(v));
        asCustomer(1L);

        VehicleResponse r = service.update(5L, request(2L));

        assertThat(r.getCustomerId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("delete: yonetici aktif randevusu olan araci silemez")
    void delete_adminBlockedByActive() {
        Vehicle v = Vehicle.builder().id(5L).customer(owner).build();
        when(vehicleRepository.findById(5L)).thenReturn(Optional.of(v));
        when(appointmentRepository.existsByVehicleIdAndStatusIn(5L, AppointmentStatus.ACTIVE)).thenReturn(true);
        asAdmin();

        assertThatThrownBy(() -> service.delete(5L)).isInstanceOf(BusinessRuleException.class);
        verify(vehicleRepository, never()).delete(any(Vehicle.class));
    }

    @Test
    @DisplayName("delete: musteri servis gecmisi olan araci silemez; gecmisi yoksa siler")
    void delete_customerRules() {
        Vehicle v = Vehicle.builder().id(5L).customer(owner).build();
        when(vehicleRepository.findById(5L)).thenReturn(Optional.of(v));
        asCustomer(1L);

        when(appointmentRepository.existsByVehicleId(5L)).thenReturn(true);
        assertThatThrownBy(() -> service.delete(5L)).isInstanceOf(BusinessRuleException.class);

        when(appointmentRepository.existsByVehicleId(5L)).thenReturn(false);
        service.delete(5L);
        verify(vehicleRepository).delete(v);
    }
}