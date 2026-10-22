package com.beykent.servisrandevu.service;

import com.beykent.servisrandevu.config.SiteProperties;
import com.beykent.servisrandevu.entity.AppUser;
import com.beykent.servisrandevu.exception.BusinessRuleException;
import com.beykent.servisrandevu.exception.InvalidRequestException;
import com.beykent.servisrandevu.exception.ResourceNotFoundException;
import com.beykent.servisrandevu.notification.MailEvent;
import com.beykent.servisrandevu.repository.AppUserRepository;
import com.beykent.servisrandevu.security.CurrentUser;
import com.beykent.servisrandevu.security.RateLimiter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Parola kurtarma (analiz K5). Iki yol:
 * <ol>
 *     <li><b>Yonetici gecici parolasi:</b> SMTP olmadan da calisir. 12 karakterlik rastgele parola yanitta bir kez
 *         doner, BCrypt ile saklanir ve hesap "once parolani degistir" durumuna gecer.</li>
 *     <li><b>E-posta ile sifirlama:</b> 32 baytlik {@link SecureRandom} jeton; veritabaninda yalnizca SHA-256 ozeti,
 *         30 dakika gecerli, tek kullanimlik. Istek yaniti hesap var/yok/misafir icin aynidir; IP ve e-posta basina
 *         hiz siniri vardir. Baglanti {@code app.mail.base-url}'den kurulur (Host basligindan degil).</li>
 * </ol>
 * Misafir (demo) hesaplarinin parolasi yoktur: iki yol da kapalidir.
 */
@Service
@Transactional
public class PasswordRecoveryService {

    static final Duration TOKEN_TTL = Duration.ofMinutes(30);
    private static final int FORGOT_PER_IP_PER_HOUR = 10;
    private static final int FORGOT_PER_EMAIL_PER_HOUR = 3;
    private static final int RESET_PER_IP_PER_HOUR = 20;
    /** Karistirilabilen karakterler (0/O, 1/l/I) yok: parola telefonda okunabilir. */
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789";
    private static final String INVALID_LINK = "Parola sıfırlama bağlantısı geçersiz veya süresi dolmuş. Lütfen yeniden isteyin.";

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final RateLimiter rateLimiter;
    private final ApplicationEventPublisher events;
    private final CurrentUser currentUser;
    private final SiteProperties site;
    private final Clock clock;
    private final String baseUrl;
    private final SecureRandom random = new SecureRandom();

    public PasswordRecoveryService(AppUserRepository users, PasswordEncoder passwordEncoder, RateLimiter rateLimiter,
                                   ApplicationEventPublisher events, CurrentUser currentUser, SiteProperties site, Clock clock,
                                   @Value("${app.mail.base-url:http://localhost:8080}") String baseUrl) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.rateLimiter = rateLimiter;
        this.events = events;
        this.currentUser = currentUser;
        this.site = site;
        this.clock = clock;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    /** [Yonetici] Kullaniciya gecici parola uretir; parola yalnizca donus degerinde vardir (loglanmaz). */
    @PreAuthorize("hasRole('ADMIN')")
    public String issueTemporaryPassword(Long userId) {
        AppUser user = users.findById(userId).orElseThrow(() -> new ResourceNotFoundException("Kullanıcı", "id", userId));
        if (user.isGuest()) {
            throw new BusinessRuleException("Demo (misafir) hesabının parolası yoktur.");
        }
        if (user.getId().equals(currentUser.require().id())) {
            throw new BusinessRuleException("Kendi parolanızı Profil sayfasından değiştirin.");
        }
        String temp = temporaryPassword();
        user.setPasswordHash(passwordEncoder.encode(temp));
        user.setMustChangePassword(true);
        user.setResetTokenHash(null); // acik e-posta baglantisi da gecersiz
        user.setResetTokenExpiresAt(null);
        users.save(user);
        return temp;
    }

    /** "Parolami unuttum": uygun hesap varsa sifirlama e-postasi yayinlar. Sonuc arayan icin her durumda aynidir. */
    public void requestReset(String rawEmail, String clientIp) {
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        rateLimiter.hit("pw-forgot-ip", clientIp, FORGOT_PER_IP_PER_HOUR, Duration.ofHours(1));
        rateLimiter.hit("pw-forgot-email", email, FORGOT_PER_EMAIL_PER_HOUR, Duration.ofHours(1));

        AppUser user = users.findWithCustomerByEmail(email).orElse(null);
        if (user == null || !user.isEnabled() || user.isGuest()) {
            return;
        }
        byte[] raw = new byte[32];
        random.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        user.setResetTokenHash(sha256(token)); // yeni istek eski baglantiyi gecersiz kilar
        user.setResetTokenExpiresAt(LocalDateTime.now(clock).plus(TOKEN_TTL));
        users.save(user);

        String name = user.getCustomer() != null ? " " + user.getCustomer().getFirstName() : "";
        events.publishEvent(new MailEvent(user.getEmail(), site.name() + ": Parola sıfırlama", """
                Merhaba%s,

                Hesabınız için parola sıfırlama istendi. Yeni parolanızı belirlemek için bağlantıyı açın
                (%d dakika geçerlidir, yalnızca bir kez kullanılabilir):

                %s/#parola-sifirla/%s

                Bu isteği siz yapmadıysanız bu e-postayı yok sayın; parolanız değişmez.

                %s""".formatted(name, TOKEN_TTL.toMinutes(), baseUrl, token, site.name())));
    }

    /** Jetonla yeni parola belirler; jeton gecersiz, kullanilmis veya suresi dolmussa 400. */
    public void reset(String token, String newPassword, String clientIp) {
        rateLimiter.hit("pw-reset-ip", clientIp, RESET_PER_IP_PER_HOUR, Duration.ofHours(1));
        AppUser user = users.findByResetTokenHash(sha256(token)).orElseThrow(() -> new InvalidRequestException(INVALID_LINK));
        if (user.getResetTokenExpiresAt() == null || !user.getResetTokenExpiresAt().isAfter(LocalDateTime.now(clock))
                || !user.isEnabled() || user.isGuest()) {
            throw new InvalidRequestException(INVALID_LINK);
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setResetTokenHash(null); // tek kullanimlik
        user.setResetTokenExpiresAt(null);
        user.setMustChangePassword(false);
        users.save(user);
    }

    private String temporaryPassword() {
        while (true) {
            StringBuilder sb = new StringBuilder(12);
            for (int i = 0; i < 12; i++) {
                sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
            }
            String p = sb.toString();
            if (p.chars().anyMatch(Character::isDigit) && p.chars().anyMatch(Character::isLetter)) {
                return p; // parola kuraliyla ayni: en az bir harf ve bir rakam
            }
        }
    }

    static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // her JVM'de bulunur
        }
    }
}
