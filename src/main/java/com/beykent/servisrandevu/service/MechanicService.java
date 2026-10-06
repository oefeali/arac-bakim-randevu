package com.beykent.servisrandevu.service;

import com.beykent.servisrandevu.dto.request.MechanicRequest;
import com.beykent.servisrandevu.dto.response.MechanicResponse;
import com.beykent.servisrandevu.dto.response.PageResponse;
import org.springframework.data.domain.Pageable;

/**
 * Usta is mantigi sozlesmesi.
 */
public interface MechanicService {

    MechanicResponse create(MechanicRequest request);

    MechanicResponse getById(Long id);

    PageResponse<MechanicResponse> getAll(Pageable pageable);

    MechanicResponse update(Long id, MechanicRequest request);

    void delete(Long id);

    /** Ek uc nokta: yalnizca musait ustalari listele. */
    PageResponse<MechanicResponse> getAvailable(Pageable pageable);
}
