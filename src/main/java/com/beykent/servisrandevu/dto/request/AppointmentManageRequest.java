package com.beykent.servisrandevu.dto.request;

import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Yonetici alanlari (PATCH .../manage): usta atama, ucret ve musteriye gorunen not.
 *
 * <p>Uc alan da <b>tam degerle</b> yazilir (kismi guncelleme degil): {@code mechanicId = null}
 * atamayi kaldirir. Yalnizca sonuclanmamis (BEKLEMEDE/ONAYLANDI/DEVAM_EDIYOR) randevuda gecerlidir.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppointmentManageRequest {

    private Long mechanicId;

    @PositiveOrZero(message = "Ücret negatif olamaz")
    private BigDecimal estimatedCost;

    @Size(max = 500, message = "Not en fazla 500 karakter olabilir")
    private String adminNote;
}