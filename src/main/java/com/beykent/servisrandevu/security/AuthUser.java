package com.beykent.servisrandevu.security;

import com.beykent.servisrandevu.enums.Role;

/**
 * Kimligi dogrulanmis kullanicinin istek boyunca tasinan ozeti (Authentication principal'i).
 *
 * @param id         kullanici hesabi id'si
 * @param email      giris e-postasi
 * @param role       rol
 * @param customerId bagli musteri profili (yalnizca CUSTOMER rolunde dolu)
 * @param guest      herkese acik demodaki gecici misafir hesabi mi (yalnizca MUSTERI yetkisi, sinirli islemler)
 */
public record AuthUser(Long id, String email, Role role, Long customerId, boolean guest) {

    public AuthUser(Long id, String email, Role role, Long customerId) {
        this(id, email, role, customerId, false);
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
