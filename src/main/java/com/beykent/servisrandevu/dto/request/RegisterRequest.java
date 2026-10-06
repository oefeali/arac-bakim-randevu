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
 * Musteri kaydi (hesap + musteri profili birlikte olusturulur).
 *
 * <p>Parola en az 8 karakter olmali ve hem harf hem rakam icermelidir.
 * BCrypt 72 bayttan uzun girdiyi kirptigindan ust sinir 72'dir.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RegisterRequest {

    @NotBlank(message = "Ad boş olamaz")
    @Size(max = 50, message = "Ad en fazla 50 karakter olabilir")
    private String firstName;

    @NotBlank(message = "Soyad boş olamaz")
    @Size(max = 50, message = "Soyad en fazla 50 karakter olabilir")
    private String lastName;

    @NotBlank(message = "Telefon boş olamaz")
    @Pattern(regexp = "^[0-9]{10,15}$", message = "Telefon 10-15 haneli rakam olmalıdır")
    private String phone;

    @NotBlank(message = "E-posta boş olamaz")
    @Email(message = "Geçerli bir e-posta giriniz")
    @Size(max = 100, message = "E-posta en fazla 100 karakter olabilir")
    private String email;

    @NotBlank(message = "Parola boş olamaz")
    @Size(min = 8, max = 72, message = "Parola 8-72 karakter olmalıdır")
    @Pattern(regexp = "^(?=.*[A-Za-zÇĞİÖŞÜçğıöşü])(?=.*\\d).+$",
            message = "Parola en az bir harf ve bir rakam içermelidir")
    private String password;

    @Size(max = 255, message = "Adres en fazla 255 karakter olabilir")
    private String address;
}