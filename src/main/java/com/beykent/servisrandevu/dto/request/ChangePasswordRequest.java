package com.beykent.servisrandevu.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Parola degistirme istegi (mevcut parola dogrulanir).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ChangePasswordRequest {

    @NotBlank(message = "Mevcut parola boş olamaz")
    @Size(max = 72, message = "Parola en fazla 72 karakter olabilir")
    private String currentPassword;

    @NotBlank(message = "Yeni parola boş olamaz")
    @Size(min = 8, max = 72, message = "Yeni parola 8-72 karakter olmalıdır")
    @Pattern(regexp = "^(?=.*[A-Za-zÇĞİÖŞÜçğıöşü])(?=.*\\d).+$",
            message = "Yeni parola en az bir harf ve bir rakam içermelidir")
    private String newPassword;
}