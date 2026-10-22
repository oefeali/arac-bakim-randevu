package com.beykent.servisrandevu.controller;

import com.beykent.servisrandevu.dto.request.ChangePasswordRequest;
import com.beykent.servisrandevu.dto.request.DeleteAccountRequest;
import com.beykent.servisrandevu.dto.request.ForgotPasswordRequest;
import com.beykent.servisrandevu.dto.request.ResetPasswordRequest;
import com.beykent.servisrandevu.service.PasswordRecoveryService;
import com.beykent.servisrandevu.dto.request.LoginRequest;
import com.beykent.servisrandevu.dto.request.ProfileUpdateRequest;
import com.beykent.servisrandevu.dto.request.RegisterRequest;
import com.beykent.servisrandevu.dto.response.AuthResponse;
import com.beykent.servisrandevu.dto.response.UserResponse;
import com.beykent.servisrandevu.config.SecurityProperties;
import com.beykent.servisrandevu.security.ClientIpResolver;
import com.beykent.servisrandevu.security.RateLimiter;
import com.beykent.servisrandevu.service.AuthService;
import com.beykent.servisrandevu.service.GuestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Map;

/**
 * Kayit, giris ve profil uc noktalari.
 * {@code register} ve {@code login} herkese aciktir; digerleri gecerli jeton ister.
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Auth", description = "Kayit, giris ve profil")
public class AuthController {

    private final AuthService authService;
    private final ClientIpResolver clientIp;
    private final RateLimiter rateLimiter;
    private final SecurityProperties security;
    private final GuestService guestService;
    private final PasswordRecoveryService passwordRecovery;

    public AuthController(AuthService authService, ClientIpResolver clientIp,
                          RateLimiter rateLimiter, SecurityProperties security, GuestService guestService,
                          PasswordRecoveryService passwordRecovery) {
        this.passwordRecovery = passwordRecovery;
        this.guestService = guestService;
        this.authService = authService;
        this.clientIp = clientIp;
        this.rateLimiter = rateLimiter;
        this.security = security;
    }

    @PostMapping("/register")
    @SecurityRequirements // herkese acik: Swagger'da kilit gosterme
    @Operation(summary = "Musteri hesabi olustur (kayit) ve oturum ac")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request,
                                                 HttpServletRequest http) {
        // spam hesap acmayi sinirla (IP basina saatlik)
        rateLimiter.hit("signup", clientIp.resolve(http), security.signupMaxPerHour(), Duration.ofHours(1));
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    @SecurityRequirements
    @Operation(summary = "E-posta + parola ile giris; JWT dondurur")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request,
                                              HttpServletRequest http) {
        String ip = clientIp.resolve(http);
        // Her deneme BCrypt (CPU) tuketir: farkli e-postalarla tarama yaparak sunucuyu doldurmayi kes (IP basina dakikalik)
        rateLimiter.hit("login", ip, security.loginMaxPerIpPerMinute(), Duration.ofMinutes(1));
        return ResponseEntity.ok(authService.login(request, ip));
    }

    @PostMapping("/guest")
    @SecurityRequirements
    @Operation(summary = "Misafir olarak dene (yalnizca demo): gecici MUSTERI hesabi + ornek veri; yonetici yetkisi VERMEZ. "
            + "Kapaliyken 404.")
    public ResponseEntity<AuthResponse> guest(HttpServletRequest http) {
        return ResponseEntity.status(HttpStatus.CREATED).body(guestService.startSession(clientIp.resolve(http)));
    }

    @GetMapping("/me")
    @Operation(summary = "Oturumdaki kullanicinin profili")
    public ResponseEntity<UserResponse> me() {
        return ResponseEntity.ok(authService.me());
    }

    @PutMapping("/me")
    @Operation(summary = "Musteri profilini guncelle (ad, telefon, adres)")
    public ResponseEntity<UserResponse> updateProfile(@Valid @RequestBody ProfileUpdateRequest request) {
        return ResponseEntity.ok(authService.updateProfile(request));
    }

    @DeleteMapping("/me")
    @Operation(summary = "Hesabimi ve tum verilerimi kalici sil (KVKK). Parola gerekir; aktif randevu varsa silinemez.")
    public ResponseEntity<Void> deleteAccount(@Valid @RequestBody DeleteAccountRequest request) {
        authService.deleteAccount(request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/password/forgot")
    @SecurityRequirements
    @Operation(summary = "Parolami unuttum: hesap varsa e-postaya tek kullanimlik baglanti gonderilir. Yanit her durumda aynidir (202).")
    public ResponseEntity<Map<String, String>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request,
                                                              HttpServletRequest http) {
        passwordRecovery.requestReset(request.getEmail(), clientIp.resolve(http));
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of("message",
                "Bu e-posta adresiyle kayıtlı bir hesap varsa parola sıfırlama bağlantısı gönderildi. Gelen kutunuzu kontrol edin."));
    }

    @PostMapping("/password/reset")
    @SecurityRequirements
    @Operation(summary = "E-postadaki jetonla yeni parola belirle (jeton 30 dk gecerli, tek kullanimlik)")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request, HttpServletRequest http) {
        passwordRecovery.reset(request.getToken(), request.getNewPassword(), clientIp.resolve(http));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/password")
    @Operation(summary = "Parola degistir (mevcut parola gerekir)")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(request);
        return ResponseEntity.noContent().build();
    }
}