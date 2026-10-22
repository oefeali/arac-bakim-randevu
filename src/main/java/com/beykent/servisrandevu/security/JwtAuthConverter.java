package com.beykent.servisrandevu.security;

import com.beykent.servisrandevu.entity.AppUser;
import com.beykent.servisrandevu.repository.AppUserRepository;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Dogrulanmis JWT'yi uygulama kimligine ({@link AuthUser}) cevirir.
 *
 * <p>Kullanici her istekte veritabanindan okunur: silinmis veya devre disi hesaplar 401 alir,
 * rol degisiklikleri hemen yansir (jetondaki rol iddiasina guvenilmez).
 */
@Component
public class JwtAuthConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final AppUserRepository userRepository;

    public JwtAuthConverter(AppUserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Long userId;
        try {
            userId = Long.valueOf(jwt.getSubject());
        } catch (NumberFormatException e) {
            throw new BadCredentialsException("Gecersiz jeton.");
        }
        AppUser user = userRepository.findWithCustomerById(userId)
                .orElseThrow(() -> new BadCredentialsException("Hesap bulunamadi."));
        if (!user.isEnabled()) {
            throw new DisabledException("Hesap devre disi.");
        }
        Long customerId = user.getCustomer() != null ? user.getCustomer().getId() : null;
        AuthUser principal = new AuthUser(user.getId(), user.getEmail(), user.getRole(), customerId, user.isGuest(),
                user.isMustChangePassword());
        return new UsernamePasswordAuthenticationToken(
                principal, jwt, List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
    }
}
