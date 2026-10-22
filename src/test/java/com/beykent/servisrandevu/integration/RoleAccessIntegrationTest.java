package com.beykent.servisrandevu.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Rol ve sahiplik kurallari: yonetici vs musteri; bir musteri digerinin verisine erisemez.
 * (Projenin asil guvenlik gereksinimi: yonetici ve musteri ayni seyleri goremez.)
 */
class RoleAccessIntegrationTest extends AbstractIntegrationTest {

    // ---------------- yonetici alanlari musteriye kapali ----------------

    @Test
    @DisplayName("anonim: arayuzun kendi yazi tipi dosyalari girissiz yuklenir (giris ekrani da kullanir)")
    void fontsArePublic() throws Exception {
        mvc.perform(get("/fonts/archivo-latin-wght-normal.woff2")).andExpect(status().isOk());
        mvc.perform(get("/fonts/archivo-latin-ext-wght-normal.woff2")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("musteri: yonetici uc noktalari 403 (musteriler, ustalar, istatistik, kullanicilar)")
    void customerCannotUseAdminEndpoints() throws Exception {
        String token = registerCustomer().token();

        for (String url : new String[]{"/api/v1/customers", "/api/v1/customers/1", "/api/v1/customers/1/vehicles",
                "/api/v1/mechanics", "/api/v1/mechanics/available", "/api/v1/admin/stats", "/api/v1/admin/users"}) {
            mvc.perform(auth(get(url), token)).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403));
        }
        mvc.perform(auth(post("/api/v1/customers"), token).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("firstName", "A", "lastName", "B", "phone", "5551112233")))).andExpect(status().isForbidden());
        mvc.perform(auth(delete("/api/v1/customers/1"), token)).andExpect(status().isForbidden());
        mvc.perform(auth(post("/api/v1/mechanics"), token).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("firstName", "A", "lastName", "B")))).andExpect(status().isForbidden());
        mvc.perform(auth(patch("/api/v1/admin/users/1/enabled"), token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"enabled\":false}")).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("yonetici: tum yonetici uc noktalarina erisir")
    void adminCanUseAdminEndpoints() throws Exception {
        String admin = adminToken();
        for (String url : new String[]{"/api/v1/customers", "/api/v1/mechanics", "/api/v1/mechanics/available",
                "/api/v1/vehicles", "/api/v1/appointments", "/api/v1/admin/stats", "/api/v1/admin/users"}) {
            mvc.perform(auth(get(url), admin)).andExpect(status().isOk());
        }
    }

    // ---------------- musteri izolasyonu ----------------

    @Test
    @DisplayName("musteri: araclarda yalnizca kendininkini gorur; baskasinin araci 404 (GET/PUT/DELETE/gecmis)")
    void customersAreIsolatedOnVehicles() throws Exception {
        Account a = registerCustomer();
        Account b = registerCustomer();
        long vehicleOfB = createVehicle(b.token(), null);
        long vehicleOfA = createVehicle(a.token(), null);

        // A'nin listesi yalnizca A'nin araci
        MvcResult list = mvc.perform(auth(get("/api/v1/vehicles"), a.token())).andExpect(status().isOk()).andReturn();
        assertThat(read(list).get("totalElements").asLong()).isEqualTo(1);
        assertThat(read(list).get("content").get(0).get("id").asLong()).isEqualTo(vehicleOfA);

        // B'nin aracina A erisemez; varligi da sizdirilmaz (403 degil 404)
        mvc.perform(auth(get("/api/v1/vehicles/" + vehicleOfB), a.token())).andExpect(status().isNotFound());
        mvc.perform(auth(get("/api/v1/vehicles/" + vehicleOfB + "/appointments"), a.token())).andExpect(status().isNotFound());
        mvc.perform(auth(delete("/api/v1/vehicles/" + vehicleOfB), a.token())).andExpect(status().isNotFound());
        Map<String, Object> upd = new LinkedHashMap<>();
        upd.put("plate", uniquePlate());
        upd.put("brand", "X");
        upd.put("model", "Y");
        upd.put("modelYear", 2020);
        upd.put("mileage", 1);
        mvc.perform(auth(put("/api/v1/vehicles/" + vehicleOfB), a.token()).contentType(MediaType.APPLICATION_JSON)
                .content(body(upd))).andExpect(status().isNotFound());

        // B'nin aracina hala B erisebilir
        mvc.perform(auth(get("/api/v1/vehicles/" + vehicleOfB), b.token())).andExpect(status().isOk());
    }

    @Test
    @DisplayName("musteri: arac eklerken baskasinin customerId'sini gondersede arac kendisine kaydedilir")
    void customerCannotCreateVehicleForOthers() throws Exception {
        Account a = registerCustomer();
        Account b = registerCustomer();

        long id = createVehicle(a.token(), b.customerId());   // B'nin id'sini gonderiyor

        mvc.perform(auth(get("/api/v1/vehicles/" + id), a.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerId").value(a.customerId()));
        mvc.perform(auth(get("/api/v1/vehicles/" + id), b.token())).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("musteri: randevularda yalnizca kendininkini gorur; baskasinin randevusu 404")
    void customersAreIsolatedOnAppointments() throws Exception {
        String admin = adminToken();
        createMechanic(admin, true);
        Account a = registerCustomer();
        Account b = registerCustomer();
        long vehicleA = createVehicle(a.token(), null);
        long vehicleB = createVehicle(b.token(), null);
        LocalDate day = bookableDay(3);
        long apptA = book(a.token(), vehicleA, slot(day, 10));
        long apptB = book(b.token(), vehicleB, slot(day, 11));

        MvcResult list = mvc.perform(auth(get("/api/v1/appointments"), a.token())).andExpect(status().isOk()).andReturn();
        assertThat(read(list).get("totalElements").asLong()).isEqualTo(1);
        assertThat(read(list).get("content").get(0).get("id").asLong()).isEqualTo(apptA);

        mvc.perform(auth(get("/api/v1/appointments/" + apptB), a.token())).andExpect(status().isNotFound());
        mvc.perform(auth(patch("/api/v1/appointments/" + apptB + "/status"), a.token())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"IPTAL\"}")).andExpect(status().isNotFound());
        mvc.perform(auth(put("/api/v1/appointments/" + apptB), a.token()).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("vehicleId", vehicleB, "appointmentDate", slot(day, 14).toString(),
                        "serviceType", "ARIZA")))).andExpect(status().isNotFound());

        // B, A'nin aracina randevu alamaz
        MvcResult r = bookRaw(b.token(), vehicleA, slot(day, 15));
        assertThat(r.getResponse().getStatus()).isEqualTo(404);

        // yonetici ikisini de gorur
        MvcResult all = mvc.perform(auth(get("/api/v1/appointments"), admin)).andExpect(status().isOk()).andReturn();
        assertThat(read(all).get("totalElements").asLong()).isGreaterThanOrEqualTo(2);
    }

    // ---------------- musterinin yapamayacagi islemler ----------------

    @Test
    @DisplayName("musteri: onaylayamaz, usta/ucret ataayamaz, silemez (403); yalnizca iptal edebilir")
    void customerRestrictedActions() throws Exception {
        String admin = adminToken();
        long mech = createMechanic(admin, true);
        Account a = registerCustomer();
        long vehicle = createVehicle(a.token(), null);
        long appt = book(a.token(), vehicle, slot(bookableDay(3), 10));

        mvc.perform(auth(patch("/api/v1/appointments/" + appt + "/status"), a.token())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"ONAYLANDI\"}")).andExpect(status().isForbidden());
        mvc.perform(auth(patch("/api/v1/appointments/" + appt + "/manage"), a.token())
                .contentType(MediaType.APPLICATION_JSON).content("{\"mechanicId\":" + mech + "}")).andExpect(status().isForbidden());
        mvc.perform(auth(delete("/api/v1/appointments/" + appt), a.token())).andExpect(status().isForbidden());

        mvc.perform(auth(patch("/api/v1/appointments/" + appt + "/status"), a.token())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"IPTAL\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("IPTAL"));
    }

    @Test
    @DisplayName("musteri: randevu olustururken gonderdigi ucret ve usta yok sayilir")
    void customerCannotSetCostOrMechanic() throws Exception {
        String admin = adminToken();
        long mech = createMechanic(admin, true);
        Account a = registerCustomer();
        long vehicle = createVehicle(a.token(), null);

        Map<String, Object> req = new LinkedHashMap<>();
        req.put("vehicleId", vehicle);
        req.put("appointmentDate", slot(bookableDay(3), 10).toString());
        req.put("serviceType", "ARIZA");
        req.put("estimatedCost", 1);
        req.put("mechanicId", mech);
        mvc.perform(auth(post("/api/v1/appointments"), a.token()).contentType(MediaType.APPLICATION_JSON).content(body(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estimatedCost").doesNotExist())
                .andExpect(jsonPath("$.mechanicId").doesNotExist());
    }

    @Test
    @DisplayName("arac gorsel adresi: yalnizca /uploads ve /img yollari; dis adres ve enjeksiyon denemeleri 400")
    void vehicleImageUrlIsRestricted() throws Exception {
        String token = registerCustomer().token();
        for (String bad : new String[]{"https://evil.example/x.png", "javascript:alert(1)", "/uploads/x');background:url(//evil", "//evil.example/a.png"}) {
            Map<String, Object> v = new LinkedHashMap<>();
            v.put("plate", uniquePlate()); v.put("brand", "A"); v.put("model", "B"); v.put("modelYear", 2020); v.put("mileage", 1);
            v.put("imageUrl", bad);
            mvc.perform(auth(post("/api/v1/vehicles"), token).contentType(MediaType.APPLICATION_JSON).content(body(v)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.validationErrors[0].field").value("imageUrl"));
        }
        Map<String, Object> ok = new LinkedHashMap<>();
        ok.put("plate", uniquePlate()); ok.put("brand", "A"); ok.put("model", "B"); ok.put("modelYear", 2020); ok.put("mileage", 1);
        ok.put("imageUrl", "/uploads/abc123.png");
        mvc.perform(auth(post("/api/v1/vehicles"), token).contentType(MediaType.APPLICATION_JSON).content(body(ok)))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("sayfalama: ?size=100000 en fazla 100'e indirilir")
    void pageSizeIsCapped() throws Exception {
        MvcResult r = mvc.perform(auth(get("/api/v1/customers?size=100000"), adminToken()))
                .andExpect(status().isOk()).andReturn();
        assertThat(read(r).get("pageSize").asInt()).isLessThanOrEqualTo(100);
    }

    // ---------------- yukleme ----------------

    @Test
    @DisplayName("yukleme: giris gerekir; sahte Content-Type ile gonderilen resim olmayan dosya reddedilir")
    void uploadRules() throws Exception {
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};
        mvc.perform(multipart("/api/v1/uploads").file(new MockMultipartFile("file", "a.png", "image/png", png)))
                .andExpect(status().isUnauthorized());

        String token = registerCustomer().token();
        mvc.perform(auth(multipart("/api/v1/uploads").file(new MockMultipartFile("file", "a.png", "image/png", png)), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value(org.hamcrest.Matchers.startsWith("/uploads/")))
                .andExpect(jsonPath("$.url").value(org.hamcrest.Matchers.endsWith(".png")));

        // HTML icerigi "image/png" diye gonderiliyor (XSS denemesi)
        byte[] html = "<html><script>alert(1)</script></html>".getBytes();
        mvc.perform(auth(multipart("/api/v1/uploads").file(new MockMultipartFile("file", "x.png", "image/png", html)), token))
                .andExpect(status().isConflict());
    }
}
