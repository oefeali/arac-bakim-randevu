package com.beykent.servisrandevu.dto.request;

import com.beykent.servisrandevu.enums.ServiceType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Servis randevusu olusturma/guncelleme istek modeli.
 *
 * <p>Notlar:
 * <ul>
 *     <li>Durum (status) bu istekte yer almaz; yeni randevu daima BEKLEMEDE baslar ve durum
 *         yalnizca PATCH .../status ile degisir.</li>
 *     <li>Tarihin gelecekte / calisma saatinde olmasi {@code BookingPolicy} tarafindan denetlenir
 *         (zaman kaynagi enjekte edildiginden test edilebilir).</li>
 *     <li>{@code mechanicId} ve {@code estimatedCost} yalnizca yonetici icin gecerlidir;
 *         musteri hesabinda yok sayilir.</li>
 * </ul>
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ServiceAppointmentRequest {

    @NotNull(message = "Randevu tarihi boş olamaz")
    private LocalDateTime appointmentDate;

    @NotNull(message = "Servis türü boş olamaz")
    private ServiceType serviceType;

    @Size(max = 500, message = "Açıklama en fazla 500 karakter olabilir")
    private String description;

    @PositiveOrZero(message = "Tahmini ücret negatif olamaz")
    private BigDecimal estimatedCost;

    @NotNull(message = "Araç seçilmelidir")
    private Long vehicleId;

    /** Atanan usta opsiyoneldir (yalnizca yonetici). */
    private Long mechanicId;
}