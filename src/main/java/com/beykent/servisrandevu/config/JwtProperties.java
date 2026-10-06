package com.beykent.servisrandevu.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.nio.charset.StandardCharsets;

/**
 * JWT ayarlari ({@code app.jwt.*}).
 *
 * <p>Gizli anahtar HS256 icin en az 32 bayt olmalidir; kisa/bos anahtarla uygulama
 * <b>baslamaz</b> (fail-fast). Uretimde {@code JWT_SECRET} ortam degiskeniyle verilir.
 */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        String secret,
        @DefaultValue("480") long expirationMinutes,
        @DefaultValue("autoservis") String issuer) {

    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "app.jwt.secret en az 32 karakter olmali (ortam degiskeni: JWT_SECRET).");
        }
    }
}
