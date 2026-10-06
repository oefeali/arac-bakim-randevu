package com.beykent.servisrandevu.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Giris ucu IP basina dakikalik sinirli: her deneme BCrypt (CPU) tuketir; farkli e-postalarla tarama (hesap kilidini
 * tetiklemeden) sunucuyu doldurmasin. Ozel (dusuk) sinir yuzunden kendi Spring baglamini kullanir.
 */
@TestPropertySource(properties = "app.security.login-max-per-ip-per-minute=5")
class LoginFloodIntegrationTest extends AbstractIntegrationTest {

    private int login(String ip, String email, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").with(r -> { r.setRemoteAddr(ip); return r; })
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("email", email, "password", password)))).andReturn().getResponse().getStatus();
    }

    @Test
    @DisplayName("ayni IP'den dakikada 5 denemeden sonra 429 (her seferinde FARKLI e-posta olsa bile); baska IP etkilenmez")
    void perIpPerMinuteLimit() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertThat(login("198.51.100.50", "kimse" + i + "@example.com", "YanlisParola1")).isEqualTo(401);
        }
        assertThat(login("198.51.100.50", "baska@example.com", "YanlisParola1")).isEqualTo(429);
        // dogru kimlik bilgisi de sinira sayilir (CPU maliyeti ayni)
        assertThat(login("198.51.100.50", ADMIN_EMAIL, ADMIN_PASSWORD)).isEqualTo(429);
        // baska IP normal calisir
        assertThat(login("198.51.100.51", ADMIN_EMAIL, ADMIN_PASSWORD)).isEqualTo(200);
    }
}
