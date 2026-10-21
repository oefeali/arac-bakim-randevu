package com.beykent.servisrandevu.integration;

import com.beykent.servisrandevu.entity.AppUser;
import com.beykent.servisrandevu.notification.MailEvent;
import com.beykent.servisrandevu.repository.AppUserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Parola kurtarma (analiz K5): yonetici gecici parolasi + zorunlu degistirme, e-posta ile tek kullanimlik jeton.
 * Hiz siniri sayaclari tum testlerde paylasildigi icin her test kendi sahte IP'sini kullanir.
 */
@RecordApplicationEvents
class PasswordRecoveryIntegrationTest extends AbstractIntegrationTest {

    private static final Pattern LINK = Pattern.compile("#parola-sifirla/([A-Za-z0-9_-]{43})");

    @Autowired ApplicationEvents events;
    @Autowired AppUserRepository users;

    private final String ip = "10.9." + (int) (Math.random() * 250) + "." + (int) (Math.random() * 250);

    private MockHttpServletRequestBuilder fromIp(MockHttpServletRequestBuilder b, String addr) {
        return b.with(r -> {
            r.setRemoteAddr(addr);
            return r;
        }).contentType(MediaType.APPLICATION_JSON);
    }

    private MvcResult forgot(String email, String addr) throws Exception {
        return mvc.perform(fromIp(post("/api/v1/auth/password/forgot"), addr).content(body(Map.of("email", email)))).andReturn();
    }

    private MvcResult reset(String token, String newPassword) throws Exception {
        return mvc.perform(fromIp(post("/api/v1/auth/password/reset"), ip)
                .content(body(Map.of("token", token, "newPassword", newPassword)))).andReturn();
    }

    private String tokenFromMail(String email) {
        List<MailEvent> mails = events.stream(MailEvent.class).filter(m -> email.equals(m.to())).toList();
        assertThat(mails).hasSize(1);
        Matcher m = LINK.matcher(mails.get(0).body());
        assertThat(m.find()).as("e-postada sifirlama baglantisi").isTrue();
        assertThat(mails.get(0).body()).startsWith("Merhaba").contains("http://localhost:8080/#parola-sifirla/");
        return m.group(1);
    }

    private String temporaryPassword(String admin, long userId) throws Exception {
        MvcResult r = mvc.perform(auth(post("/api/v1/admin/users/" + userId + "/temporary-password"), admin))
                .andExpect(status().isOk()).andReturn();
        return read(r).get("temporaryPassword").asText();
    }

    // ---------------- yonetici: gecici parola ----------------

    @Test
    @DisplayName("gecici parola bir kez doner, ozeti saklanir; eski parola gecersiz olur, yeni parolayla giris yapilir")
    void adminIssuesTemporaryPassword() throws Exception {
        Account acc = registerCustomer();
        String temp = temporaryPassword(adminToken(), acc.userId());

        assertThat(temp).hasSize(12);
        AppUser u = users.findById(acc.userId()).orElseThrow();
        assertThat(u.getPasswordHash()).doesNotContain(temp).startsWith("$2");
        assertThat(u.isMustChangePassword()).isTrue();

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("email", acc.email(), "password", PASSWORD)))).andExpect(status().isUnauthorized());
        String token = loginToken(acc.email(), temp);
        mvc.perform(auth(get("/api/v1/auth/me"), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(true));
    }

    @Test
    @DisplayName("gecici parolayla girilen hesap parolayi degistirene kadar diger API'leri kullanamaz (403)")
    void mustChangeBeforeUsingApi() throws Exception {
        Account acc = registerCustomer();
        String temp = temporaryPassword(adminToken(), acc.userId());
        String token = loginToken(acc.email(), temp);

        MvcResult blocked = getAs(token, "/api/v1/vehicles");
        assertThat(blocked.getResponse().getStatus()).isEqualTo(403);
        assertThat(read(blocked).get("message").asText()).contains("geçici parola");

        // gecici parola "mevcut parola" olarak girilir
        mvc.perform(auth(post("/api/v1/auth/password"), token).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("currentPassword", temp, "newPassword", "YeniSifre42"))))
                .andExpect(status().isNoContent());

        assertThat(getAs(token, "/api/v1/vehicles").getResponse().getStatus()).isEqualTo(200);
        mvc.perform(auth(get("/api/v1/auth/me"), token)).andExpect(jsonPath("$.mustChangePassword").value(false));
    }

    @Test
    @DisplayName("misafir ve yoneticinin kendi hesabi icin gecici parola uretilmez (409); musteri bu uca erisemez (403)")
    void temporaryPasswordGuards() throws Exception {
        String admin = adminToken();
        AppUser guest = users.save(AppUser.builder().email("misafir-" + UUID.randomUUID().toString().substring(0, 6) + "@misafir.invalid")
                .passwordHash("x").role(com.beykent.servisrandevu.enums.Role.CUSTOMER).enabled(true).guest(true).build());
        long adminId = read(getAs(admin, "/api/v1/auth/me")).get("id").asLong();
        Account acc = registerCustomer();

        assertThat(mvc.perform(auth(post("/api/v1/admin/users/" + guest.getId() + "/temporary-password"), admin))
                .andReturn().getResponse().getStatus()).isEqualTo(409);
        assertThat(mvc.perform(auth(post("/api/v1/admin/users/" + adminId + "/temporary-password"), admin))
                .andReturn().getResponse().getStatus()).isEqualTo(409);
        assertThat(mvc.perform(auth(post("/api/v1/admin/users/" + acc.userId() + "/temporary-password"), acc.token()))
                .andReturn().getResponse().getStatus()).isEqualTo(403);
        assertThat(mvc.perform(auth(post("/api/v1/admin/users/999999/temporary-password"), admin))
                .andReturn().getResponse().getStatus()).isEqualTo(404);
    }

    // ---------------- e-posta ile sifirlama ----------------

    @Test
    @DisplayName("unuttum: var olan ve olmayan hesap ayni yaniti alir; yalnizca var olana baglanti uretilir")
    void forgotDoesNotLeakAccounts() throws Exception {
        Account acc = registerCustomer();
        MvcResult known = forgot(acc.email(), ip);
        MvcResult unknown = forgot("yok-" + UUID.randomUUID() + "@example.com", ip);

        assertThat(known.getResponse().getStatus()).isEqualTo(202);
        assertThat(unknown.getResponse().getStatus()).isEqualTo(202);
        assertThat(text(known)).isEqualTo(text(unknown));
        assertThat(tokenFromMail(acc.email())).isNotBlank();
        assertThat(events.stream(MailEvent.class).count()).isEqualTo(1);
    }

    @Test
    @DisplayName("jeton yalnizca ozet olarak saklanir, tek kullanimliktir; yeni parolayla giris yapilir")
    void resetWithTokenOnce() throws Exception {
        Account acc = registerCustomer();
        forgot(acc.email().toUpperCase(), ip);
        String token = tokenFromMail(acc.email());

        AppUser u = users.findById(acc.userId()).orElseThrow();
        assertThat(u.getResetTokenHash()).isNotBlank().doesNotContain(token).hasSize(64);

        assertThat(reset(token, "YeniSifre42").getResponse().getStatus()).isEqualTo(204);
        loginToken(acc.email(), "YeniSifre42");
        assertThat(reset(token, "BaskaSifre42").getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    @DisplayName("suresi dolmus, yanlis veya zayif parolali sifirlama reddedilir (400)")
    void resetRejectsBadInput() throws Exception {
        Account acc = registerCustomer();
        forgot(acc.email(), ip);
        String token = tokenFromMail(acc.email());

        assertThat(reset(token, "kisa").getResponse().getStatus()).isEqualTo(400);
        assertThat(reset("A".repeat(43), "YeniSifre42").getResponse().getStatus()).isEqualTo(400);

        AppUser u = users.findById(acc.userId()).orElseThrow();
        u.setResetTokenExpiresAt(LocalDateTime.now().minusMinutes(1));
        users.saveAndFlush(u);
        assertThat(reset(token, "YeniSifre42").getResponse().getStatus()).isEqualTo(400);
        loginToken(acc.email(), PASSWORD); // eski parola degismedi
    }

    @Test
    @DisplayName("misafir hesabina sifirlama baglantisi uretilmez (yanit yine ayni)")
    void noResetForGuest() throws Exception {
        String email = "misafir-" + UUID.randomUUID().toString().substring(0, 6) + "@misafir.invalid";
        users.save(AppUser.builder().email(email).passwordHash("x")
                .role(com.beykent.servisrandevu.enums.Role.CUSTOMER).enabled(true).guest(true).build());
        assertThat(forgot(email, ip).getResponse().getStatus()).isEqualTo(202);
        assertThat(events.stream(MailEvent.class).count()).isZero();
    }

    @Test
    @DisplayName("ayni e-posta icin saatte 3'ten fazla istek 429")
    void forgotIsRateLimited() throws Exception {
        String email = "limit-" + UUID.randomUUID() + "@example.com";
        for (int i = 0; i < 3; i++) {
            assertThat(forgot(email, "10.8.0." + i).getResponse().getStatus()).isEqualTo(202);
        }
        assertThat(forgot(email, "10.8.0.9").getResponse().getStatus()).isEqualTo(429);
    }
}
