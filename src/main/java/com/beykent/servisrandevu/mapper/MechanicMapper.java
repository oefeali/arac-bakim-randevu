package com.beykent.servisrandevu.mapper;

import com.beykent.servisrandevu.dto.request.MechanicRequest;
import com.beykent.servisrandevu.dto.response.MechanicResponse;
import com.beykent.servisrandevu.entity.Mechanic;
import org.springframework.stereotype.Component;

/**
 * Mechanic <-> DTO donusturucusu.
 */
@Component
public class MechanicMapper {

    /** Request -> yeni Entity. available belirtilmezse true varsayilir. */
    public Mechanic toEntity(MechanicRequest request) {
        return Mechanic.builder()
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .specialization(request.getSpecialization())
                .available(request.getAvailable() == null || request.getAvailable())
                .build();
    }

    /** Var olan entity'yi gunceller. */
    public void updateEntity(Mechanic entity, MechanicRequest request) {
        entity.setFirstName(request.getFirstName());
        entity.setLastName(request.getLastName());
        entity.setSpecialization(request.getSpecialization());
        if (request.getAvailable() != null) {
            entity.setAvailable(request.getAvailable());
        }
    }

    /** Entity -> Response. */
    public MechanicResponse toResponse(Mechanic entity) {
        return MechanicResponse.builder()
                .id(entity.getId())
                .firstName(entity.getFirstName())
                .lastName(entity.getLastName())
                .specialization(entity.getSpecialization())
                .available(entity.isAvailable())
                .build();
    }
}
