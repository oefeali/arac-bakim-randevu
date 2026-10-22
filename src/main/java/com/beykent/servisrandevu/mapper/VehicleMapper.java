package com.beykent.servisrandevu.mapper;

import com.beykent.servisrandevu.dto.request.VehicleRequest;
import com.beykent.servisrandevu.dto.response.VehicleResponse;
import com.beykent.servisrandevu.entity.Customer;
import com.beykent.servisrandevu.entity.Vehicle;
import org.springframework.stereotype.Component;

/**
 * Vehicle <-> DTO donusturucusu.
 * Musteri iliskisi servis katmaninda set edilir; mapper yalnizca alanlari tasir.
 */
@Component
public class VehicleMapper {

    /** Request -> yeni Entity (customer iliskisi haric; servis katmani atar). */
    public Vehicle toEntity(VehicleRequest request) {
        return Vehicle.builder()
                .plate(request.getPlate())
                .brand(request.getBrand())
                .model(request.getModel())
                .modelYear(request.getModelYear())
                .mileage(request.getMileage())
                .imageUrl(request.getImageUrl())
                .inspectionDate(request.getInspectionDate())
                .nextServiceDate(request.getNextServiceDate())
                .nextServiceMileage(request.getNextServiceMileage())
                .build();
    }

    /** Var olan entity'yi gunceller (plaka/marka/model/yil/km/hatirlatmalar). */
    public void updateEntity(Vehicle entity, VehicleRequest request) {
        entity.setPlate(request.getPlate());
        entity.setBrand(request.getBrand());
        entity.setModel(request.getModel());
        entity.setModelYear(request.getModelYear());
        entity.setMileage(request.getMileage());
        entity.setImageUrl(request.getImageUrl());
        entity.setInspectionDate(request.getInspectionDate());
        entity.setNextServiceDate(request.getNextServiceDate());
        entity.setNextServiceMileage(request.getNextServiceMileage());
    }

    /** Entity -> Response (musteri id + tam ad ile). */
    public VehicleResponse toResponse(Vehicle entity) {
        Customer owner = entity.getCustomer();
        return VehicleResponse.builder()
                .id(entity.getId())
                .plate(entity.getPlate())
                .brand(entity.getBrand())
                .model(entity.getModel())
                .modelYear(entity.getModelYear())
                .mileage(entity.getMileage())
                .customerId(owner != null ? owner.getId() : null)
                .customerName(owner != null ? owner.getFirstName() + " " + owner.getLastName() : null)
                .imageUrl(entity.getImageUrl())
                .inspectionDate(entity.getInspectionDate())
                .nextServiceDate(entity.getNextServiceDate())
                .nextServiceMileage(entity.getNextServiceMileage())
                .build();
    }
}
