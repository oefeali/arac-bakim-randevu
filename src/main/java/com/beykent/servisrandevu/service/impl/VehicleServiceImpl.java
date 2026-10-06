package com.beykent.servisrandevu.service.impl;

import com.beykent.servisrandevu.dto.request.VehicleRequest;
import com.beykent.servisrandevu.dto.response.PageResponse;
import com.beykent.servisrandevu.dto.response.ServiceAppointmentResponse;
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
import com.beykent.servisrandevu.repository.spec.VehicleSpecifications;
import com.beykent.servisrandevu.security.CurrentUser;
import com.beykent.servisrandevu.service.GuestPolicy;
import com.beykent.servisrandevu.service.VehicleService;
import com.beykent.servisrandevu.util.PlateUtil;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Arac is mantigi uygulamasi.
 *
 * <p>Is kurallari:
 * <ul>
 *     <li>Plaka normalize edilir ve benzersiz olmalidir.</li>
 *     <li>Arac var olan bir musteriye baglanir. Musteri hesabi yalnizca kendi adina arac ekler;
 *         yonetici sahibi secer.</li>
 *     <li><b>Sahiplik:</b> musteri baskasinin aracini goremez/degistiremez ({@code 404}).</li>
 *     <li>Silme: yonetici aktif randevusu olan araci silemez; musteri servis gecmisi olan araci silemez.</li>
 * </ul>
 */
@Service
@Transactional
public class VehicleServiceImpl implements VehicleService {

    private final VehicleRepository vehicleRepository;
    private final CustomerRepository customerRepository;
    private final ServiceAppointmentRepository appointmentRepository;
    private final VehicleMapper vehicleMapper;
    private final ServiceAppointmentMapper appointmentMapper;
    private final CurrentUser currentUser;
    private final GuestPolicy guestPolicy;

    public VehicleServiceImpl(VehicleRepository vehicleRepository,
                              CustomerRepository customerRepository,
                              ServiceAppointmentRepository appointmentRepository,
                              VehicleMapper vehicleMapper,
                              ServiceAppointmentMapper appointmentMapper,
                              CurrentUser currentUser,
                              GuestPolicy guestPolicy) {
        this.guestPolicy = guestPolicy;
        this.vehicleRepository = vehicleRepository;
        this.customerRepository = customerRepository;
        this.appointmentRepository = appointmentRepository;
        this.vehicleMapper = vehicleMapper;
        this.appointmentMapper = appointmentMapper;
        this.currentUser = currentUser;
    }

    @Override
    public VehicleResponse create(VehicleRequest request) {
        String plate = PlateUtil.normalize(request.getPlate());
        // Is kurali: plaka benzersiz olmali
        if (vehicleRepository.existsByPlate(plate)) {
            throw new DuplicateResourceException("Bu plaka zaten kayıtlı: " + plate);
        }
        Customer owner = resolveOwnerForWrite(request.getCustomerId());
        guestPolicy.checkVehicleQuota(owner.getId()); // yalnizca misafir hesaplarinda calisir

        Vehicle vehicle = vehicleMapper.toEntity(request);
        vehicle.setPlate(plate);
        vehicle.setCustomer(owner);
        return vehicleMapper.toResponse(vehicleRepository.save(vehicle));
    }

    @Override
    @Transactional(readOnly = true)
    public VehicleResponse getById(Long id) {
        return vehicleMapper.toResponse(findAccessibleOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<VehicleResponse> getAll(String q, Pageable pageable) {
        Specification<Vehicle> spec = Specification.allOf(
                VehicleSpecifications.ofCustomer(currentUser.isAdmin() ? null : currentUser.customerId()),
                VehicleSpecifications.search(q));
        return PageResponse.of(vehicleRepository.findAll(spec, pageable), vehicleMapper::toResponse);
    }

    @Override
    public VehicleResponse update(Long id, VehicleRequest request) {
        Vehicle vehicle = findAccessibleOrThrow(id);
        String plate = PlateUtil.normalize(request.getPlate());

        // Is kurali: plaka benzersiz (kendi kaydi haric)
        if (vehicleRepository.existsByPlateAndIdNot(plate, id)) {
            throw new DuplicateResourceException("Bu plaka zaten kayıtlı: " + plate);
        }

        vehicleMapper.updateEntity(vehicle, request);
        vehicle.setPlate(plate);

        // Sahip degisikligi yalnizca yonetici icin; musterinin gonderdigi customerId yok sayilir
        if (currentUser.isAdmin() && request.getCustomerId() != null
                && !request.getCustomerId().equals(vehicle.getCustomer().getId())) {
            vehicle.setCustomer(findCustomerOrThrow(request.getCustomerId()));
        }
        return vehicleMapper.toResponse(vehicleRepository.save(vehicle));
    }

    @Override
    public void delete(Long id) {
        Vehicle vehicle = findAccessibleOrThrow(id);
        if (currentUser.isAdmin()) {
            if (appointmentRepository.existsByVehicleIdAndStatusIn(id, AppointmentStatus.ACTIVE)) {
                throw new BusinessRuleException(
                        "Aktif randevusu olan araç silinemez. Önce randevuları tamamlayın veya iptal edin.");
            }
        } else if (appointmentRepository.existsByVehicleId(id)) {
            throw new BusinessRuleException(
                    "Servis geçmişi olan araç silinemez. Yardım için servisle iletişime geçin.");
        }
        vehicleRepository.delete(vehicle);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ServiceAppointmentResponse> getServiceHistory(Long vehicleId, Pageable pageable) {
        findAccessibleOrThrow(vehicleId); // sahiplik + varlik denetimi
        return PageResponse.of(appointmentRepository.findByVehicleId(vehicleId, pageable), appointmentMapper::toResponse);
    }

    // ---- yardimcilar ----

    /** Arac yoksa VEYA baskasinin ise 404 (varligi sizdirilmaz). */
    private Vehicle findAccessibleOrThrow(Long id) {
        Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Araç", "id", id));
        if (!currentUser.isAdmin() && !vehicle.getCustomer().getId().equals(currentUser.customerId())) {
            throw new ResourceNotFoundException("Araç", "id", id);
        }
        return vehicle;
    }

    /** Yazma icin sahip: musteri -> kendisi; yonetici -> istekte belirtilen musteri (zorunlu). */
    private Customer resolveOwnerForWrite(Long requestedCustomerId) {
        if (!currentUser.isAdmin()) {
            return findCustomerOrThrow(currentUser.customerId());
        }
        if (requestedCustomerId == null) {
            throw new InvalidRequestException("Araç sahibi (müşteri) seçilmelidir.");
        }
        return findCustomerOrThrow(requestedCustomerId);
    }

    private Customer findCustomerOrThrow(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Müşteri", "id", id));
    }
}