package com.beykent.servisrandevu.security;

import com.beykent.servisrandevu.dto.response.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.availability.ApplicationAvailability;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.LocalDateTime;

/**
 * Acilis bitene kadar API isteklerini 503 + Retry-After ile geri cevirir.
 *
 * <p>Neden: Spring Boot Tomcat'i ApplicationRunner'lardan ONCE acar. Demo profilinde (bellek ici H2) ornek veri
 * {@code DemoDataSeeder} ile runner icinde yuklenir; bu arada gelen bir misafir girisi musteri satirini once alip
 * {@code seed.sql}'in sabit id'li INSERT'iyle cakisiyor, runner hatasi uygulamayi durduruyordu (Render soguk baslangici).
 * Hazirlik durumu ({@link ReadinessState#ACCEPTING_TRAFFIC}) yalnizca TUM runner'lar bittikten sonra yayinlanir.
 * Statik dosyalar ve saglik ucu etkilenmez.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class StartupGateFilter extends OncePerRequestFilter {

    private static final String RETRY_AFTER_SECONDS = "5";

    private final ApplicationAvailability availability;
    private final ObjectMapper objectMapper;

    public StartupGateFilter(ApplicationAvailability availability, ObjectMapper objectMapper) {
        this.availability = availability;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/")
                || availability.getReadinessState() == ReadinessState.ACCEPTING_TRAFFIC;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        HttpStatus status = HttpStatus.SERVICE_UNAVAILABLE;
        response.setStatus(status.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, RETRY_AFTER_SECONDS);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), ErrorResponse.builder()
                .timestamp(LocalDateTime.now())
                .status(status.value())
                .error(status.getReasonPhrase())
                .message("Uygulama açılıyor, lütfen birkaç saniye sonra tekrar deneyin.")
                .path(request.getRequestURI())
                .build());
    }
}
