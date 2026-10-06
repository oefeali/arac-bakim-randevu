package com.beykent.servisrandevu.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Usta olusturma/guncelleme istek modeli.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MechanicRequest {

    @NotBlank(message = "Ad boş olamaz")
    @Size(max = 50, message = "Ad en fazla 50 karakter olabilir")
    private String firstName;

    @NotBlank(message = "Soyad boş olamaz")
    @Size(max = 50, message = "Soyad en fazla 50 karakter olabilir")
    private String lastName;

    @Size(max = 100, message = "Uzmanlık alanı en fazla 100 karakter olabilir")
    private String specialization;

    /** Musait mi? Belirtilmezse varsayilan true kabul edilir (mapper'da). */
    private Boolean available;
}