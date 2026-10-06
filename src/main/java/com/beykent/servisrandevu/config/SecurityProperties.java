package com.beykent.servisrandevu.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Guvenlik sinirlari ({@code app.security.*}).
 *
 * @param loginMaxPerIp       ayni hesap + ayni IP icin kilitlenmeden once izin verilen hatali giris
 * @param loginMaxPerAccount  bir hesap icin IP'den BAGIMSIZ toplam hatali giris (IP degistirerek kilidi asmayi onler)
 * @param lockMinutes         kilit suresi (dakika)
 * @param signupMaxPerHour    ayni IP'den saatte acilabilecek hesap sayisi (spam hesap)
 * @param uploadMaxPerHour    bir kullanicinin saatte yukleyebilecegi dosya sayisi (disk tuketimi)
 * @param trustedProxies      onunde kac ters vekil (proxy) var; 0 = X-Forwarded-For ASLA okunmaz
 * @param maxJsonBodyBytes    JSON istek govdesi ust siniri (bayt)
 * @param loginMaxPerIpPerMinute  bir IP'den dakikada yapilabilecek giris denemesi SAYISI (basarili/basarisiz fark etmez);
 *                        her deneme BCrypt hesabi (CPU) tuketir: farkli e-postalarla yapilan tarama/CPU doldurma saldirisini keser
 */
@ConfigurationProperties(prefix = "app.security")
public record SecurityProperties(
        @DefaultValue("5") int loginMaxPerIp,
        @DefaultValue("20") int loginMaxPerAccount,
        @DefaultValue("15") int lockMinutes,
        @DefaultValue("20") int signupMaxPerHour,
        @DefaultValue("60") int uploadMaxPerHour,
        @DefaultValue("0") int trustedProxies,
        @DefaultValue("65536") int maxJsonBodyBytes,
        @DefaultValue("30") int loginMaxPerIpPerMinute) {
}