package com.beykent.servisrandevu.mapper;

import com.beykent.servisrandevu.dto.request.ServiceAppointmentRequest;
import com.beykent.servisrandevu.dto.response.ServiceAppointmentResponse;
import com.beykent.servisrandevu.entity.Customer;
import com.beykent.servisrandevu.entity.Mechanic;
import com.beykent.servisrandevu.entity.ServiceAppointment;
import com.beykent.servisrandevu.entity.Vehicle;
import com.beykent.servisrandevu.service.BookingPolicy;
import org.springframework.stereotype.Component;

/**
 * ServiceAppointment <-> DTO donusturucusu.
 * Vehicle/Mechanic iliskileri ve durum (status) servis katmaninda atanir.
 */
@Component
public class ServiceAppointmentMapper {

    private final BookingPolicy policy;

    public ServiceAppointmentMapper(BookingPolicy policy) {
        this.policy = policy;
    }

    /** Request -> yeni Entity (iliskiler, ucret ve status haric; bunlari servis katmani belirler). */
    public ServiceAppointment toEntity(ServiceAppointmentRequest request) {
        return ServiceAppointment.builder()
                .appointmentDate(request.getAppointmentDate())
                .serviceType(request.getServiceType())
                .description(request.getDescription())
                .build();
    }

    /**
     * Var olan entity'nin musteri tarafindan da degistirilebilen alanlarini gunceller.
     * Ucret/usta/durum servis katmaninda, yetkiye gore yonetilir.
     */
    public void updateEntity(ServiceAppointment entity, ServiceAppointmentRequest request) {
        entity.setAppointmentDate(request.getAppointmentDate());
        entity.setServiceType(request.getServiceType());
        entity.setDescription(request.getDescription());
    }

    /** Entity -> Response (arac, sahibi ve usta bilgisiyle zenginlestirilmis). */
    public ServiceAppointmentResponse toResponse(ServiceAppointment entity) {
        Vehicle vehicle = entity.getVehicle();
        Customer owner = vehicle != null ? vehicle.getCustomer() : null;
        Mechanic mechanic = entity.getMechanic();
        return ServiceAppointmentResponse.builder()
                .id(entity.getId())
                .appointmentDate(entity.getAppointmentDate())
                .endDate(entity.getAppointmentDate() == null ? null : policy.endOf(entity.getAppointmentDate(), entity.getServiceType()))
                .serviceType(entity.getServiceType())
                .status(entity.getStatus())
                .description(entity.getDescription())
                .estimatedCost(entity.getEstimatedCost())
                .finalCost(entity.getFinalCost())
                .pendingItemCount(entity.getPendingItemCount() == null ? 0 : entity.getPendingItemCount())
                .adminNote(entity.getAdminNote())
                .vehicleId(vehicle != null ? vehicle.getId() : null)
                .vehiclePlate(vehicle != null ? vehicle.getPlate() : null)
                .vehicleLabel(vehicle != null ? vehicle.getBrand() + " " + vehicle.getModel() : null)
                .customerId(owner != null ? owner.getId() : null)
                .customerName(owner != null ? owner.getFirstName() + " " + owner.getLastName() : null)
                .customerPhone(owner != null ? owner.getPhone() : null)
                .mechanicId(mechanic != null ? mechanic.getId() : null)
                .mechanicName(mechanic != null ? mechanic.getFirstName() + " " + mechanic.getLastName() : null)
                .createdAt(entity.getCreatedAt())
                .build();
    }
}