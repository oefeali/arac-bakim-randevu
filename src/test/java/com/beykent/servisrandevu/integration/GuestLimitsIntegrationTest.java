package com.beykent.servisrandevu.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Misafir girisini kotuye kullanimdan koruyan iki sinir: IP basina saatlik oturum ve es zamanli toplam hesap tavani.
 * Ozel (dusuk) sinirlar yuzunden kendi Spring baglamini kullanir.
 */
@TestPropertySource(properties = {
        "app.demo.guest-enabled=true",
        "app.demo.guest-max-per-hour-per-ip=3",
        "app.demo.guest-max-active=4",
        "app.demo.guest-ttl-hours=6"})
class GuestLimitsIntegrationTest extends AbstractIntegrationTest {

    private MvcResult guestFrom(String ip) throws Exception {
        return mvc.perform(post("/api/v1/auth/guest").with(r -> { r.setRemoteAddr(ip); return r; })).andReturn();
    }

    @Test
    @DisplayName("IP basina saatte 3 misafir oturumu; 4.'su 429 + Retry-After; baska IP etkilenmez")
    void perIpHourlyLimit() throws Exception {
        for (int i = 0; i < 3; i++) {
            assertThat(guestFrom("198.51.100.20").getResponse().getStatus()).isEqualTo(201);
        }
        MvcResult blocked = guestFrom("198.51.100.20");
        assertThat(blocked.getResponse().getStatus()).isEqualTo(429);
        assertThat(blocked.getResponse().getHeader("Retry-After")).isNotNull();
        assertThat(guestFrom("198.51.100.21").getResponse().getStatus()).isEqualTo(201); // 4. hesap (tavan 4)
    }

    @Test
    @DisplayName("es zamanli hesap tavani (4): dolunca 429; suresi dolanlar temizlenince yer acilir")
    void globalCapAndRecovery() throws Exception {
        long[] ids = new long[4];
        for (int i = 0; i < 4; i++) {
            MvcResult r = guestFrom("203.0.113." + (10 + i)); // her biri ayri IP: IP siniri devreye girmesin
            assertThat(r.getResponse().getStatus()).isEqualTo(201);
            ids[i] = read(r).get("user").get("id").asLong();
        }
        MvcResult full = guestFrom("203.0.113.99");
        assertThat(full.getResponse().getStatus()).isEqualTo(429);
        JsonNode err = read(full);
        assertThat(err.get("message").asText()).contains("yoğun");

        // iki misafirin omru dolsun -> sonraki istek once temizlik yapar, yer acilir
        em.createQuery("update AppUser u set u.createdAt = :d where u.id in (:a, :b)")
                .setParameter("d", LocalDateTime.now().minusHours(7)).setParameter("a", ids[0]).setParameter("b", ids[1])
                .executeUpdate();
        flushAndClear();
        assertThat(guestFrom("203.0.113.100").getResponse().getStatus()).isEqualTo(201);
    }
}
