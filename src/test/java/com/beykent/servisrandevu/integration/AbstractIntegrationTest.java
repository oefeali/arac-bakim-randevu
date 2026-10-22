package com.beykent.servisrandevu.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Uctan uca (HTTP -> guvenlik -> controller -> servis -> H2) entegrasyon testleri icin taban.
 *
 * <p>Gercek Spring baglami ve gercek JWT akisi kullanilir. Her test bir islem (transaction)
 * icinde calisir ve sonunda geri alinir; testler birbirinin verisini gormez. Yonetici hesabi
 * uygulama acilirken {@code AdminBootstrap} tarafindan olusturulur (admin@test.com).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public abstract class AbstractIntegrationTest {

    protected static final String ADMIN_EMAIL = "admin@test.com";
    protected static final String ADMIN_PASSWORD = "Admin123!";
    protected static final String PASSWORD = "Sifre1234";

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper json;
    @Autowired protected EntityManager em;

    // ---------------- kimlik yardimcilari ----------------

    protected static String uniqueEmail() {
        return "user-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
    }

    /** Sonraki gecerli (pazar olmayan) is gunu, bugunden en az 3 gun sonra. */
    protected static LocalDate bookableDay(int minDaysAhead) {
        LocalDate d = LocalDate.now().plusDays(minDaysAhead);
        while (d.getDayOfWeek() == DayOfWeek.SUNDAY) {
            d = d.plusDays(1);
        }
        return d;
    }

    protected static LocalDateTime slot(LocalDate day, int hour) {
        return day.atTime(hour, 0);
    }

    protected MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder b, String token) {
        return b.header("Authorization", "Bearer " + token);
    }

    protected String body(Object o) throws Exception {
        return json.writeValueAsString(o);
    }

    /** MockMvc yaniti varsayilan olarak ISO-8859-1 cozer; API UTF-8 dondurdugu icin acikca UTF-8 okunur. */
    protected String text(MvcResult r) throws Exception {
        return r.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    protected JsonNode read(MvcResult r) throws Exception {
        return json.readTree(text(r));
    }

    /**
     * Bekleyen degisiklikleri yazip persistence context'i temizler. Testler tek bir islem icinde calistigi
     * icin (gercekte her istek kendi context'ini acar) iliski koleksiyonlari (musteri.vehicles vb.) bayat
     * kalabilir; silme gibi cascade gerektiren adimlardan once cagrilir.
     */
    protected void flushAndClear() {
        em.flush();
        em.clear();
    }

    protected String adminToken() throws Exception {
        return loginToken(ADMIN_EMAIL, ADMIN_PASSWORD);
    }

    protected String loginToken(String email, String password) throws Exception {
        MvcResult r = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return read(r).get("token").asText();
    }

    /** Yeni musteri kaydeder; {email, token, customerId} dondurur. */
    protected Account registerCustomer() throws Exception {
        String email = uniqueEmail();
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("firstName", "Test");
        req.put("lastName", "Musteri");
        req.put("phone", "5551234567");
        req.put("email", email);
        req.put("password", PASSWORD);
        MvcResult r = mvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body(req)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode n = read(r);
        return new Account(email, n.get("token").asText(), n.get("user").get("id").asLong(),
                n.get("user").get("customerId").asLong());
    }

    protected record Account(String email, String token, long userId, long customerId) {
    }

    // ---------------- veri yardimcilari ----------------

    private static final java.util.concurrent.atomic.AtomicInteger PLATE_SEQ = new java.util.concurrent.atomic.AtomicInteger(1000);

    /** Her cagrida benzersiz plaka ("34 ZZ 1000", "34 ZZ 1001", ...): rastgele cakisma/arama bulaniklik riski yok. */
    protected static String uniquePlate() {
        return "34 ZZ " + PLATE_SEQ.getAndIncrement();
    }

    /** Arac olusturur; musteri token'i ile ise sahibi otomatik kendisidir, yonetici ise customerId verilir. */
    protected long createVehicle(String token, Long customerId) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("plate", uniquePlate());
        req.put("brand", "Toyota");
        req.put("model", "Corolla");
        req.put("modelYear", 2020);
        req.put("mileage", 50000);
        if (customerId != null) {
            req.put("customerId", customerId);
        }
        MvcResult r = mvc.perform(auth(post("/api/v1/vehicles"), token)
                        .contentType(MediaType.APPLICATION_JSON).content(body(req)))
                .andExpect(status().isCreated())
                .andReturn();
        return read(r).get("id").asLong();
    }

    protected long createMechanic(String adminToken, boolean available) throws Exception {
        Map<String, Object> req = Map.of("firstName", "Usta", "lastName", "Test", "specialization", "Motor", "available", available);
        MvcResult r = mvc.perform(auth(post("/api/v1/mechanics"), adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(req)))
                .andExpect(status().isCreated())
                .andReturn();
        return read(r).get("id").asLong();
    }

    /**
     * Randevu olusturur ve durum kodunu kontrol etmeden sonucu dondurur. Varsayilan hizmet 1 dilimlik MUAYENE'dir:
     * eski testler "saat basi bir is" varsayimiyla yazildi (PERIYODIK_BAKIM artik 2 dilim; bkz. paket D plani).
     */
    protected MvcResult bookRaw(String token, long vehicleId, LocalDateTime when) throws Exception {
        return bookRaw(token, vehicleId, when, "MUAYENE");
    }

    protected MvcResult bookRaw(String token, long vehicleId, LocalDateTime when, String serviceType) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("vehicleId", vehicleId);
        req.put("appointmentDate", when.toString());
        req.put("serviceType", serviceType);
        req.put("description", "Test randevusu");
        return mvc.perform(auth(post("/api/v1/appointments"), token)
                .contentType(MediaType.APPLICATION_JSON).content(body(req))).andReturn();
    }

    protected long book(String token, long vehicleId, LocalDateTime when) throws Exception {
        MvcResult r = bookRaw(token, vehicleId, when);
        org.junit.jupiter.api.Assertions.assertEquals(201, r.getResponse().getStatus(), r.getResponse().getContentAsString());
        return read(r).get("id").asLong();
    }

    protected MvcResult getAs(String token, String url) throws Exception {
        return mvc.perform(auth(get(url), token)).andReturn();
    }
}
