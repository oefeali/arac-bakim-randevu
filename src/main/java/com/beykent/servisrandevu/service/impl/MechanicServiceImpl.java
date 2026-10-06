package com.beykent.servisrandevu.service.impl;

import com.beykent.servisrandevu.dto.request.MechanicRequest;
import com.beykent.servisrandevu.dto.response.MechanicResponse;
import com.beykent.servisrandevu.dto.response.PageResponse;
import com.beykent.servisrandevu.entity.Mechanic;
import com.beykent.servisrandevu.enums.AppointmentStatus;
import com.beykent.servisrandevu.exception.BusinessRuleException;
import com.beykent.servisrandevu.exception.ResourceNotFoundException;
import com.beykent.servisrandevu.mapper.MechanicMapper;
import com.beykent.servisrandevu.repository.MechanicRepository;
import com.beykent.servisrandevu.repository.ServiceAppointmentRepository;
import com.beykent.servisrandevu.service.MechanicService;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Usta is mantigi uygulamasi.
 */
@Service
@Transactional
public class MechanicServiceImpl implements MechanicService {

    private final MechanicRepository mechanicRepository;
    private final ServiceAppointmentRepository appointmentRepository;
    private final MechanicMapper mechanicMapper;

    public MechanicServiceImpl(MechanicRepository mechanicRepository,
                               ServiceAppointmentRepository appointmentRepository,
                               MechanicMapper mechanicMapper) {
        this.mechanicRepository = mechanicRepository;
        this.appointmentRepository = appointmentRepository;
        this.mechanicMapper = mechanicMapper;
    }

    @Override
    public MechanicResponse create(MechanicRequest request) {
        return mechanicMapper.toResponse(mechanicRepository.save(mechanicMapper.toEntity(request)));
    }

    @Override
    @Transactional(readOnly = true)
    public MechanicResponse getById(Long id) {
        return mechanicMapper.toResponse(findMechanicOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<MechanicResponse> getAll(Pageable pageable) {
        return PageResponse.of(mechanicRepository.findAll(pageable), mechanicMapper::toResponse);
    }

    @Override
    public MechanicResponse update(Long id, MechanicRequest request) {
        Mechanic mechanic = findMechanicOrThrow(id);
        mechanicMapper.updateEntity(mechanic, request);
        return mechanicMapper.toResponse(mechanicRepository.save(mechanic));
    }

    @Override
    public void delete(Long id) {
        Mechanic mechanic = findMechanicOrThrow(id);
        if (appointmentRepository.existsByMechanicIdAndStatus(id, AppointmentStatus.DEVAM_EDIYOR)) {
            throw new BusinessRuleException("Devam eden işi olan usta silinemez. Önce işi tamamlayın veya iptal edin.");
        }
        // Once bu ustaya atanmis randevulardaki atamayi kaldir (FK ihlalini onler, gecmis korunur)
        appointmentRepository.unassignMechanic(id);
        mechanicRepository.delete(mechanic);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<MechanicResponse> getAvailable(Pageable pageable) {
        return PageResponse.of(mechanicRepository.findByAvailableTrue(pageable), mechanicMapper::toResponse);
    }

    // ---- yardimci ----
    private Mechanic findMechanicOrThrow(Long id) {
        return mechanicRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usta", "id", id));
    }
}
