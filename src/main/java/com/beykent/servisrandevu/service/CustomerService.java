package com.beykent.servisrandevu.service;

import com.beykent.servisrandevu.dto.request.CustomerRequest;
import com.beykent.servisrandevu.dto.response.CustomerResponse;
import com.beykent.servisrandevu.dto.response.PageResponse;
import com.beykent.servisrandevu.dto.response.VehicleResponse;
import org.springframework.data.domain.Pageable;

/**
 * Musteri is mantigi sozlesmesi (yalnizca yonetici).
 * Interface + impl ayrimi: test edilebilirligi ve gevsek bagliligi (DIP) saglar.
 */
public interface CustomerService {

    CustomerResponse create(CustomerRequest request);

    CustomerResponse getById(Long id);

    /** Sayfali liste; {@code q} verilirse ad/soyad/telefon/e-posta icinde arar. */
    PageResponse<CustomerResponse> getAll(String q, Pageable pageable);

    CustomerResponse update(Long id, CustomerRequest request);

    void delete(Long id);

    /** Ek uc nokta: bir musterinin araclarini sayfali listele. */
    PageResponse<VehicleResponse> getVehiclesByCustomer(Long customerId, Pageable pageable);
}