package com.beykent.servisrandevu.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/**
 * Arac olusturma/guncelleme istek modeli.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VehicleRequest {

    @NotBlank(message = "Plaka boş olamaz")
    @Size(max = 20, message = "Plaka en fazla 20 karakter olabilir")
    private String plate;

    @NotBlank(message = "Marka boş olamaz")
    @Size(max = 50, message = "Marka en fazla 50 karakter olabilir")
    private String brand;

    @NotBlank(message = "Model boş olamaz")
    @Size(max = 50, message = "Model en fazla 50 karakter olabilir")
    private String model;

    @NotNull(message = "Model yılı boş olamaz")
    @Min(value = 1900, message = "Model yılı 1900'den küçük olamaz")
    @Max(value = 2100, message = "Model yılı 2100'den büyük olamaz")
    private Integer modelYear;

    @NotNull(message = "Kilometre boş olamaz")
    @PositiveOrZero(message = "Kilometre negatif olamaz")
    private Integer mileage;

    /**
     * Araç sahibi. Yönetici için zorunludur; müşteri hesabında yok sayılır
     * (araç her zaman oturum açan müşteriye kaydedilir).
     */
    private Long customerId;

    /**
     * Arac gorsel adresi (opsiyonel). Yalnizca sunucunun kendi yollarina ({@code /uploads/...}, {@code /img/...}) izin verilir;
     * dis adres, {@code javascript:} veya kesme isareti iceren degerler reddedilir (CSS/HTML enjeksiyonunu onler).
     */
    @Size(max = 500, message = "Görsel adresi en fazla 500 karakter olabilir")
    @Pattern(regexp = "^$|^/(uploads|img)/[A-Za-z0-9_./-]+$", message = "Görsel adresi geçersiz. Lütfen yükleme özelliğini kullanın.")
    private String imageUrl;

    /** Sonraki muayene tarihi (opsiyonel; gecikmis muayene de kaydedilebilir). */
    private LocalDate inspectionDate;

    /** Sonraki bakim tarihi (opsiyonel). */
    private LocalDate nextServiceDate;

    /** Sonraki bakim kilometresi (opsiyonel; asagidaki kural negatif degeri de reddeder). */
    private Integer nextServiceMileage;

    /** Bakim km'si verildiyse mevcut km'den buyuk olmali (gecmis km'ye hatirlatma anlamsiz). Hata alani: nextServiceMileageAboveCurrent. */
    @JsonIgnore
    @AssertTrue(message = "Sonraki bakım kilometresi mevcut kilometreden büyük olmalı")
    public boolean isNextServiceMileageAboveCurrent() {
        return nextServiceMileage == null || mileage == null || nextServiceMileage > mileage;
    }
}