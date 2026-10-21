package com.beykent.servisrandevu.dto.response;

import com.beykent.servisrandevu.enums.Role;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Oturum acmis kullanicinin ozeti (GET /auth/me). Parola ozeti asla dondurulmez.
 * Musteri alanlari yonetici hesabinda null'dir.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserResponse {

    private Long id;
    private String email;
    private Role role;

    private Long customerId;
    private String firstName;
    private String lastName;
    private String phone;
    private String address;

    /** Herkese acik demodaki gecici misafir hesabi mi (arayuz bazi alanlari gizler; asil sinir sunucudadir). */
    private boolean guest;

    /** Yonetici gecici parola verdi: once parola degistirilmeli (diger API'ler 403). */
    private boolean mustChangePassword;
}