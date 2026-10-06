package com.beykent.servisrandevu.security;

import com.beykent.servisrandevu.config.SecurityProperties;
import com.beykent.servisrandevu.exception.TooManyRequestsException;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Kaba kuvvet (brute-force) parola denemelerini yavaslatir. IKI katmanli:
 *
 * <ol>
 *     <li><b>E-posta + IP</b> basina {@code loginMaxPerIp} hata: bir saldirgan yalnizca kendi IP'sinden kilitlenir
 *         (mesru kullanici etkilenmez).</li>
 *     <li><b>Hesap</b> basina {@code loginMaxPerAccount} hata, IP'den BAGIMSIZ: saldirgan her istekte baska IP
 *         (ornegin sahte X-Forwarded-For) kullanarak ilk sinirdan kacsa bile bu tavan asilamaz.</li>
 * </ol>
 * Ikinci katmanin bedeli: hesap adini bilen biri o hesabi {@code lockMinutes} dakika kilitleyebilir
 * (sinirsiz tahmin yerine bilinen ve kabul edilen odunlesim). Bellek ici (tek sunucu); coklu sunucuda
 * paylasimli depo gerekir.
 */
@Component
public class LoginAttemptService {

    private static final int PURGE_THRESHOLD = 10_000;

    private record Entry(int failures, Instant lockedUntil, Instant lastFailure) {
    }

    private final ConcurrentHashMap<String, Entry> attempts = new ConcurrentHashMap<>();
    private final Clock clock;
    private final int maxPerIp;
    private final int maxPerAccount;
    private final Duration lock;

    public LoginAttemptService(Clock clock, SecurityProperties props) {
        this.clock = clock;
        this.maxPerIp = props.loginMaxPerIp();
        this.maxPerAccount = props.loginMaxPerAccount();
        this.lock = Duration.ofMinutes(props.lockMinutes());
    }

    /** Anahtar bicimleri: ipKey = "e-posta|ip", accountKey = "e-posta". */
    public void assertNotLocked(String ipKey, String accountKey) {
        check("ip|" + ipKey);
        check("acct|" + accountKey);
    }

    public void recordFailure(String ipKey, String accountKey) {
        Instant now = clock.instant();
        if (attempts.size() > PURGE_THRESHOLD) {
            purgeExpired(now);
        }
        bump("ip|" + ipKey, maxPerIp, now);
        bump("acct|" + accountKey, maxPerAccount, now);
    }

    public void reset(String ipKey, String accountKey) {
        attempts.remove("ip|" + ipKey);
        attempts.remove("acct|" + accountKey);
    }

    private void check(String key) {
        Entry e = attempts.get(key);
        if (e == null || e.lockedUntil() == null) {
            return;
        }
        Instant now = clock.instant();
        if (now.isBefore(e.lockedUntil())) {
            long seconds = Duration.between(now, e.lockedUntil()).toSeconds() + 1;
            throw new TooManyRequestsException(
                    "Çok fazla hatalı deneme. %d dakika sonra tekrar deneyin.".formatted((seconds + 59) / 60), seconds);
        }
        attempts.remove(key, e); // kilit suresi doldu
    }

    private void bump(String key, int max, Instant now) {
        attempts.merge(key, new Entry(1, null, now), (old, fresh) -> {
            boolean stale = old.lastFailure().plus(lock).isBefore(now); // eski seri: sifirdan basla
            int failures = stale ? 1 : old.failures() + 1;
            Instant lockedUntil = failures >= max ? now.plus(lock) : null;
            return new Entry(failures, lockedUntil, now);
        });
    }

    private void purgeExpired(Instant now) {
        attempts.entrySet().removeIf(en -> en.getValue().lastFailure().plus(lock).isBefore(now));
    }
}