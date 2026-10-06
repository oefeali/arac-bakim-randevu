package com.beykent.servisrandevu.service;

import com.beykent.servisrandevu.dto.request.VehicleRequest;
import com.beykent.servisrandevu.dto.response.PageResponse;
import com.beykent.servisrandevu.dto.response.ServiceAppointmentResponse;
import com.beykent.servisrandevu.dto.response.VehicleResponse;
import org.springframework.data.domain.Pageable;

/**
 * Arac is mantigi sozlesmesi.
 *
 * <p>Yetki: yonetici tum araclari, musteri yalnizca kendi araclarini gorur/yonetir.
 * Baskasinin aracina erisim {@code 404} ile sonuclanir.
 */
public interface VehicleService {

    VehicleResponse create(VehicleRequest request);

    VehicleResponse getById(Long id);

    /** Sayfali liste; {@code q} verilirse plaka/marka/model/sahip adinda arar. Musteri icin kapsam otomatik daraltilir. */
    PageResponse<VehicleResponse> getAll(String q, Pageable pageable);

    VehicleResponse update(Long id, VehicleRequest request);

    void delete(Long id);

    /** Ek uc nokta: bir aracin servis gecmisini sayfali listele. */
    PageResponse<ServiceAppointmentResponse> getServiceHistory(Long vehicleId, Pageable pageable);
}