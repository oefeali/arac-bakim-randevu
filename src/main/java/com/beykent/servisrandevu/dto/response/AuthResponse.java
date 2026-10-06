package com.beykent.servisrandevu.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Basarili giris/kayit yaniti: erisim jetonu + kullanici ozeti.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuthResponse {

    private String token;

    @Builder.Default
    private String tokenType = "Bearer";

    /** Jetonun gecerlilik bitisi (UTC). */
    private Instant expiresAt;

    private UserResponse user;
}