package com.beykent.servisrandevu.service;

import com.beykent.servisrandevu.dto.request.ChangePasswordRequest;
import com.beykent.servisrandevu.dto.request.DeleteAccountRequest;
import com.beykent.servisrandevu.dto.request.LoginRequest;
import com.beykent.servisrandevu.dto.request.ProfileUpdateRequest;
import com.beykent.servisrandevu.dto.request.RegisterRequest;
import com.beykent.servisrandevu.dto.response.AuthResponse;
import com.beykent.servisrandevu.dto.response.UserResponse;

/**
 * Kayit, giris, profil ve parola islemleri.
 */
public interface AuthService {

    /** Musteri hesabi + profili olusturur ve dogrudan oturum acar. */
    AuthResponse register(RegisterRequest request);

    /**
     * E-posta + parola ile giris. Hatali denemeler {@code clientKey} (ip) bazinda sinirlanir.
     *
     * @param clientKey istemciyi ayirt eden anahtar (genelde IP)
     */
    AuthResponse login(LoginRequest request, String clientKey);

    /** Oturumdaki kullanicinin profili. */
    UserResponse me();

    /** Musteri kendi profilini (ad, telefon, adres) gunceller. */
    UserResponse updateProfile(ProfileUpdateRequest request);

    /** Mevcut parolayi dogrulayarak parolayi degistirir. */
    void changePassword(ChangePasswordRequest request);

    /**
     * Musteri kendi hesabini ve TUM verisini (profil, araclar, servis gecmisi, yuklenen fotograflar) kalici siler (KVKK).
     * Parola yeniden dogrulanir; aktif randevusu varsa silinemez; yonetici hesabi bu yolla silinemez.
     */
    void deleteAccount(DeleteAccountRequest request);
}