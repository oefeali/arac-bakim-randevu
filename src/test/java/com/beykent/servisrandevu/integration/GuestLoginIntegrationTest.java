package com.beykent.servisrandevu.integration;

import com.beykent.servisrandevu.entity.AppUser;
import com.beykent.servisrandevu.repository.AppUserRepository;
import com.beykent.servisrandevu.repository.CustomerRepository;
import com.beykent.servisrandevu.repository.VehicleRepository;
import com.beykent.servisrandevu.service.GuestService;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Herkese acik demo: "Misafir olarak dene". Misafir YALNIZCA musteri yetkisindedir; yonetici alanlarina giremez,
 * birbirinin verisini goremez, dosya yukleyemez/parola degistiremez/hesap silemez ve kotalara tabidir.
 */
@TestPropertySource(properties = {
        "app.demo.guest-enabled=true",
        "app.demo.guest-max-per-hour-per-ip=1000",
        "app.demo.guest-max-vehicles=3",
        "app.demo.guest-max-active-appointments=2",
        "app.demo.guest-ttl-hours=6"})
class GuestLoginIntegrationTest extends AbstractIntegrationTest {

    @Autowired GuestService guestService;
    @Autowired AppUserRepository userRepository;
    @Autowired CustomerRepository customerRepository;
    @Autowired VehicleRepository vehicleRepository;

    @BeforeEach
    void mechanicsExist() throws Exception {
        // kapasite 3: ornek gelecek randevu uretilebilsin
        String admin = adminToken();
        for (int i = 0; i < 3; i++) {
            createMechanic(admin, true);
        }
    }

    private record Guest(String token, long userId, long customerId, String email, Instant expiresAt) {
    }

    private Guest startGuest() throws Exception {
        MvcResult r = mvc.perform(post("/api/v1/auth/guest")).andExpect(status().isCreated()).andReturn();
        JsonNode n = read(r);
        return new Guest(n.get("token").asText(), n.get("user").get("id").asLong(),
                n.get("user").get("customerId").asLong(), n.get("user").get("email").asText(),
                Instant.parse(n.get("expiresAt").asText()));
    }

    // ---------------- hesap ve ornek veri ----------------

    @Test
    @DisplayName("misafir oturumu: MUSTERI rolu + guest isareti; 2 ornek arac, gecmis randevular; jeton ~2 saat")
    void guestSessionIsCustomerWithSampleData() throws Exception {
        Guest g = startGuest();

        JsonNode me = read(getAs(g.token(), "/api/v1/auth/me"));
        assertThat(me.get("role").asText()).isEqualTo("CUSTOMER");
        assertThat(me.get("guest").asBoolean()).isTrue();
        assertThat(me.get("email").asText()).endsWith("@misafir.invalid");

        JsonNode vehicles = read(getAs(g.token(), "/api/v1/vehicles?size=50"));
        assertThat(vehicles.get("totalElements").asInt()).isEqualTo(2);
        for (JsonNode v : vehicles.get("content")) {
            assertThat(v.get("imageUrl").asText()).startsWith("/img/cars/c").endsWith(".svg");
            assertThat(v.get("plate").asText()).matches("\\d{2} [A-Z]{2} \\d{3}");
        }

        JsonNode appts = read(getAs(g.token(), "/api/v1/appointments?size=50"));
        List<String> statuses = new ArrayList<>();
        appts.get("content").forEach(a -> statuses.add(a.get("status").asText()));
        assertThat(statuses).contains("TAMAMLANDI", "IPTAL").hasSizeBetween(3, 4);
        assertThat(statuses.stream().filter(s -> s.equals("TAMAMLANDI")).count()).isEqualTo(2);
        // gelecekteki ornek randevu varsa BEKLEMEDE'dir ve en fazla bir tanedir
        assertThat(statuses.stream().filter(s -> s.equals("BEKLEMEDE")).count()).isLessThanOrEqualTo(1);

        Duration lifetime = Duration.between(Instant.now(), g.expiresAt());
        assertThat(lifetime).isBetween(Duration.ofMinutes(118), Duration.ofMinutes(121));
    }

    @Test
    @DisplayName("misafir yonetici alanlarina giremez: 403 (rol hicbir yolla yukselmez)")
    void guestCannotReachAdminApi() throws Exception {
        Guest g = startGuest();
        for (String url : List.of("/api/v1/customers", "/api/v1/mechanics", "/api/v1/admin/stats", "/api/v1/admin/users")) {
            assertThat(getAs(g.token(), url).getResponse().getStatus()).as(url).isEqualTo(403);
        }
        // yonetici islemi dene: kullanici etkinligini degistirme
        mvc.perform(auth(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch(
                                "/api/v1/admin/users/" + g.userId() + "/enabled"), g.token())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":false}"))
                .andExpect(status().isForbidden());
        // hesap hala MUSTERI
        assertThat(read(getAs(g.token(), "/api/v1/auth/me")).get("role").asText()).isEqualTo("CUSTOMER");
    }

    @Test
    @DisplayName("iki misafir birbirinin aracini/randevusunu goremez (404)")
    void guestsAreIsolated() throws Exception {
        Guest a = startGuest();
        Guest b = startGuest();
        JsonNode aVehicles = read(getAs(a.token(), "/api/v1/vehicles?size=50"));
        long aVehicleId = aVehicles.get("content").get(0).get("id").asLong();
        JsonNode aAppts = read(getAs(a.token(), "/api/v1/appointments?size=50"));
        long aApptId = aAppts.get("content").get(0).get("id").asLong();

        assertThat(getAs(b.token(), "/api/v1/vehicles/" + aVehicleId).getResponse().getStatus()).isEqualTo(404);
        assertThat(getAs(b.token(), "/api/v1/appointments/" + aApptId).getResponse().getStatus()).isEqualTo(404);
        JsonNode bVehicles = read(getAs(b.token(), "/api/v1/vehicles?size=50"));
        assertThat(bVehicles.get("totalElements").asInt()).isEqualTo(2);
        bVehicles.get("content").forEach(v -> assertThat(v.get("id").asLong()).isNotEqualTo(aVehicleId));
    }

    @Test
    @DisplayName("misafir hesabina parola ile girilemez (rastgele, kimsenin bilmedigi parola)")
    void passwordLoginIsImpossible() throws Exception {
        Guest g = startGuest();
        for (String guess : List.of("Misafir123!", "Sifre1234", "Musteri123!", "admin", g.email())) {
            mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content(body(Map.of("email", g.email(), "password", guess))))
                    .andExpect(status().isUnauthorized());
        }
    }

    // ---------------- kapali islemler ----------------

    @Test
    @DisplayName("misafir: dosya yukleme, parola degistirme, hesap silme kapali (403)")
    void restrictedActions() throws Exception {
        Guest g = startGuest();
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};

        MvcResult up = mvc.perform(auth(multipart("/api/v1/uploads")
                .file(new MockMultipartFile("file", "a.png", "image/png", png)), g.token())).andReturn();
        assertThat(up.getResponse().getStatus()).isEqualTo(403);
        assertThat(text(up)).contains("Demo");

        mvc.perform(auth(post("/api/v1/auth/password"), g.token()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("currentPassword", "x", "newPassword", "Yeni12345"))))
                .andExpect(status().isForbidden());

        mvc.perform(auth(delete("/api/v1/auth/me"), g.token()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("password", "x"))))
                .andExpect(status().isForbidden());

        // hesap hala yerinde
        assertThat(getAs(g.token(), "/api/v1/auth/me").getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("misafir kotalari: arac sayisi ve aktif randevu sayisi sinirli (409); iptal yer acar")
    void quotas() throws Exception {
        Guest g = startGuest();
        // arac: 2 ornek + 1 = 3 (sinir); 4. reddedilir
        createVehicle(g.token(), null);
        Map<String, Object> req = Map.of("plate", uniquePlate(), "brand", "Fiat", "model", "Egea", "modelYear", 2021, "mileage", 1000);
        MvcResult over = mvc.perform(auth(post("/api/v1/vehicles"), g.token()).contentType(MediaType.APPLICATION_JSON)
                .content(body(req))).andReturn();
        assertThat(over.getResponse().getStatus()).isEqualTo(409);
        assertThat(text(over)).contains("en fazla 3 araç");

        // randevu: ornek gelecek randevu (varsa) + yenisi = 2 (sinir); fazlasi reddedilir
        long vehicle = read(getAs(g.token(), "/api/v1/vehicles?size=50")).get("content").get(0).get("id").asLong();
        long active = activeCount(g.token());
        assertThat(active).isLessThanOrEqualTo(1);
        List<Long> booked = new ArrayList<>();
        for (int hour : List.of(9, 10, 11)) {
            if (activeCount(g.token()) >= 2) {
                break;
            }
            booked.add(book(g.token(), vehicle, slot(bookableDay(20), hour)));
        }
        assertThat(activeCount(g.token())).isEqualTo(2);
        MvcResult blocked = bookRaw(g.token(), vehicle, slot(bookableDay(21), 10));
        assertThat(blocked.getResponse().getStatus()).isEqualTo(409);
        assertThat(text(blocked)).contains("en fazla 2 aktif randevu");

        // bir randevuyu iptal edince yer acilir
        mvc.perform(auth(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch(
                                "/api/v1/appointments/" + booked.get(0) + "/status"), g.token())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"IPTAL\"}"))
                .andExpect(status().isOk());
        assertThat(bookRaw(g.token(), vehicle, slot(bookableDay(21), 10)).getResponse().getStatus()).isEqualTo(201);
    }

    private long activeCount(String token) throws Exception {
        JsonNode all = read(getAs(token, "/api/v1/appointments?size=100"));
        long n = 0;
        for (JsonNode a : all.get("content")) {
            if (List.of("BEKLEMEDE", "ONAYLANDI", "DEVAM_EDIYOR").contains(a.get("status").asText())) {
                n++;
            }
        }
        return n;
    }

    @Test
    @DisplayName("kayitli (misafir olmayan) musteriye misafir kotalari UYGULANMAZ")
    void registeredCustomersAreNotLimited() throws Exception {
        Account c = registerCustomer();
        for (int i = 0; i < 5; i++) {
            createVehicle(c.token(), null);
        }
        assertThat(read(getAs(c.token(), "/api/v1/vehicles?size=50")).get("totalElements").asInt()).isEqualTo(5);
        assertThat(read(getAs(c.token(), "/api/v1/auth/me")).get("guest").asBoolean()).isFalse();
    }

    // ---------------- temizlik ----------------

    @Test
    @DisplayName("suresi dolan misafir verisiyle silinir; yeni misafir ve kayitli musteri etkilenmez")
    void purgeRemovesOnlyExpiredGuests() throws Exception {
        Guest old = startGuest();
        Guest fresh = startGuest();
        Account registered = registerCustomer();
        createVehicle(registered.token(), null);
        flushAndClear();
        long vehiclesBefore = vehicleRepository.count();

        // "old" hesabi 7 saat once olusmus gibi yap (omur 6 saat)
        em.createQuery("update AppUser u set u.createdAt = :d where u.id = :id")
                .setParameter("d", LocalDateTime.now().minusHours(7)).setParameter("id", old.userId()).executeUpdate();
        flushAndClear();

        assertThat(guestService.purgeExpired()).isEqualTo(1);
        flushAndClear();

        assertThat(userRepository.findById(old.userId())).isEmpty();
        assertThat(customerRepository.findById(old.customerId())).isEmpty();
        assertThat(vehicleRepository.count()).isLessThan(vehiclesBefore); // eski misafirin 2 araci gitti
        assertThat(vehicleRepository.count()).isEqualTo(vehiclesBefore - 2);
        assertThat(userRepository.findById(fresh.userId())).isPresent();
        assertThat(userRepository.findById(registered.userId())).isPresent();
        // silinen misafirin jetonu artik gecersiz
        assertThat(getAs(old.token(), "/api/v1/auth/me").getResponse().getStatus()).isEqualTo(401);
        assertThat(getAs(fresh.token(), "/api/v1/auth/me").getResponse().getStatus()).isEqualTo(200);
        // ikinci calistirma bir sey silmez
        assertThat(guestService.purgeExpired()).isZero();
    }

    @Test
    @DisplayName("giris ekrani bilgisi: /public/site misafir girisinin acik oldugunu soyler")
    void publicSiteAdvertisesGuestLogin() throws Exception {
        JsonNode n = read(mvc.perform(get("/api/v1/public/site")).andExpect(status().isOk()).andReturn());
        assertThat(n.get("guestLogin").asBoolean()).isTrue();
        assertThat(n.get("guestTtlHours").asInt()).isEqualTo(6);
    }

    @Test
    @DisplayName("misafir hesabi veritabaninda guest=true ve CUSTOMER; yonetici sayisi degismez")
    void guestFlagPersistedAndNoNewAdmin() throws Exception {
        long adminsBefore = userRepository.findAll().stream().filter(u -> u.getRole().name().equals("ADMIN")).count();
        Guest g = startGuest();
        flushAndClear();
        AppUser u = userRepository.findById(g.userId()).orElseThrow();
        assertThat(u.isGuest()).isTrue();
        assertThat(u.getRole().name()).isEqualTo("CUSTOMER");
        assertThat(userRepository.findAll().stream().filter(x -> x.getRole().name().equals("ADMIN")).count()).isEqualTo(adminsBefore);
    }
}
