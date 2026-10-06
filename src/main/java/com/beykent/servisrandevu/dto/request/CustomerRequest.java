package com.beykent.servisrandevu.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Musteri olusturma/guncelleme istek modeli (yonetici).
 * Tum dogrulamalar Bean Validation ile alan bazinda yapilir.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CustomerRequest {

    @NotBlank(message = "Ad boş olamaz")
    @Size(max = 50, message = "Ad en fazla 50 karakter olabilir")
    private String firstName;

    @NotBlank(message = "Soyad boş olamaz")
    @Size(max = 50, message = "Soyad en fazla 50 karakter olabilir")
    private String lastName;

    @NotBlank(message = "Telefon boş olamaz")
    @Pattern(regexp = "^[0-9]{10,15}$", message = "Telefon 10-15 haneli rakam olmalıdır")
    private String phone;

    @Email(message = "Geçerli bir e-posta giriniz")
    @Size(max = 100, message = "E-posta en fazla 100 karakter olabilir")
    private String email;

    @Size(max = 255, message = "Adres en fazla 255 karakter olabilir")
    private String address;
}