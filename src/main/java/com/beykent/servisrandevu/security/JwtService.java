package com.beykent.servisrandevu.security;

import com.beykent.servisrandevu.config.JwtProperties;
import com.beykent.servisrandevu.entity.AppUser;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Kullanici icin imzali (HS256) erisim jetonu uretir.
 *
 * <p>Jetonda yalnizca kimlik ozeti tasinir ({@code sub}=kullanici id). Rol ve hesap durumu her
 * istekte veritabanindan okunur ({@link JwtAuthConverter}); boylece hesap devre disi
 * birakildiginda veya rolu degistiginde mevcut jeton hemen etkisini yitirir.
 */
@Service
public class JwtService {

    private final JwtEncoder encoder;
    private final JwtProperties props;
    private final Clock clock;

    public JwtService(JwtEncoder encoder, JwtProperties props, Clock clock) {
        this.encoder = encoder;
        this.props = props;
        this.clock = clock;
    }

    /** Jetonun gecerlilik suresi. */
    public Duration lifetime() {
        return Duration.ofMinutes(props.expirationMinutes());
    }

    public IssuedToken issue(AppUser user) {
        return issue(user, lifetime());
    }

    /** Ozel omurlu jeton (misafir oturumlari normalden kisadir). */
    public IssuedToken issue(AppUser user, Duration lifetime) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(lifetime);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(props.issuer())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .subject(String.valueOf(user.getId()))
                .claim("role", user.getRole().name())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new IssuedToken(token, expiresAt);
    }

    /** Uretilen jeton ve bitis zamani. */
    public record IssuedToken(String value, Instant expiresAt) {
    }
}
