package com.beykent.servisrandevu.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** E-postadaki tek kullanimlik jetonla yeni parola belirleme. Parola kurallari {@link ChangePasswordRequest} ile aynidir. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ResetPasswordRequest {

    @NotBlank(message = "Bağlantı geçersiz")
    @Size(max = 100, message = "Bağlantı geçersiz")
    private String token;

    @NotBlank(message = "Yeni parola boş olamaz")
    @Size(min = 8, max = 72, message = "Yeni parola 8-72 karakter olmalıdır")
    @Pattern(regexp = "^(?=.*[A-Za-zÇĞİÖŞÜçğıöşü])(?=.*\\d).+$",
            message = "Yeni parola en az bir harf ve bir rakam içermelidir")
    private String newPassword;
}
