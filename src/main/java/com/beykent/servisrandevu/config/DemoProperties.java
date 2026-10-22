package com.beykent.servisrandevu.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Herkese acik demo ayarlari ({@code app.demo.*}): "Misafir olarak dene" girisi ve misafir sinirlari.
 *
 * <p>Misafir hesabi yalnizca <b>MUSTERI</b> yetkisindedir (yonetici degildir), parolasi yoktur ve
 * {@code guestTtlHours} sonra tum verisiyle silinir. Varsayilan olarak KAPALIDIR; yalnizca
 * {@code demo} profilinde (veya {@code GUEST_LOGIN_ENABLED=true} ile) acilir.
 *
 * @param guestEnabled                 misafir girisi acik mi
 * @param guestTtlHours                misafir hesabinin omru (saat); sonra otomatik silinir
 * @param guestSessionMinutes          misafir jetonunun gecerlilik suresi (dakika)
 * @param guestMaxActive               ayni anda var olabilecek en fazla misafir hesabi (veritabani sisirilmesin)
 * @param guestMaxPerHourPerIp         bir IP'den saatte acilabilecek misafir oturumu
 * @param guestMaxVehicles             bir misafirin en fazla arac sayisi (ornek araclar dahil)
 * @param guestMaxActiveAppointments   bir misafirin ayni anda tutabilecegi aktif randevu sayisi (kapasiteyi doldurmasin)
 * @param guestAutoApproveSeconds      demoda misafir talebi bu kadar saniye sonra sunucu tarafindan "servis gibi" onaylanir
 *                                     ({@code <0} kapali); misafirin kendi yetkisi degismez
 */
@ConfigurationProperties(prefix = "app.demo")
public record DemoProperties(
        @DefaultValue("false") boolean guestEnabled,
        @DefaultValue("6") int guestTtlHours,
        @DefaultValue("120") int guestSessionMinutes,
        @DefaultValue("150") int guestMaxActive,
        @DefaultValue("5") int guestMaxPerHourPerIp,
        @DefaultValue("4") int guestMaxVehicles,
        @DefaultValue("4") int guestMaxActiveAppointments,
        @DefaultValue("45") int guestAutoApproveSeconds) {
}
