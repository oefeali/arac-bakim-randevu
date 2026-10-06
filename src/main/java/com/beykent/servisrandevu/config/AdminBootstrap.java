package com.beykent.servisrandevu.config;

import com.beykent.servisrandevu.entity.AppUser;
import com.beykent.servisrandevu.enums.Role;
import com.beykent.servisrandevu.repository.AppUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Ilk yonetici hesabini olusturur (tum profillerde).
 *
 * <p>Bilgiler yapilandirmadan gelir: {@code app.admin.email} / {@code app.admin.password}
 * (ortam degiskenleri: {@code APP_ADMIN_EMAIL}, {@code APP_ADMIN_PASSWORD}). Tanimli degilse ve sistemde
 * hic yonetici yoksa uyari loglanir; <b>koda gomulu varsayilan yonetici parolasi yoktur</b>
 * (yalnizca yerel gelistirme icin {@code application-h2.properties} icinde belgelenmis demo degerleri vardir).
 * Hesap zaten varsa dokunulmaz; parola her acilista ezilmez.
 */
@Component
@Order(1)
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public AdminBootstrap(AppUserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          @Value("${app.admin.email:}") String email,
                          @Value("${app.admin.password:}") String password) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.email = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        this.password = password == null ? "" : password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isEmpty() || password.isEmpty()) {
            if (!userRepository.existsByRole(Role.ADMIN)) {
                log.warn("Sistemde yönetici hesabı yok. APP_ADMIN_EMAIL ve APP_ADMIN_PASSWORD ile tanımlayın.");
            }
            return;
        }
        if (userRepository.existsByEmail(email)) {
            return;
        }
        userRepository.save(AppUser.builder()
                .email(email)
                .passwordHash(passwordEncoder.encode(password))
                .role(Role.ADMIN)
                .enabled(true)
                .build());
        log.info("Yönetici hesabı oluşturuldu: {}", email);
    }
}
