package com.beykent.servisrandevu.config;

import com.beykent.servisrandevu.security.JwtAuthConverter;
import com.beykent.servisrandevu.security.RestAuthHandlers;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.AnyRequestMatcher;
import org.springframework.security.web.header.writers.CrossOriginOpenerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.CrossOriginResourcePolicyHeaderWriter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

/**
 * Guvenlik yapilandirmasi: durumsuz (stateless) JWT + rol bazli erisim.
 *
 * <p>Iki katmanli yetkilendirme:
 * <ol>
 *     <li><b>Bu sinif</b> - URL bazli kaba kurallar (kim hangi uc noktaya girebilir).</li>
 *     <li><b>Servis katmani</b> - kayit bazli sahiplik (musteri yalnizca kendi kaydina erisir).</li>
 * </ol>
 * CSRF kapali: kimlik dogrulama cerezle degil {@code Authorization: Bearer} basligiyla yapilir,
 * dolayisiyla tarayici tarafindan otomatik gonderilen bir kimlik bilgisi yoktur.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    /** Sik CSP: yalnizca ayni kaynaktan script; satir ici stil (arayuz style ozelligi kullanir) izinli. */
    private static final String CSP = "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; "
            + "img-src 'self' data:; font-src 'self' data:; connect-src 'self'; object-src 'none'; "
            + "base-uri 'self'; frame-ancestors 'none'; form-action 'self'";

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http,
                                           JwtAuthConverter jwtAuthConverter,
                                           RestAuthHandlers authHandlers) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // arayuz (statik dosyalar) ve yuklenen arac gorselleri
                        .requestMatchers(HttpMethod.GET, "/", "/index.html", "/favicon.ico",
                                "/css/**", "/js/**", "/img/**", "/fonts/**", "/uploads/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        // saglik kontrolu ve API dokumantasyonu
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        // gizlilik sayfasi icin isletme bilgisi
                        .requestMatchers(HttpMethod.GET, "/api/v1/public/**").permitAll()
                        // kayit ve giris herkese acik
                        // (misafir girisi: kapaliysa uc nokta 404 doner; aciksa yalnizca MUSTERI hesabi uretir)
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/login", "/api/v1/auth/register",
                                "/api/v1/auth/guest", "/api/v1/auth/password/forgot", "/api/v1/auth/password/reset").permitAll()
                        // yonetici alanlari
                        .requestMatchers("/api/v1/admin/**", "/api/v1/customers/**", "/api/v1/mechanics/**")
                        .hasRole("ADMIN")
                        // geri kalan tum API: giris yapmis olmak (sahiplik servis katmaninda denetlenir)
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthConverter))
                        .authenticationEntryPoint(authHandlers)
                        .accessDeniedHandler(authHandlers))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(authHandlers)
                        .accessDeniedHandler(authHandlers))
                .headers(h -> h
                        // HSTS: TLS'i ters vekil (Render, nginx...) sonlandirdiginda istek sunucuya HTTP gorunur ve varsayilan
                        // davranis basligi hic gondermez. Basligi HER yanitta gonderiyoruz; tarayicilar HTTP uzerinden gelen
                        // HSTS'i zaten yok sayar (yerel gelistirmeyi etkilemez).
                        .httpStrictTransportSecurity(hsts -> hsts
                                .requestMatcher(AnyRequestMatcher.INSTANCE)
                                .maxAgeInSeconds(31_536_000)
                                .includeSubDomains(true))
                        .contentSecurityPolicy(csp -> csp.policyDirectives(CSP))
                        .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.SAME_ORIGIN))
                        .frameOptions(f -> f.deny())
                        .permissionsPolicyHeader(p -> p.policy("camera=(), microphone=(), geolocation=(), payment=(), usb=()"))
                        .crossOriginResourcePolicy(c -> c.policy(CrossOriginResourcePolicyHeaderWriter.CrossOriginResourcePolicy.SAME_ORIGIN))
                        .crossOriginOpenerPolicy(c -> c.policy(CrossOriginOpenerPolicyHeaderWriter.CrossOriginOpenerPolicy.SAME_ORIGIN)));
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecretKey jwtSecretKey(JwtProperties props) {
        return new SecretKeySpec(props.secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSecretKey));
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey jwtSecretKey, JwtProperties props) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        // imza + sure + yayinlayan (issuer) dogrulamasi
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(props.issuer()));
        return decoder;
    }
}
