package com.beykent.servisrandevu.security;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Gecerli istegi yapan kullaniciya servis katmanindan erisim noktasi.
 *
 * <p>Servisler {@code SecurityContextHolder}'a dogrudan baglanmaz; bu sinif mock'lanarak
 * yetki kurallari birim testlerinde kolayca denenir.
 */
@Component
public class CurrentUser {

    /** Oturumdaki kullanici; oturum yoksa {@link AuthenticationCredentialsNotFoundException} (401). */
    public AuthUser require() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthUser user) {
            return user;
        }
        throw new AuthenticationCredentialsNotFoundException("Oturum bulunamadi. Lutfen giris yapin.");
    }

    public boolean isAdmin() {
        return require().isAdmin();
    }

    /** Herkese acik demodaki gecici misafir hesabi mi? (bazi islemler misafire kapalidir) */
    public boolean isGuest() {
        return require().guest();
    }

    /**
     * Musteri rolundeki kullanicinin musteri profili id'si.
     * Musteri profili olmayan hesap (yonetici) icin cagrilmamalidir.
     */
    public Long customerId() {
        Long id = require().customerId();
        if (id == null) {
            throw new IllegalStateException("Bu hesabin musteri profili yok.");
        }
        return id;
    }
}
