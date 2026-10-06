package com.beykent.servisrandevu.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MvcResult;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Kayit (spam hesap) ve yukleme (disk tuketimi) icin IP/kullanici basina saatlik sinirlar.
 * Ozel (dusuk) sinirlar yuzunden kendi Spring baglamini kullanir.
 */
@TestPropertySource(properties = {"app.security.signup-max-per-hour=3", "app.security.upload-max-per-hour=2"})
class RateLimitIntegrationTest extends AbstractIntegrationTest {

    private int register(String ip) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("firstName", "Spam"); req.put("lastName", "Bot"); req.put("phone", "5551234567");
        req.put("email", uniqueEmail()); req.put("password", PASSWORD);
        return mvc.perform(post("/api/v1/auth/register").with(r -> { r.setRemoteAddr(ip); return r; })
                .contentType(MediaType.APPLICATION_JSON).content(body(req))).andReturn().getResponse().getStatus();
    }

    @Test
    @DisplayName("kayit: ayni IP'den saatte 3 hesaptan fazlasi 429; baska IP etkilenmez")
    void signupIsRateLimitedPerIp() throws Exception {
        assertThat(register("198.51.100.7")).isEqualTo(201);
        assertThat(register("198.51.100.7")).isEqualTo(201);
        assertThat(register("198.51.100.7")).isEqualTo(201);
        assertThat(register("198.51.100.7")).isEqualTo(429);
        assertThat(register("198.51.100.8")).isEqualTo(201);
    }

    @Test
    @DisplayName("yukleme: kullanici basina saatte 2 dosyadan fazlasi 429")
    void uploadIsRateLimitedPerUser() throws Exception {
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};
        String token = registerCustomer().token();
        String other = registerCustomer().token();
        int[] codes = new int[3];
        for (int i = 0; i < 3; i++) {
            MvcResult r = mvc.perform(auth(multipart("/api/v1/uploads").file(new MockMultipartFile("file", "a.png", "image/png", png)), token)).andReturn();
            codes[i] = r.getResponse().getStatus();
        }
        assertThat(codes).containsExactly(200, 200, 429);
        // baska kullanici etkilenmez
        mvc.perform(auth(multipart("/api/v1/uploads").file(new MockMultipartFile("file", "a.png", "image/png", png)), other))
                .andReturn().getResponse().getStatus();
    }
}
