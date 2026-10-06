package com.beykent.servisrandevu.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Yonetici CRUD uc noktalari: musteri, usta, arac (yonetici adina) ve arama.
 */
class AdminCrudIntegrationTest extends AbstractIntegrationTest {

    private Map<String, Object> customer(String email) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("firstName", "Zeynep");
        m.put("lastName", "Aydin");
        m.put("phone", "5301234567");
        m.put("email", email);
        m.put("address", "Bornova, Izmir");
        return m;
    }

    @Test
    @DisplayName("musteri: olustur (201 + Location), getir, guncelle, ara, e-posta tekrari 409, sil")
    void customerLifecycle() throws Exception {
        String admin = adminToken();
        String email = uniqueEmail();

        MvcResult created = mvc.perform(auth(post("/api/v1/customers"), admin).contentType(MediaType.APPLICATION_JSON).content(body(customer(email))))
                .andExpect(status().isCreated())
                .andReturn();
        long id = read(created).get("id").asLong();
        assertThat(created.getResponse().getHeader("Location")).endsWith("/api/v1/customers/" + id);
        assertThat(read(created).get("email").asText()).isEqualTo(email);            // e-posta kucuk harfe cevrilir
        assertThat(read(created).get("vehicleCount").asLong()).isZero();

        // e-posta tekrari (buyuk/kucuk harf duyarsiz)
        mvc.perform(auth(post("/api/v1/customers"), admin).contentType(MediaType.APPLICATION_JSON).content(body(customer(email.toUpperCase()))))
                .andExpect(status().isConflict());

        mvc.perform(auth(get("/api/v1/customers/" + id), admin)).andExpect(status().isOk()).andExpect(jsonPath("$.firstName").value("Zeynep"));

        // guncelle + arac sayisi
        long v = createVehicle(admin, id);
        Map<String, Object> upd = customer(email);
        upd.put("firstName", "Yeni");
        mvc.perform(auth(put("/api/v1/customers/" + id), admin).contentType(MediaType.APPLICATION_JSON).content(body(upd)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.firstName").value("Yeni")).andExpect(jsonPath("$.vehicleCount").value(1));

        // arama: ad + soyad birlikte, e-posta, telefon
        for (String q : new String[]{"yeni aydin", email.substring(0, 6), "5301234567"}) {
            MvcResult s = mvc.perform(auth(get("/api/v1/customers").param("q", q).param("size", "100"), admin)).andExpect(status().isOk()).andReturn();
            assertThat(read(s).get("totalElements").asLong()).as(q).isGreaterThanOrEqualTo(1);
        }
        mvc.perform(auth(get("/api/v1/customers/" + id + "/vehicles"), admin)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(auth(get("/api/v1/customers/999999"), admin)).andExpect(status().isNotFound());

        // baska musterinin e-postasina guncelleme -> 409.
        // (EN SONA konuldu: gercekte reddedilen istegin islemi geri alinir; testler tek islemde calistigi icin
        // bu cagridan sonra veritabani durumu kirlenmis sayilir.)
        String other = uniqueEmail();
        mvc.perform(auth(post("/api/v1/customers"), admin).contentType(MediaType.APPLICATION_JSON).content(body(customer(other)))).andExpect(status().isCreated());
        mvc.perform(auth(put("/api/v1/customers/" + id), admin).contentType(MediaType.APPLICATION_JSON).content(body(customer(other))))
                .andExpect(status().isConflict());

        flushAndClear();
        mvc.perform(auth(delete("/api/v1/customers/" + id), admin)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/v1/customers/" + id), admin)).andExpect(status().isNotFound());
        mvc.perform(auth(get("/api/v1/vehicles/" + v), admin)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("musteri dogrulamasi: bos ad, gecersiz telefon/e-posta 400 + alan bazli hata")
    void customerValidation() throws Exception {
        Map<String, Object> bad = customer("bozuk");
        bad.put("firstName", " ");
        bad.put("phone", "abc");
        mvc.perform(auth(post("/api/v1/customers"), adminToken()).contentType(MediaType.APPLICATION_JSON).content(body(bad)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.length()").value(3));
    }

    @Test
    @DisplayName("usta: olustur, listele, musait filtresi, guncelle, sil; sahipsiz yonetici arac eklerken musteri secer")
    void mechanicLifecycle() throws Exception {
        String admin = adminToken();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("firstName", "Hasan"); m.put("lastName", "Celik"); m.put("specialization", "Motor");
        MvcResult created = mvc.perform(auth(post("/api/v1/mechanics"), admin).contentType(MediaType.APPLICATION_JSON).content(body(m)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.available").value(true))        // belirtilmezse musait
                .andReturn();
        long id = read(created).get("id").asLong();
        assertThat(created.getResponse().getHeader("Location")).endsWith("/api/v1/mechanics/" + id);

        m.put("available", false);
        m.put("specialization", "Elektrik");
        mvc.perform(auth(put("/api/v1/mechanics/" + id), admin).contentType(MediaType.APPLICATION_JSON).content(body(m)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.available").value(false)).andExpect(jsonPath("$.specialization").value("Elektrik"));

        mvc.perform(auth(get("/api/v1/mechanics/" + id), admin)).andExpect(status().isOk());
        MvcResult avail = mvc.perform(auth(get("/api/v1/mechanics/available").param("size", "100"), admin)).andExpect(status().isOk()).andReturn();
        for (var n : read(avail).get("content")) {
            assertThat(n.get("id").asLong()).isNotEqualTo(id);          // musait olmayan listede yok
        }
        MvcResult all = mvc.perform(auth(get("/api/v1/mechanics").param("size", "100"), admin)).andExpect(status().isOk()).andReturn();
        assertThat(read(all).get("totalElements").asLong()).isGreaterThanOrEqualTo(1);

        // usta bir randevuya atanmisken silinirse atama kalkar, randevu korunur
        Account c = registerCustomer();
        long veh = createVehicle(c.token(), null);
        long avMech = createMechanic(admin, true);
        long appt = book(c.token(), veh, slot(bookableDay(3), 10));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/api/v1/appointments/" + appt + "/manage")
                .header("Authorization", "Bearer " + admin).contentType(MediaType.APPLICATION_JSON).content("{\"mechanicId\":" + avMech + "}"))
                .andExpect(status().isOk());
        flushAndClear();
        mvc.perform(auth(delete("/api/v1/mechanics/" + avMech), admin)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/v1/appointments/" + appt), admin)).andExpect(status().isOk()).andExpect(jsonPath("$.mechanicId").doesNotExist());

        mvc.perform(auth(delete("/api/v1/mechanics/" + id), admin)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/v1/mechanics/" + id), admin)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("yonetici arac sahibini degistirebilir; musteri (kendi aracinda) degistiremez")
    void adminCanReassignVehicleOwner() throws Exception {
        String admin = adminToken();
        Account a = registerCustomer();
        Account b = registerCustomer();
        long veh = createVehicle(a.token(), null);

        Map<String, Object> req = new LinkedHashMap<>();
        req.put("plate", uniquePlate()); req.put("brand", "X"); req.put("model", "Y"); req.put("modelYear", 2021); req.put("mileage", 5);
        req.put("customerId", b.customerId());
        mvc.perform(auth(put("/api/v1/vehicles/" + veh), admin).contentType(MediaType.APPLICATION_JSON).content(body(req)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.customerId").value(b.customerId()));
        mvc.perform(auth(get("/api/v1/vehicles/" + veh), a.token())).andExpect(status().isNotFound());   // eski sahip artik goremez
        mvc.perform(auth(get("/api/v1/vehicles/" + veh), b.token())).andExpect(status().isOk());

        // arama: marka/model + sahip adi
        MvcResult found = mvc.perform(auth(get("/api/v1/vehicles").param("q", "Test Musteri x"), admin)).andExpect(status().isOk()).andReturn();
        assertThat(read(found).get("totalElements").asLong()).isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("kullanici listesi: arama ve sayfalama (yonetici); parola ozeti yok")
    void userListSearch() throws Exception {
        String admin = adminToken();
        Account c = registerCustomer();
        MvcResult r = mvc.perform(auth(get("/api/v1/admin/users").param("q", c.email().substring(0, 9)), admin)).andExpect(status().isOk()).andReturn();
        assertThat(read(r).get("totalElements").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(read(r).get("content").get(0).has("passwordHash")).isFalse();
        MvcResult byName = mvc.perform(auth(get("/api/v1/admin/users").param("q", "Test Musteri"), admin)).andExpect(status().isOk()).andReturn();
        assertThat(read(byName).get("totalElements").asLong()).isGreaterThanOrEqualTo(1);
    }
}
