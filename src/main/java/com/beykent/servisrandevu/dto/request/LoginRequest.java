package com.beykent.servisrandevu.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Giris istegi.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LoginRequest {

    @NotBlank(message = "E-posta boş olamaz")
    @Size(max = 100, message = "E-posta en fazla 100 karakter olabilir")
    private String email;

    @NotBlank(message = "Parola boş olamaz")
    @Size(max = 72, message = "Parola en fazla 72 karakter olabilir")
    private String password;
}