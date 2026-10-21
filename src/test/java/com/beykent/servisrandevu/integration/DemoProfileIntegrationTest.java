package com.beykent.servisrandevu.integration;

import com.beykent.servisrandevu.enums.Role;
import com.beykent.servisrandevu.repository.AppUserRepository;
import com.beykent.servisrandevu.repository.CustomerRepository;
import com.beykent.servisrandevu.repository.MechanicRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.availability.AvailabilityChangeEvent;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.context.ApplicationContext;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Herkese acik canli demo profili (render.yaml'in kullandigi): "demo". Internete acilacak profilin guvenli
 * varsayilanlari: bilinen hesap yok, yonetici yok, H2 konsolu yok, misafir girisi acik ve yalnizca musteri yetkili.
 * (Yalnizca "demo" profili: test profili/ayarlari karismaz; gizli anahtar ortam degiskeni gibi verilir.)
 */
@SpringBootTest(properties = {
        "JWT_SECRET=demo-profile-test-secret-0123456789-abcdef",
        "app.upload-dir=target/test-uploads-demo"})
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class DemoProfileIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AppUserRepository users;
    @Autowired CustomerRepository customers;
    @Autowired MechanicRepository mechanics;
    @Autowired ApplicationContext context;

    @Test
    @DisplayName("acilis bitmeden (ornek veri yuklenmeden) gelen API istegi 503 + Retry-After alir, veri yazilmaz")
    void apiRefusedUntilStartupFinished() throws Exception {
        long before = customers.count();
        AvailabilityChangeEvent.publish(context, ReadinessState.REFUSING_TRAFFIC);
        try {
            MvcResult r = mvc.perform(post("/api/v1/auth/guest")).andReturn();
            assertThat(r.getResponse().getStatus()).isEqualTo(503);
            assertThat(r.getResponse().getHeader("Retry-After")).isNotBlank();
            assertThat(customers.count()).as("misafir musterisi olusmamali").isEqualTo(before);
            // statik dosyalar ve saglik ucu acik kalir (Render saglik kontrolu)
            assertThat(mvc.perform(get("/actuator/health")).andReturn().getResponse().getStatus()).isNotEqualTo(503);
        } finally {
            AvailabilityChangeEvent.publish(context, ReadinessState.ACCEPTING_TRAFFIC);
        }
        assertThat(mvc.perform(get("/api/v1/public/site")).andReturn().getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("demo profili: yonetici ve bilinen parolali hesap YOK; ornek usta/musteri verisi var")
    void noKnownAccounts() {
        assertThat(users.existsByRole(Role.ADMIN)).as("yonetici hesabi olusmamali").isFalse();
        assertThat(users.count()).as("hicbir giris hesabi olusmamali").isZero();
        assertThat(mechanics.count()).isEqualTo(6);
        assertThat(customers.count()).isEqualTo(8);
    }

    @Test
    @DisplayName("demo profili: bilinen demo/yerel kimlik bilgileriyle giris YAPILAMAZ")
    void knownCredentialsDoNotWork() throws Exception {
        for (Map<String, String> c : java.util.List.of(
                Map.of("email", "admin@autoservis.com", "password", "Admin123!"),
                Map.of("email", "admin@test.com", "password", "Admin123!"),
                Map.of("email", "ahmet.yilmaz@example.com", "password", "Musteri123!"))) {
            assertThat(mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(c))).andReturn().getResponse().getStatus()).isEqualTo(401);
        }
    }

    @Test
    @DisplayName("demo profili: misafir girisi acik, yalnizca MUSTERI; yonetici API'si 403; H2 konsolu yok")
    void guestWorksAndIsNotAdmin() throws Exception {
        JsonNode site = read(mvc.perform(get("/api/v1/public/site")).andReturn());
        assertThat(site.get("guestLogin").asBoolean()).isTrue();

        MvcResult r = mvc.perform(post("/api/v1/auth/guest")).andReturn();
        assertThat(r.getResponse().getStatus()).isEqualTo(201);
        JsonNode g = read(r);
        assertThat(g.get("user").get("role").asText()).isEqualTo("CUSTOMER");
        assertThat(g.get("user").get("guest").asBoolean()).isTrue();
        String token = g.get("token").asText();

        for (String url : java.util.List.of("/api/v1/customers", "/api/v1/mechanics", "/api/v1/admin/stats", "/api/v1/admin/users")) {
            assertThat(mvc.perform(get(url).header("Authorization", "Bearer " + token)).andReturn().getResponse().getStatus())
                    .as(url).isEqualTo(403);
        }
        // ornek verideki baska musterilerin araclari misafire gorunmez: yalniz kendi 2 araci
        JsonNode vehicles = read(mvc.perform(get("/api/v1/vehicles?size=100").header("Authorization", "Bearer " + token)).andReturn());
        assertThat(vehicles.get("totalElements").asInt()).isEqualTo(2);
        // H2 konsolu kapali (200 donmemeli)
        assertThat(mvc.perform(get("/h2-console")).andReturn().getResponse().getStatus()).isNotEqualTo(200);
    }

    private JsonNode read(MvcResult r) throws Exception {
        return json.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }
}
