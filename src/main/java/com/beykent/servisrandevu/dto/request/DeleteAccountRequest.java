package com.beykent.servisrandevu.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Hesap silme istegi: kalici ve geri alinamaz oldugu icin parola yeniden dogrulanir.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class DeleteAccountRequest {

    @NotBlank(message = "Parola boş olamaz")
    @Size(max = 72, message = "Parola en fazla 72 karakter olabilir")
    private String password;
}