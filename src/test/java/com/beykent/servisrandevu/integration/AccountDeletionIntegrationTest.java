package com.beykent.servisrandevu.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * KVKK: kullanicinin kendi hesabini ve tum verisini silebilmesi + gizlilik sayfasi bilgisi.
 */
class AccountDeletionIntegrationTest extends AbstractIntegrationTest {

    private String pw(String p) throws Exception {
        return body(Map.of("password", p));
    }

    @Test
    @DisplayName("hesap silme: yanlis parola 409; dogru parola 204 -> hesap, musteri, arac ve gecmis gider; jeton gecersiz olur")
    void deleteOwnAccount() throws Exception {
        String admin = adminToken();
        createMechanic(admin, true);
        Account a = registerCustomer();
        long vehicle = createVehicle(a.token(), null);
        long appt = book(a.token(), vehicle, slot(bookableDay(3), 10));
        mvc.perform(auth(patch("/api/v1/appointments/" + appt + "/status"), a.token())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"IPTAL\"}")).andExpect(status().isOk());

        mvc.perform(auth(delete("/api/v1/auth/me"), a.token()).contentType(MediaType.APPLICATION_JSON).content(pw("Yanlis12345")))
                .andExpect(status().isConflict());
        mvc.perform(auth(get("/api/v1/auth/me"), a.token())).andExpect(status().isOk());      // hala var

        flushAndClear();
        mvc.perform(auth(delete("/api/v1/auth/me"), a.token()).contentType(MediaType.APPLICATION_JSON).content(pw(PASSWORD)))
                .andExpect(status().isNoContent());

        mvc.perform(auth(get("/api/v1/auth/me"), a.token())).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("email", a.email(), "password", PASSWORD)))).andExpect(status().isUnauthorized());
        mvc.perform(auth(get("/api/v1/customers/" + a.customerId()), admin)).andExpect(status().isNotFound());
        mvc.perform(auth(get("/api/v1/vehicles/" + vehicle), admin)).andExpect(status().isNotFound());
        mvc.perform(auth(get("/api/v1/appointments/" + appt), admin)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("aktif randevusu olan musteri hesabini silemez (409)")
    void cannotDeleteWithActiveAppointment() throws Exception {
        createMechanic(adminToken(), true);
        Account a = registerCustomer();
        long vehicle = createVehicle(a.token(), null);
        book(a.token(), vehicle, slot(bookableDay(3), 10));
        mvc.perform(auth(delete("/api/v1/auth/me"), a.token()).contentType(MediaType.APPLICATION_JSON).content(pw(PASSWORD)))
                .andExpect(status().isConflict());
        mvc.perform(auth(get("/api/v1/auth/me"), a.token())).andExpect(status().isOk());
    }

    @Test
    @DisplayName("yonetici hesabi bu yolla silinemez; parola alani zorunlu; anonim 401")
    void adminAndValidation() throws Exception {
        mvc.perform(auth(delete("/api/v1/auth/me"), adminToken()).contentType(MediaType.APPLICATION_JSON).content(pw(ADMIN_PASSWORD)))
                .andExpect(status().isConflict());
        mvc.perform(auth(delete("/api/v1/auth/me"), registerCustomer().token()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(delete("/api/v1/auth/me").contentType(MediaType.APPLICATION_JSON).content(pw("x"))).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("parola tahmini kilitlenir: calinmis jetonla hesap silme/parola degistirme uzerinden brute-force yapilamaz")
    void passwordGuessingIsThrottled() throws Exception {
        Account a = registerCustomer();
        for (int i = 0; i < 5; i++) {
            mvc.perform(auth(delete("/api/v1/auth/me"), a.token()).contentType(MediaType.APPLICATION_JSON).content(pw("Yanlis" + i + "abc")))
                    .andExpect(status().isConflict());
        }
        // 6. deneme: dogru parola olsa bile kilitli (ve parola degistirme yolu da ayni sayaci kullanir)
        mvc.perform(auth(delete("/api/v1/auth/me"), a.token()).contentType(MediaType.APPLICATION_JSON).content(pw(PASSWORD)))
                .andExpect(status().isTooManyRequests());
        mvc.perform(auth(post("/api/v1/auth/password"), a.token()).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("currentPassword", PASSWORD, "newPassword", "YeniSifre99")))).andExpect(status().isTooManyRequests());
    }

    @Test
    @DisplayName("gizlilik sayfasi icin isletme bilgisi anonim erisilebilir ve gizli deger icermez")
    void publicSiteInfo() throws Exception {
        mvc.perform(get("/api/v1/public/site")).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("AutoServis"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }
}