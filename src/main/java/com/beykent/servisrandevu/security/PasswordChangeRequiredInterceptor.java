package com.beykent.servisrandevu.security;

import com.beykent.servisrandevu.exception.PasswordChangeRequiredException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Yoneticiden gecici parola alan hesap ({@code mustChangePassword}) yalnizca profilini okuyabilir ve parolasini
 * degistirebilir; diger tum API istekleri 403 alir. Kural sunucudadir; arayuz yalnizca parola penceresini acar.
 */
@Component
public class PasswordChangeRequiredInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthUser user && user.mustChangePassword() && !allowed(request)) {
            throw new PasswordChangeRequiredException();
        }
        return true;
    }

    private static boolean allowed(HttpServletRequest r) {
        String uri = r.getRequestURI();
        return ("GET".equals(r.getMethod()) && "/api/v1/auth/me".equals(uri))
                || ("POST".equals(r.getMethod()) && "/api/v1/auth/password".equals(uri));
    }
}
