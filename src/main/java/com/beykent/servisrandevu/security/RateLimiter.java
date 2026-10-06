package com.beykent.servisrandevu.security;

import com.beykent.servisrandevu.exception.TooManyRequestsException;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Kayan pencere (sliding window) hiz siniri: {@code bucket|anahtar} basina belirli surede en fazla N islem.
 *
 * <p>Bellek ici (tek sunucu). Coklu sunucuda paylasimli depo (Redis vb.) gerekir. Tum pencereler en fazla
 * 1 saattir; bu yuzden 1 saatten eski kayitlar temizlenir.
 */
@Component
public class RateLimiter {

    private static final Duration MAX_RETENTION = Duration.ofHours(1);
    private static final int PURGE_THRESHOLD = 10_000;

    private final ConcurrentHashMap<String, Deque<Instant>> hits = new ConcurrentHashMap<>();
    private final Clock clock;

    public RateLimiter(Clock clock) {
        this.clock = clock;
    }

    /** Bir islem sayar; sinir asildiysa {@link TooManyRequestsException} (429) firlatir. */
    public void hit(String bucket, String key, int max, Duration window) {
        Instant now = clock.instant();
        if (hits.size() > PURGE_THRESHOLD) {
            purge(now);
        }
        Deque<Instant> d = hits.computeIfAbsent(bucket + "|" + key, k -> new ArrayDeque<>());
        synchronized (d) {
            Instant cutoff = now.minus(window);
            while (!d.isEmpty() && d.peekFirst().isBefore(cutoff)) {
                d.pollFirst();
            }
            if (d.size() >= max) {
                long retry = Math.max(1, Duration.between(now, d.peekFirst().plus(window)).toSeconds() + 1);
                throw new TooManyRequestsException("Çok fazla istek. Lütfen biraz sonra tekrar deneyin.", retry);
            }
            d.addLast(now);
        }
    }

    private void purge(Instant now) {
        Instant cutoff = now.minus(MAX_RETENTION);
        hits.entrySet().removeIf(e -> {
            synchronized (e.getValue()) {
                return e.getValue().isEmpty() || e.getValue().peekLast().isBefore(cutoff);
            }
        });
    }
}