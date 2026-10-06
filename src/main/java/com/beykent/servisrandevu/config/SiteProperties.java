package com.beykent.servisrandevu.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Isletme (veri sorumlusu) bilgileri ({@code app.site.*}) - gizlilik/KVKK sayfasinda gosterilir.
 * Yayina alirken kendi servisinizin adi ve iletisim e-postasiyla doldurun
 * (ortam degiskenleri: {@code SITE_NAME}, {@code SITE_CONTACT_EMAIL}).
 */
@ConfigurationProperties(prefix = "app.site")
public record SiteProperties(
        @DefaultValue("AutoServis") String name,
        @DefaultValue("") String contactEmail) {
}