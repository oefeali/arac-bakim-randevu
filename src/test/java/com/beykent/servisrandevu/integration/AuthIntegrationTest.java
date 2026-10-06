package com.beykent.servisrandevu.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Kayit, giris, oturum, profil, parola ve anonim erisim davranislari.
 */
class AuthIntegrationTest extends AbstractIntegrationTest {

    private Map<String, Object> registerBody(String email, String password) {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("firstName", "Ayse");
        req.put("lastName", "Kaya");
        req.put("phone", "5551234567");
        req.put("email", email);
        req.put("password", password);
        return req;
    }

    private Map<String, String> loginBody(String email, String password) {
        return Map.of("email", email, "password", password);
    }

    // ---------------- kayit ----------------

    @Test
    @DisplayName("kayit: 201 doner, jeton verir, kullanici CUSTOMER rolunde ve parola ozeti sizmaz")
    void registerCreatesCustomerAndLogsIn() throws Exception {
        String email = uniqueEmail();
        MvcResult r = mvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body(registerBody(email, PASSWORD))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.customerId").isNumber())
                .andReturn();
        assertThat(text(r)).doesNotContain("passwordHash").doesNotContain(PASSWORD);

        String token = read(r).get("token").asText();
        mvc.perform(auth(get("/api/v1/auth/me"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.firstName").value("Ayse"));
    }

    @Test
    @DisplayName("kayit: e-posta buyuk/kucuk harf duyarsiz benzersizdir (409)")
    void registerDuplicateEmail() throws Exception {
        String email = uniqueEmail();
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(body(registerBody(email, PASSWORD)))).andExpect(status().isCreated());

        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(body(registerBody(email.toUpperCase(), PASSWORD))))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("kayit: zayif parola 400; reddedilen parola yanitta geri yansitilmaz")
    void registerWeakPassword() throws Exception {
        MvcResult r = mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(body(registerBody(uniqueEmail(), "12345678"))))   // harf yok
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[*].field", hasItem("password")))
                .andReturn();
        assertThat(text(r)).doesNotContain("12345678");

        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(body(registerBody(uniqueEmail(), "abc1"))))       // kisa
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("kayit: gecersiz e-posta/telefon 400")
    void registerInvalidFields() throws Exception {
        Map<String, Object> bad = registerBody("not-an-email", PASSWORD);
        bad.put("phone", "12");
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(body(bad)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[*].field", hasItem("email")))
                .andExpect(jsonPath("$.validationErrors[*].field", hasItem("phone")));
    }

    // ---------------- giris ----------------

    @Test
    @DisplayName("giris: dogru bilgi 200 + jeton; yonetici rolu doner")
    void loginSuccess() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body(loginBody(ADMIN_EMAIL, ADMIN_PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("ADMIN"))
                .andExpect(jsonPath("$.user.customerId").doesNotExist());
    }

    @Test
    @DisplayName("giris: yanlis parola ile var olmayan kullanici AYNI 401 mesajini verir (kullanici numaralandirma yok)")
    void loginDoesNotRevealUserExistence() throws Exception {
        Account acc = registerCustomer();

        MvcResult wrongPw = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body(loginBody(acc.email(), "YanlisSifre1"))))
                .andExpect(status().isUnauthorized())
                .andReturn();
        MvcResult unknown = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body(loginBody("yok-" + uniqueEmail(), "YanlisSifre1"))))
                .andExpect(status().isUnauthorized())
                .andReturn();

        assertThat(read(wrongPw).get("message").asText())
                .isEqualTo(read(unknown).get("message").asText())
                .contains("hatalı");
    }

    @Test
    @DisplayName("giris: 5 hatali denemeden sonra 429 + Retry-After; dogru parola bile kilitliyken reddedilir")
    void loginLockout() throws Exception {
        Account acc = registerCustomer();
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content(body(loginBody(acc.email(), "YanlisSifre" + i))))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body(loginBody(acc.email(), PASSWORD))))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    // ---------------- anonim erisim / gecersiz jeton ----------------

    @Test
    @DisplayName("anonim: korunan uc noktalar 401 + JSON hata govdesi")
    void anonymousIsRejected() throws Exception {
        for (String url : new String[]{"/api/v1/customers", "/api/v1/vehicles", "/api/v1/appointments",
                "/api/v1/mechanics", "/api/v1/admin/stats", "/api/v1/auth/me"}) {
            mvc.perform(get(url))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.status").value(401))
                    .andExpect(jsonPath("$.path").value(url));
        }
        mvc.perform(post("/api/v1/uploads")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("anonim: yazma denemeleri (POST/PUT/PATCH/DELETE) 401")
    void anonymousWritesRejected() throws Exception {
        mvc.perform(post("/api/v1/customers").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/v1/vehicles/1").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/v1/appointments/1/status").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/v1/customers/1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("anonim: acik alanlar (arayuz, Swagger, saglik) erisilebilir; H2 konsolu kapali")
    void publicAreas() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
        mvc.perform(get("/h2-console")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("uydurma / bozuk jeton 401")
    void forgedTokenRejected() throws Exception {
        mvc.perform(auth(get("/api/v1/auth/me"), "abc.def.ghi")).andExpect(status().isUnauthorized());
        mvc.perform(auth(get("/api/v1/auth/me"), "not-a-jwt")).andExpect(status().isUnauthorized());
        // "alg: none" saldirisi
        String none = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString("{\"alg\":\"none\"}".getBytes())
                + "." + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString("{\"sub\":\"1\",\"role\":\"ADMIN\"}".getBytes()) + ".";
        mvc.perform(auth(get("/api/v1/admin/stats"), none)).andExpect(status().isUnauthorized());
    }

    // ---------------- hesap durumu ----------------

    @Test
    @DisplayName("devre disi birakilan hesap: giris 403, mevcut jeton hemen 401")
    void disabledAccount() throws Exception {
        Account acc = registerCustomer();
        String admin = adminToken();

        mvc.perform(auth(patch("/api/v1/admin/users/" + acc.userId() + "/enabled"), admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));

        mvc.perform(auth(get("/api/v1/auth/me"), acc.token())).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body(loginBody(acc.email(), PASSWORD))))
                .andExpect(status().isForbidden());

        // tekrar etkinlestirilince calisir
        mvc.perform(auth(patch("/api/v1/admin/users/" + acc.userId() + "/enabled"), admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":true}"))
                .andExpect(status().isOk());
        mvc.perform(auth(get("/api/v1/auth/me"), acc.token())).andExpect(status().isOk());
    }

    @Test
    @DisplayName("yonetici kendi hesabini ve son yoneticiyi devre disi birakamaz")
    void cannotDisableSelfOrLastAdmin() throws Exception {
        String admin = adminToken();
        long adminId = read(mvc.perform(auth(get("/api/v1/auth/me"), admin)).andReturn()).get("id").asLong();
        mvc.perform(auth(patch("/api/v1/admin/users/" + adminId + "/enabled"), admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":false}"))
                .andExpect(status().isConflict());
    }

    // ---------------- profil / parola ----------------

    @Test
    @DisplayName("profil: musteri kendi ad/telefon/adresini gunceller; yonetici icin 409")
    void updateProfile() throws Exception {
        Account acc = registerCustomer();
        mvc.perform(auth(put("/api/v1/auth/me"), acc.token()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("firstName", "Yeni", "lastName", "Ad", "phone", "5559998877", "address", "Izmir"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Yeni"))
                .andExpect(jsonPath("$.address").value("Izmir"))
                .andExpect(jsonPath("$.email").value(acc.email()));   // e-posta degismez

        mvc.perform(auth(put("/api/v1/auth/me"), adminToken()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("firstName", "A", "lastName", "B", "phone", "5559998877"))))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("parola degistirme: yanlis mevcut parola 409; basarili degisimde eski parola gecersiz olur")
    void changePassword() throws Exception {
        Account acc = registerCustomer();

        mvc.perform(auth(post("/api/v1/auth/password"), acc.token()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("currentPassword", "Yanlis12345", "newPassword", "YeniSifre99"))))
                .andExpect(status().isConflict());

        mvc.perform(auth(post("/api/v1/auth/password"), acc.token()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("currentPassword", PASSWORD, "newPassword", "YeniSifre99"))))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body(loginBody(acc.email(), PASSWORD))))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body(loginBody(acc.email(), "YeniSifre99"))))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("hata yanitlari ic ayrinti sizdirmaz: bilinmeyen yol 404 JSON, gecersiz siralama 400")
    void errorsAreClean() throws Exception {
        String admin = adminToken();
        mvc.perform(auth(get("/api/v1/yok-boyle-bir-yol"), admin))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        MvcResult r = mvc.perform(auth(get("/api/v1/customers?sort=passwordHash,asc"), admin))
                .andExpect(status().isBadRequest()).andReturn();
        JsonNode n = read(r);
        assertThat(n.get("message").asText()).contains("sıralama");
        assertThat(text(r)).doesNotContain("Exception").doesNotContain("at com.");
        mvc.perform(auth(get("/api/v1/customers"), admin)).andExpect(jsonPath("$.content[*].passwordHash", not(hasItem("x"))));
    }
}
