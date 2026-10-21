package com.beykent.servisrandevu.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Yerel gelistirme (h2) profilinin ornek verisi: sema ile uyumlu mu, tarihler BUGUNE gore mi, demo hesaplar giris yapabiliyor mu?
 * ("test" profili sonra gelir: bellek ici veritabani + test ayarlari kazanir; h2 profili yalnizca seeder'i etkinlestirir.)
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"h2", "test"})
class DemoDataSeederIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private JsonNode call(String method, String url, String token, Object body) throws Exception {
        var req = method.equals("POST") ? post(url) : get(url);
        if (token != null) req.header("Authorization", "Bearer " + token);
        if (body != null) req.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        return json.readTree(mvc.perform(req).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("demo veri: 8 musteri, 20 arac, 19 randevu; randevular bugune gore; demo hesaplar giris yapar")
    void seedsRelativeToToday() throws Exception {
        String admin = call("POST", "/api/v1/auth/login", null, Map.of("email", "admin@test.com", "password", "Admin123!")).get("token").asText();

        assertThat(call("GET", "/api/v1/customers?size=1", admin, null).get("totalElements").asInt()).isEqualTo(8);
        assertThat(call("GET", "/api/v1/vehicles?size=1", admin, null).get("totalElements").asInt()).isEqualTo(20);
        JsonNode appts = call("GET", "/api/v1/appointments?size=100&sort=appointmentDate", admin, null);
        assertThat(appts.get("totalElements").asInt()).isEqualTo(19);

        LocalDate today = LocalDate.now();
        int future = 0, past = 0;
        for (JsonNode a : appts.get("content")) {
            LocalDateTime d = LocalDateTime.parse(a.get("appointmentDate").asText());
            String st = a.get("status").asText();
            assertThat(d.getDayOfWeek()).as("pazar kapali").isNotEqualTo(java.time.DayOfWeek.SUNDAY);
            assertThat(d.getMinute()).isZero();
            if (d.toLocalDate().isBefore(today)) {
                past++;
                assertThat(st).as("gecmis randevu sonuclanmis olmali").isIn("TAMAMLANDI", "IPTAL");
            } else if (d.toLocalDate().isAfter(today)) {
                future++;
                assertThat(st).as("gelecek randevu aktif veya iptal").isIn("BEKLEMEDE", "ONAYLANDI", "IPTAL");
            }
        }
        assertThat(past).isEqualTo(6);
        assertThat(future).isEqualTo(10);

        // demo musteri hesabi (h2 profili ayari) giris yapar ve yalnizca kendi verisini gorur
        String ahmet = call("POST", "/api/v1/auth/login", null, Map.of("email", "ahmet.yilmaz@example.com", "password", "Musteri123!")).get("token").asText();
        JsonNode mine = call("GET", "/api/v1/vehicles?size=100", ahmet, null);
        assertThat(mine.get("totalElements").asInt()).isEqualTo(3);

        // ornek is kalemleri: ahmet'in kaporta randevusunda onayi bekleyen bir ek is var, nihai ucret onaylilarin toplami
        JsonNode myAppts = call("GET", "/api/v1/appointments?size=100", ahmet, null).get("content");
        JsonNode withExtra = null;
        for (JsonNode a : myAppts) {
            if (a.get("pendingItemCount").asInt() > 0) withExtra = a;
        }
        assertThat(withExtra).as("onay bekleyen ek isli randevu").isNotNull();
        assertThat(withExtra.get("finalCost").decimalValue()).isEqualByComparingTo("5500");
    }
}
