package com.beykent.servisrandevu.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * YARIS DURUMU (race condition) testleri: ayni anda gelen istekler kapasiteyi/arac cakismasini asmamali.
 *
 * <p>Gercek islemler (transaction) tamamlanir; bu yuzden sinif {@code @Transactional} DEGILDIR ve baglam
 * sonunda atilir ({@code @DirtiesContext}) ki diger testlerin verisini kirletmesin.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class BookingConcurrencyIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private JsonNode call(String url, String token, Object body) throws Exception {
        var req = post(url).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        if (token != null) req.header("Authorization", "Bearer " + token);
        var res = mvc.perform(req).andReturn().getResponse();
        var n = res.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        var node = n.isBlank() ? json.createObjectNode() : json.readTree(n);
        ((com.fasterxml.jackson.databind.node.ObjectNode) node).put("_status", res.getStatus());
        return node;
    }

    private String login(String email, String pw) throws Exception {
        return call("/api/v1/auth/login", null, Map.of("email", email, "password", pw)).get("token").asText();
    }

    private LocalDate day() {
        LocalDate d = LocalDate.now().plusDays(3);
        while (d.getDayOfWeek() == DayOfWeek.SUNDAY) d = d.plusDays(1);
        return d;
    }

    /** Kayitli bir musteri ve bir araci olusturur: [token, vehicleId] */
    private String[] customerWithVehicle() throws Exception {
        String email = "race-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        Map<String, Object> reg = new LinkedHashMap<>();
        reg.put("firstName", "Yaris"); reg.put("lastName", "Testi"); reg.put("phone", "5551234567");
        reg.put("email", email); reg.put("password", "Sifre1234");
        String token = call("/api/v1/auth/register", null, reg).get("token").asText();
        String plate = "34 " + (char) ('A' + (int) (Math.random() * 26)) + (char) ('A' + (int) (Math.random() * 26)) + " " + (1000 + (int) (Math.random() * 9000));
        long vid = call("/api/v1/vehicles", token, Map.of("plate", plate, "brand", "A", "model", "B", "modelYear", 2020, "mileage", 1)).get("id").asLong();
        return new String[]{token, String.valueOf(vid)};
    }

    private List<Integer> fireAtOnce(List<java.util.concurrent.Callable<Integer>> jobs) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(jobs.size());
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Integer>> fs = new ArrayList<>();
        for (var job : jobs) {
            fs.add(pool.submit(() -> { go.await(); return job.call(); }));
        }
        go.countDown();
        List<Integer> codes = new ArrayList<>();
        for (var f : fs) codes.add(f.get());
        pool.shutdown();
        return codes;
    }

    @Test
    @DisplayName("ayni saat dilimine ayni anda gelen 8 randevu istegi: kapasite (1 usta) ASILMAZ, tam 1 tanesi 201")
    void capacityIsNotExceededUnderConcurrency() throws Exception {
        String admin = login("admin@test.com", "Admin123!");
        call("/api/v1/mechanics", admin, Map.of("firstName", "Tek", "lastName", "Usta", "available", true)); // kapasite = 1
        List<String[]> people = new ArrayList<>();
        for (int i = 0; i < 8; i++) people.add(customerWithVehicle());
        String when = day().atTime(10, 0).toString();

        List<java.util.concurrent.Callable<Integer>> jobs = new ArrayList<>();
        for (String[] p : people) {
            jobs.add(() -> call("/api/v1/appointments", p[0], Map.of("vehicleId", Long.parseLong(p[1]), "appointmentDate", when, "serviceType", "ARIZA")).get("_status").asInt());
        }
        List<Integer> codes = fireAtOnce(jobs);

        assertThat(codes.stream().filter(c -> c == 201).count()).as("basarili: %s", codes).isEqualTo(1);
        assertThat(codes.stream().filter(c -> c == 409).count()).as("reddedilen: %s", codes).isEqualTo(7);
    }

    @Test
    @DisplayName("ayni arac icin ayni anda gelen 6 randevu istegi: arac cift rezerve edilmez, tam 1 tanesi 201")
    void vehicleIsNotDoubleBookedUnderConcurrency() throws Exception {
        String admin = login("admin@test.com", "Admin123!");
        for (int i = 0; i < 6; i++) call("/api/v1/mechanics", admin, Map.of("firstName", "U" + i, "lastName", "S", "available", true)); // kapasite yuksek
        String[] p = customerWithVehicle();
        String when = day().plusDays(1).atTime(14, 0).toString();
        if (LocalDate.parse(when.substring(0, 10)).getDayOfWeek() == DayOfWeek.SUNDAY) when = LocalDate.parse(when.substring(0, 10)).plusDays(1).atTime(14, 0).toString();
        final String slot = when;

        List<java.util.concurrent.Callable<Integer>> jobs = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            jobs.add(() -> call("/api/v1/appointments", p[0], Map.of("vehicleId", Long.parseLong(p[1]), "appointmentDate", slot, "serviceType", "ARIZA")).get("_status").asInt());
        }
        List<Integer> codes = fireAtOnce(jobs);

        assertThat(codes.stream().filter(c -> c == 201).count()).as("basarili: %s", codes).isEqualTo(1);
    }
}
