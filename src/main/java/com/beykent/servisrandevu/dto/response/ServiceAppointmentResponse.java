package com.beykent.servisrandevu.dto.response;

import com.beykent.servisrandevu.enums.AppointmentStatus;
import com.beykent.servisrandevu.enums.ServiceType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Servis randevusu yanit modeli.
 * Iliskili arac, sahibi ve usta, entity yerine id + okunabilir etiketlerle doner.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ServiceAppointmentResponse {

    private Long id;
    private LocalDateTime appointmentDate;
    /** Hesaplanan bitis: son kaplanan dilimin sonu (hizmet suresine gore). */
    private LocalDateTime endDate;
    private ServiceType serviceType;
    private AppointmentStatus status;
    private String description;
    private BigDecimal estimatedCost;

    /** Nihai ucret: onayli is kalemlerinin toplami; kalem yoksa null. */
    private BigDecimal finalCost;

    /** Musteri onayi bekleyen ek is kalemi sayisi. */
    private int pendingItemCount;

    /** Yoneticinin musteriye gorunen notu. */
    private String adminNote;

    private Long vehicleId;
    private String vehiclePlate;
    /** "Marka Model" */
    private String vehicleLabel;

    private Long customerId;
    private String customerName;
    private String customerPhone;

    /** Atanmamissa null. */
    private Long mechanicId;
    /** Atanmamissa null. */
    private String mechanicName;

    private LocalDateTime createdAt;
}