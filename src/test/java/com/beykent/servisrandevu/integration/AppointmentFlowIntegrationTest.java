package com.beykent.servisrandevu.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Randevu yasam dongusu ve is kurallari (uctan uca): olustur -> cakisma -> iptal -> yeniden al ->
 * onayla + usta ata -> usta cakismasi -> baslat -> tamamla; kapasite, saat dilimleri, silme korumalari.
 */
class AppointmentFlowIntegrationTest extends AbstractIntegrationTest {

    private void setStatus(String token, long id, String json, int expected) throws Exception {
        mvc.perform(auth(patch("/api/v1/appointments/" + id + "/status"), token)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().is(expected));
    }

    @Test
    @DisplayName("tam yasam dongusu: BEKLEMEDE -> ONAYLANDI(+usta,+ucret,+not) -> DEVAM_EDIYOR -> TAMAMLANDI; musteri notu gorur")
    void fullLifecycle() throws Exception {
        String admin = adminToken();
        long mech = createMechanic(admin, true);
        Account c = registerCustomer();
        long vehicle = createVehicle(c.token(), null);
        long appt = book(c.token(), vehicle, slot(bookableDay(3), 10));

        // onayla + usta + ucret + not, tek adimda
        String approve = body(Map.of("status", "ONAYLANDI", "mechanicId", mech, "estimatedCost", 3200, "adminNote", "Parça siparişi verildi"));
        mvc.perform(auth(patch("/api/v1/appointments/" + appt + "/status"), admin)
                        .contentType(MediaType.APPLICATION_JSON).content(approve))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ONAYLANDI"))
                .andExpect(jsonPath("$.mechanicId").value(mech))
                .andExpect(jsonPath("$.estimatedCost").value(3200));

        // musteri kendi randevusunda notu ve ucreti gorur
        mvc.perform(auth(get("/api/v1/appointments/" + appt), c.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.adminNote").value("Parça siparişi verildi"))
                .andExpect(jsonPath("$.mechanicName").value("Usta Test"));

        // ONAYLANDI artik duzenlenemez / silinemez
        mvc.perform(auth(delete("/api/v1/appointments/" + appt), admin)).andExpect(status().isConflict());

        setStatus(admin, appt, "{\"status\":\"DEVAM_EDIYOR\"}", 200);
        setStatus(admin, appt, "{\"status\":\"TAMAMLANDI\",\"estimatedCost\":3500}", 200);

        // son durum: hicbir gecise izin yok
        setStatus(admin, appt, "{\"status\":\"BEKLEMEDE\"}", 409);
        setStatus(admin, appt, "{\"status\":\"IPTAL\"}", 409);
        mvc.perform(auth(delete("/api/v1/appointments/" + appt), admin)).andExpect(status().isConflict());
        mvc.perform(auth(patch("/api/v1/appointments/" + appt + "/manage"), admin)
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isConflict());
    }

    @Test
    @DisplayName("iptal edilen randevu saati serbest birakir: ayni arac ayni saate yeniden randevu alabilir")
    void cancelledAppointmentFreesTheSlot() throws Exception {
        String admin = adminToken();
        createMechanic(admin, true);
        Account c = registerCustomer();
        long vehicle = createVehicle(c.token(), null);
        LocalDateTime when = slot(bookableDay(3), 10);

        long first = book(c.token(), vehicle, when);
        assertThat(bookRaw(c.token(), vehicle, when).getResponse().getStatus()).isEqualTo(409);   // cakisma

        setStatus(c.token(), first, "{\"status\":\"IPTAL\"}", 200);

        assertThat(bookRaw(c.token(), vehicle, when).getResponse().getStatus()).isEqualTo(201);   // artik alinabilir
    }

    @Test
    @DisplayName("usta: ayni saatte iki ise atanamaz; musait olmayan usta atanamaz; ustasiz is baslatilamaz")
    void mechanicRules() throws Exception {
        String admin = adminToken();
        long mech1 = createMechanic(admin, true);
        long mech2 = createMechanic(admin, true);
        long busy = createMechanic(admin, false);
        Account c = registerCustomer();
        long v1 = createVehicle(c.token(), null);
        long v2 = createVehicle(c.token(), null);
        LocalDateTime when = slot(bookableDay(3), 10);
        long a1 = book(c.token(), v1, when);
        long a2 = book(c.token(), v2, when);

        setStatus(admin, a1, body(Map.of("status", "ONAYLANDI", "mechanicId", mech1)), 200);

        // a2'ye ayni usta -> cakisma
        mvc.perform(auth(patch("/api/v1/appointments/" + a2 + "/manage"), admin).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("mechanicId", mech1)))).andExpect(status().isConflict());
        // musait olmayan usta
        mvc.perform(auth(patch("/api/v1/appointments/" + a2 + "/manage"), admin).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("mechanicId", busy)))).andExpect(status().isConflict());
        // ikinci usta olur
        mvc.perform(auth(patch("/api/v1/appointments/" + a2 + "/manage"), admin).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("mechanicId", mech2, "adminNote", "  ")))).andExpect(status().isOk())
                .andExpect(jsonPath("$.mechanicId").value(mech2))
                .andExpect(jsonPath("$.adminNote").doesNotExist());   // bos not null olur

        // ustasiz is baslatilamaz
        long v3 = createVehicle(c.token(), null);
        long a3 = book(c.token(), v3, slot(bookableDay(4), 14));
        setStatus(admin, a3, "{\"status\":\"ONAYLANDI\"}", 200);
        setStatus(admin, a3, "{\"status\":\"DEVAM_EDIYOR\"}", 409);
    }

    @Test
    @DisplayName("kapasite: musait usta sayisi kadar randevu; sonrasi 409; slot ekraninda DOLU gorunur")
    void capacityAndSlots() throws Exception {
        String admin = adminToken();
        createMechanic(admin, true);               // tek musait usta -> kapasite 1
        Account c = registerCustomer();
        long v1 = createVehicle(c.token(), null);
        long v2 = createVehicle(c.token(), null);
        LocalDate day = bookableDay(3);

        book(c.token(), v1, slot(day, 10));
        assertThat(bookRaw(c.token(), v2, slot(day, 10)).getResponse().getStatus()).isEqualTo(409);

        MvcResult slots = mvc.perform(auth(get("/api/v1/appointments/slots?date=" + day + "&vehicleId=" + v2), c.token()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.open").value(true)).andReturn();
        var arr = read(slots).get("slots");
        assertThat(arr.size()).isEqualTo(8);
        for (var s : arr) {
            if (s.get("time").asText().equals("10:00")) {
                assertThat(s.get("available").asBoolean()).isFalse();
                assertThat(s.get("reason").asText()).isEqualTo("DOLU");
            }
            if (s.get("time").asText().equals("09:00")) {
                assertThat(s.get("available").asBoolean()).isTrue();
            }
            assertThat(s.get("time").asText()).isNotEqualTo("12:00");   // ogle arasi yok
        }
    }

    @Test
    @DisplayName("politika: gecmis, pazar, ogle arasi, dilim disi ve cok uzak tarih 409; slot ekraninda pazar kapali")
    void bookingPolicyOverHttp() throws Exception {
        String admin = adminToken();
        createMechanic(admin, true);
        Account c = registerCustomer();
        long vehicle = createVehicle(c.token(), null);

        LocalDate sunday = LocalDate.now().plusDays(3);
        while (sunday.getDayOfWeek() != java.time.DayOfWeek.SUNDAY) {
            sunday = sunday.plusDays(1);
        }
        LocalDate day = bookableDay(3);

        assertThat(bookRaw(c.token(), vehicle, LocalDateTime.now().minusDays(1)).getResponse().getStatus()).isEqualTo(409);
        assertThat(bookRaw(c.token(), vehicle, sunday.atTime(10, 0)).getResponse().getStatus()).isEqualTo(409);
        assertThat(bookRaw(c.token(), vehicle, day.atTime(12, 0)).getResponse().getStatus()).isEqualTo(409);
        assertThat(bookRaw(c.token(), vehicle, day.atTime(10, 30)).getResponse().getStatus()).isEqualTo(409);
        assertThat(bookRaw(c.token(), vehicle, day.atTime(20, 0)).getResponse().getStatus()).isEqualTo(409);
        assertThat(bookRaw(c.token(), vehicle, bookableDay(120).atTime(10, 0)).getResponse().getStatus()).isEqualTo(409);

        mvc.perform(auth(get("/api/v1/appointments/slots?date=" + sunday), c.token()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.open").value(false)).andExpect(jsonPath("$.slots").isEmpty());
    }

    @Test
    @DisplayName("silme korumalari: aktif randevusu olan musteri/arac silinemez; musteri gecmisi olan araci silemez; tamamlaninca silinebilir")
    void deleteGuards() throws Exception {
        String admin = adminToken();
        long mech = createMechanic(admin, true);
        Account c = registerCustomer();
        long vehicle = createVehicle(c.token(), null);
        long appt = book(c.token(), vehicle, slot(bookableDay(3), 10));

        // musteri, servis gecmisi (randevusu) olan araci silemez
        mvc.perform(auth(delete("/api/v1/vehicles/" + vehicle), c.token())).andExpect(status().isConflict());
        // yonetici aktif randevusu olan araci / musteriyi silemez
        mvc.perform(auth(delete("/api/v1/vehicles/" + vehicle), admin)).andExpect(status().isConflict());
        mvc.perform(auth(delete("/api/v1/customers/" + c.customerId()), admin)).andExpect(status().isConflict());
        // devam eden isi olan usta silinemez
        setStatus(admin, appt, body(Map.of("status", "ONAYLANDI", "mechanicId", mech)), 200);
        setStatus(admin, appt, "{\"status\":\"DEVAM_EDIYOR\"}", 200);
        mvc.perform(auth(delete("/api/v1/mechanics/" + mech), admin)).andExpect(status().isConflict());

        // is tamamlaninca musteri (kullanici hesabiyla birlikte) silinebilir
        setStatus(admin, appt, "{\"status\":\"TAMAMLANDI\"}", 200);
        flushAndClear();
        mvc.perform(auth(delete("/api/v1/customers/" + c.customerId()), admin)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/v1/auth/me"), c.token())).andExpect(status().isUnauthorized());   // hesap da gitti
    }

    @Test
    @DisplayName("yonetici: BEKLEMEDE ve IPTAL randevu silebilir")
    void adminDeletesPendingAndCancelled() throws Exception {
        String admin = adminToken();
        createMechanic(admin, true);
        Account c = registerCustomer();
        long vehicle = createVehicle(c.token(), null);
        LocalDate day = bookableDay(3);
        long pending = book(c.token(), vehicle, slot(day, 10));
        long cancelled = book(c.token(), vehicle, slot(day, 11));
        setStatus(c.token(), cancelled, "{\"status\":\"IPTAL\"}", 200);

        mvc.perform(auth(delete("/api/v1/appointments/" + pending), admin)).andExpect(status().isNoContent());
        mvc.perform(auth(delete("/api/v1/appointments/" + cancelled), admin)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/v1/appointments/" + pending), admin)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("plaka: farkli yazimlar ayni arac sayilir (409); yonetici sahibi secmeden arac ekleyemez (400)")
    void plateNormalizationAndOwnerRequired() throws Exception {
        Account c = registerCustomer();
        String admin = adminToken();
        Map<String, Object> v = Map.of("plate", "34 zz 9999", "brand", "A", "model", "B", "modelYear", 2020, "mileage", 1);
        mvc.perform(auth(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/vehicles"), c.token())
                .contentType(MediaType.APPLICATION_JSON).content(body(v))).andExpect(status().isCreated())
                .andExpect(jsonPath("$.plate").value("34 ZZ 9999"));

        Map<String, Object> same = Map.of("plate", "34ZZ9999", "brand", "A", "model", "B", "modelYear", 2020, "mileage", 1);
        mvc.perform(auth(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/vehicles"), c.token())
                .contentType(MediaType.APPLICATION_JSON).content(body(same))).andExpect(status().isConflict());

        Map<String, Object> noOwner = Map.of("plate", "34 YY 1234", "brand", "A", "model", "B", "modelYear", 2020, "mileage", 1);
        mvc.perform(auth(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/vehicles"), admin)
                .contentType(MediaType.APPLICATION_JSON).content(body(noOwner))).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("istatistik: yonetici paneli sayilari, bugunun programi ve usta is yuku doner")
    void adminStats() throws Exception {
        String admin = adminToken();
        long mech = createMechanic(admin, true);
        Account c = registerCustomer();
        long vehicle = createVehicle(c.token(), null);
        long appt = book(c.token(), vehicle, slot(bookableDay(3), 10));

        MvcResult r = mvc.perform(auth(get("/api/v1/admin/stats"), admin)).andExpect(status().isOk()).andReturn();
        var n = read(r);
        assertThat(n.get("customers").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(n.get("vehicles").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(n.get("pendingApproval").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(n.get("appointmentsByStatus").get("BEKLEMEDE").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(n.get("appointmentsByStatus").has("IPTAL")).isTrue();              // 0 olanlar da gelir
        assertThat(n.get("mechanicLoad").isArray()).isTrue();
        assertThat(n.get("todaySchedule").isArray()).isTrue();

        setStatus(admin, appt, body(Map.of("status", "ONAYLANDI", "mechanicId", mech)), 200);
        var after = read(mvc.perform(auth(get("/api/v1/admin/stats"), admin)).andReturn());
        boolean found = false;
        for (var m : after.get("mechanicLoad")) {
            if (m.get("mechanicId").asLong() == mech) {
                assertThat(m.get("activeAppointments").asLong()).isEqualTo(1);
                found = true;
            }
        }
        assertThat(found).isTrue();
    }

    @Test
    @DisplayName("arama: yonetici randevuyu plaka/musteri adiyla arar; musteri aramasi yine kendi kapsaminda kalir")
    void searchIsScoped() throws Exception {
        String admin = adminToken();
        createMechanic(admin, true);
        Account a = registerCustomer();
        Account b = registerCustomer();
        long va = createVehicle(a.token(), null);
        createVehicle(b.token(), null);
        book(a.token(), va, slot(bookableDay(3), 10));

        String plate = read(mvc.perform(auth(get("/api/v1/vehicles/" + va), a.token())).andReturn()).get("plate").asText();
        MvcResult asAdmin = mvc.perform(auth(get("/api/v1/appointments").param("q", plate), admin))
                .andExpect(status().isOk()).andReturn();
        assertThat(read(asAdmin).get("totalElements").asLong()).isEqualTo(1);

        // "Test Musteri" adiyla ariyor: admin ikisini (a ve b) gorur, musteri yalnizca kendininkini
        MvcResult byName = mvc.perform(auth(get("/api/v1/vehicles").param("q", "Test Musteri").param("size", "100"), admin)).andReturn();
        assertThat(read(byName).get("totalElements").asLong()).isGreaterThanOrEqualTo(2);
        MvcResult own = mvc.perform(auth(get("/api/v1/vehicles").param("q", "Test Musteri").param("size", "100"), a.token())).andReturn();
        assertThat(read(own).get("totalElements").asLong()).isEqualTo(1);

        // joker karakter enjeksiyonu: % tum kayitlari eslestirmez
        MvcResult wildcard = mvc.perform(auth(get("/api/v1/vehicles").param("q", "%"), a.token())).andReturn();
        assertThat(read(wildcard).get("totalElements").asLong()).isEqualTo(0);
    }
}
