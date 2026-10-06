package com.beykent.servisrandevu.service.impl;

import com.beykent.servisrandevu.dto.request.CustomerRequest;
import com.beykent.servisrandevu.dto.response.CustomerResponse;
import com.beykent.servisrandevu.dto.response.PageResponse;
import com.beykent.servisrandevu.dto.response.VehicleResponse;
import com.beykent.servisrandevu.entity.Customer;
import com.beykent.servisrandevu.enums.AppointmentStatus;
import com.beykent.servisrandevu.exception.BusinessRuleException;
import com.beykent.servisrandevu.exception.DuplicateResourceException;
import com.beykent.servisrandevu.exception.ResourceNotFoundException;
import com.beykent.servisrandevu.mapper.CustomerMapper;
import com.beykent.servisrandevu.mapper.VehicleMapper;
import com.beykent.servisrandevu.repository.AppUserRepository;
import com.beykent.servisrandevu.repository.CustomerRepository;
import com.beykent.servisrandevu.repository.ServiceAppointmentRepository;
import com.beykent.servisrandevu.repository.VehicleRepository;
import com.beykent.servisrandevu.repository.spec.CustomerSpecifications;
import com.beykent.servisrandevu.service.CustomerService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Musteri is mantigi uygulamasi (yalnizca yonetici erisir; URL + controller duzeyinde korunur).
 *
 * <p>Bagimliliklar constructor injection ile alinir (field injection YASAK).
 * Sinif seviyesinde {@code @Transactional}; salt-okunur metotlar ayrica isaretlenir.
 *
 * <p>Is kurallari: e-posta benzersiz; aktif randevusu olan musteri silinemez;
 * musteri silinirken bagli giris hesabi da kaldirilir.
 */
@Service
@Transactional
public class CustomerServiceImpl implements CustomerService {

    private final CustomerRepository customerRepository;
    private final VehicleRepository vehicleRepository;
    private final ServiceAppointmentRepository appointmentRepository;
    private final AppUserRepository userRepository;
    private final CustomerMapper customerMapper;
    private final VehicleMapper vehicleMapper;
    private final com.beykent.servisrandevu.config.UploadStorage uploadStorage;

    public CustomerServiceImpl(CustomerRepository customerRepository,
                               VehicleRepository vehicleRepository,
                               ServiceAppointmentRepository appointmentRepository,
                               AppUserRepository userRepository,
                               CustomerMapper customerMapper,
                               VehicleMapper vehicleMapper,
                               com.beykent.servisrandevu.config.UploadStorage uploadStorage) {
        this.uploadStorage = uploadStorage;
        this.customerRepository = customerRepository;
        this.vehicleRepository = vehicleRepository;
        this.appointmentRepository = appointmentRepository;
        this.userRepository = userRepository;
        this.customerMapper = customerMapper;
        this.vehicleMapper = vehicleMapper;
    }

    @Override
    public CustomerResponse create(CustomerRequest request) {
        Customer entity = customerMapper.toEntity(request);
        if (entity.getEmail() != null && customerRepository.existsByEmailIgnoreCase(entity.getEmail())) {
            throw new DuplicateResourceException("Bu e-posta zaten kayıtlı: " + entity.getEmail());
        }
        return customerMapper.toResponse(customerRepository.save(entity), 0);
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerResponse getById(Long id) {
        Customer customer = findCustomerOrThrow(id);
        return customerMapper.toResponse(customer, vehicleRepository.countByCustomerId(id));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CustomerResponse> getAll(String q, Pageable pageable) {
        Page<Customer> page = customerRepository.findAll(Specification.allOf(CustomerSpecifications.search(q)), pageable);
        // arac sayilari tek toplu sorguyla: kart basina sorgu (N+1) yok
        Map<Long, Long> counts = vehicleCounts(page.getContent());
        return PageResponse.of(page, c -> customerMapper.toResponse(c, counts.getOrDefault(c.getId(), 0L)));
    }

    @Override
    public CustomerResponse update(Long id, CustomerRequest request) {
        Customer customer = findCustomerOrThrow(id);
        customerMapper.updateEntity(customer, request);
        if (customer.getEmail() != null
                && customerRepository.existsByEmailIgnoreCaseAndIdNot(customer.getEmail(), id)) {
            throw new DuplicateResourceException("Bu e-posta zaten kayıtlı: " + customer.getEmail());
        }
        Customer saved = customerRepository.save(customer);
        return customerMapper.toResponse(saved, vehicleRepository.countByCustomerId(id));
    }

    @Override
    public void delete(Long id) {
        Customer customer = findCustomerOrThrow(id);
        if (appointmentRepository.existsByVehicleCustomerIdAndStatusIn(id, AppointmentStatus.ACTIVE)) {
            throw new BusinessRuleException(
                    "Aktif randevusu olan müşteri silinemez. Önce randevuları tamamlayın veya iptal edin.");
        }
        java.util.List<String> photos = vehicleRepository.findByCustomerId(id, org.springframework.data.domain.Pageable.unpaged())
                .stream().map(com.beykent.servisrandevu.entity.Vehicle::getImageUrl).toList();
        userRepository.deleteByCustomerId(id); // giris hesabi (varsa) once kalkar: FK ihlali olmaz
        // cascade + orphanRemoval sayesinde musterinin araclari (ve gecmis randevulari) da silinir
        customerRepository.delete(customer);
        // yetim dosya birakma: islem basariyla bitince fotograflari sil
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            photos.forEach(uploadStorage::deleteQuietly);
                        }
                    });
        } else {
            photos.forEach(uploadStorage::deleteQuietly);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<VehicleResponse> getVehiclesByCustomer(Long customerId, Pageable pageable) {
        // Once musterinin varligini dogrula; yoksa 404
        if (!customerRepository.existsById(customerId)) {
            throw new ResourceNotFoundException("Müşteri", "id", customerId);
        }
        return PageResponse.of(vehicleRepository.findByCustomerId(customerId, pageable), vehicleMapper::toResponse);
    }

    // ---- yardimcilar ----
    private Customer findCustomerOrThrow(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Müşteri", "id", id));
    }

    private Map<Long, Long> vehicleCounts(List<Customer> customers) {
        Map<Long, Long> result = new HashMap<>();
        if (customers.isEmpty()) {
            return result;
        }
        List<Long> ids = customers.stream().map(Customer::getId).toList();
        for (Object[] row : customerRepository.countVehiclesByCustomerIds(ids)) {
            result.put((Long) row[0], (Long) row[1]);
        }
        return result;
    }
}