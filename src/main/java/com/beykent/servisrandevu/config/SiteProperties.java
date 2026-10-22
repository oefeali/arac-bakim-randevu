package com.beykent.servisrandevu.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Isletme (veri sorumlusu) bilgileri ({@code app.site.*}) - gizlilik/KVKK sayfasinda ve tanitim sayfasinda gosterilir.
 * Yayina alirken kendi servisinizin bilgileriyle doldurun (ortam degiskenleri: {@code SITE_NAME}, {@code SITE_CONTACT_EMAIL},
 * {@code SITE_ADDRESS}, {@code SITE_PHONE}); bos birakilan satir arayuzde gosterilmez (uydurma adres/telefon yok).
 */
@ConfigurationProperties(prefix = "app.site")
public record SiteProperties(
        @DefaultValue("AutoServis") String name,
        @DefaultValue("") String contactEmail,
        @DefaultValue("") String address,
        @DefaultValue("") String phone) {
}