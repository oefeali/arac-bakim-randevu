package com.beykent.servisrandevu.dto.request;

import com.beykent.servisrandevu.enums.AppointmentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Randevu durum guncelleme istek modeli (PATCH .../status).
 * Gecis gecerliligi servis katmaninda {@code AppointmentStatus.canTransitionTo} ile denetlenir.
 *
 * <p>Yonetici, durumla birlikte usta/ucret/not da gonderebilir (or. "onayla + usta ata" tek adimda);
 * bos birakilan alanlar mevcut degeri korur. Musteri bu alanlari gonderemez ve yalnizca IPTAL'e gecebilir.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppointmentStatusUpdateRequest {

    @NotNull(message = "Yeni durum boş olamaz")
    private AppointmentStatus status;

    /** Opsiyonel: bu adimda atanacak usta (yonetici). */
    private Long mechanicId;

    /** Opsiyonel: guncel ucret (yonetici), ornegin tamamlarken nihai tutar. */
    @PositiveOrZero(message = "Ücret negatif olamaz")
    private BigDecimal estimatedCost;

    /** Opsiyonel: musteriye gorunen not (yonetici). */
    @Size(max = 500, message = "Not en fazla 500 karakter olabilir")
    private String adminNote;

    public AppointmentStatusUpdateRequest(AppointmentStatus status) {
        this.status = status;
    }
}