package com.beykent.servisrandevu.dto.request;

import com.beykent.servisrandevu.enums.ItemKind;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** [Yonetici] Randevuya is kalemi ekleme. {@code requiresApproval}: ek is, musteri onayi gerekir. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppointmentItemRequest {

    @NotNull(message = "Kalem türü zorunludur")
    private ItemKind kind;

    @NotBlank(message = "Açıklama zorunludur")
    @Size(min = 2, max = 200, message = "Açıklama 2-200 karakter olmalıdır")
    private String description;

    @NotNull(message = "Tutar zorunludur")
    @DecimalMin(value = "0.01", message = "Tutar sıfırdan büyük olmalıdır")
    @Digits(integer = 8, fraction = 2, message = "Tutar en fazla 8 basamak ve 2 ondalık olabilir")
    private BigDecimal amount;

    private boolean requiresApproval;
}
