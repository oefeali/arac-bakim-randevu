package com.beykent.servisrandevu.enums;

/**
 * Sistem rolleri.
 *
 * <ul>
 *     <li>{@link #ADMIN} - servis yoneticisi: tum kayitlari yonetir, randevulari onaylar, usta atar.</li>
 *     <li>{@link #CUSTOMER} - kayitli musteri: yalnizca kendi arac ve randevularini gorur/yonetir.</li>
 * </ul>
 * Spring Security'de yetki adi {@code ROLE_ADMIN} / {@code ROLE_CUSTOMER} olarak kullanilir.
 */
public enum Role {
    ADMIN,
    CUSTOMER
}
