package com.beykent.servisrandevu.integration;

import com.beykent.servisrandevu.config.JwtProperties;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * SALDIRGAN GOZUYLE yazilmis guvenlik denetimi (docs/SECURITY_AUDIT.md).
 *
 * <p>Bu testler once DUZELTMELERDEN ONCE calistirildi; basarisiz olanlar belgedeki bulgulardir.
 * Simdi gerileme (regression) korumasidir.
 */
class SecurityAuditIntegrationTest extends AbstractIntegrationTest {

    @Autowired SecretKey jwtSecretKey;
    @Autowired JwtProperties jwtProps;

    private MockHttpServletRequestBuilder fromIp(MockHttpServletRequestBuilder b, String ip) {
        return b.with(r -> { r.setRemoteAddr(ip); return r; });
    }

    private String jwt(SecretKey key, String issuer, Instant exp, String sub, String role) {
        JwtClaimsSet.Builder c = JwtClaimsSet.builder().issuer(issuer).issuedAt(Instant.now().minusSeconds(3600)).expiresAt(exp);
        if (sub != null) c.subject(sub);
        if (role != null) c.claim("role", role);
        return new NimbusJwtEncoder(new ImmutableSecret<>(key))
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), c.build())).getTokenValue();
    }

    // =====================================================================
    //  1) Giris kilidi: istemci IP'sini degistirerek (X-Forwarded-For vb.) asilamamali
    // =====================================================================

    @Test
    @DisplayName("giris kilidi HESAP bazinda da vardir: her denemede farkli IP kullanmak kilidi asmaz")
    void loginLockoutHoldsWhenIpRotates() throws Exception {
        Account acc = registerCustomer();
        int firstLocked = -1;
        for (int i = 0; i < 40; i++) {
            MvcResult r = mvc.perform(fromIp(post("/api/v1/auth/login"), "10.9." + (i / 200) + "." + (i % 200))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body(Map.of("email", acc.email(), "password", "Yanlis" + i))))
                    .andReturn();
            if (r.getResponse().getStatus() == 429 && firstLocked < 0) firstLocked = i + 1;
        }
        assertThat(firstLocked).as("hesap kilidi devreye girmeli (en fazla 25. denemede)").isBetween(1, 25);

        // kilitliyken DOGRU parola bile (yeni bir IP'den) reddedilir
        mvc.perform(fromIp(post("/api/v1/auth/login"), "172.16.0.99").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("email", acc.email(), "password", PASSWORD))))
                .andExpect(status().isTooManyRequests());
    }

    // =====================================================================
    //  2) Hizmet reddi / kaynak tuketimi
    // =====================================================================

    @Test
    @DisplayName("asiri buyuk JSON govdesi 413 ile reddedilir (bellek/CPU tuketimi)")
    void oversizedJsonBodyIsRejected() throws Exception {
        String huge = "{\"email\":\"a@b.com\",\"password\":\"" + "x".repeat(400_000) + "\"}";
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(huge))
                .andExpect(status().isPayloadTooLarge());
    }

    @Test
    @DisplayName("cok derin ic ice JSON 400 verir (500 degil)")
    void deeplyNestedJsonIs400() throws Exception {
        String bomb = "[".repeat(5000) + "]".repeat(5000);
        MvcResult r = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(bomb)).andReturn();
        assertThat(r.getResponse().getStatus()).isBetween(400, 499);
    }

    @Test
    @DisplayName("devasa arama metni sunucuyu yormaz ve hata vermez")
    void hugeSearchQueryIsHarmless() throws Exception {
        String admin = adminToken();
        long t0 = System.nanoTime();
        mvc.perform(auth(get("/api/v1/customers").param("q", "a".repeat(20_000) + " " + "b".repeat(20_000)), admin))
                .andExpect(status().isOk());
        mvc.perform(auth(get("/api/v1/appointments").param("q", "%_".repeat(10_000)), admin)).andExpect(status().isOk());
        assertThat((System.nanoTime() - t0) / 1_000_000).as("ms").isLessThan(3000);
    }

    @Test
    @DisplayName("sayfalama kotuye kullanimi: devasa sayfa no, negatif ve sayi olmayan degerler 5xx uretmez")
    void paginationAbuse() throws Exception {
        String admin = adminToken();
        for (String q : new String[]{"?page=99999999", "?page=-1", "?size=-5", "?size=0", "?size=abc", "?page=abc",
                "?sort=id,desc,asc,xyz", "?size=100000&page=100000"}) {
            int s = mvc.perform(auth(get("/api/v1/customers" + q), admin)).andReturn().getResponse().getStatus();
            assertThat(s).as(q).isLessThan(500);
        }
    }

    @Test
    @DisplayName("siralama alanina SQL/ifade enjeksiyonu 400 verir")
    void sortInjection() throws Exception {
        String admin = adminToken();
        for (String sort : new String[]{"id;drop table customers", "(select 1)", "id) or (1=1", "customer.password", "version"}) {
            int s = mvc.perform(auth(get("/api/v1/vehicles").param("sort", sort), admin)).andReturn().getResponse().getStatus();
            assertThat(s).as(sort).isBetween(400, 499);
        }
    }

    // =====================================================================
    //  3) Hata yonetimi: dogru durum kodu, ic ayrinti sizdirma yok
    // =====================================================================

    @Test
    @DisplayName("yanlis Content-Type 415 verir (500 degil)")
    void wrongContentTypeIs415() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.TEXT_PLAIN).content("email=a&password=b"))
                .andExpect(status().isUnsupportedMediaType());
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_FORM_URLENCODED).content("email=a&password=b"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    @DisplayName("bozuk / uyumsuz istekler ic ayrinti (sinif adi, sorgu, yigin izi) sizdirmaz")
    void errorsDoNotLeakInternals() throws Exception {
        String admin = adminToken();
        List<MvcResult> results = List.of(
                mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{bozuk")).andReturn(),
                mvc.perform(auth(post("/api/v1/appointments"), admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vehicleId\":\"abc\",\"appointmentDate\":\"dun\",\"serviceType\":\"YOK\"}")).andReturn(),
                mvc.perform(auth(get("/api/v1/customers/not-a-number"), admin)).andReturn(),
                mvc.perform(auth(get("/api/v1/appointments").param("status", "XYZ"), admin)).andReturn(),
                mvc.perform(auth(get("/api/v1/appointments").param("date", "31-31-2026"), admin)).andReturn(),
                mvc.perform(auth(patch("/api/v1/appointments/999999/status"), admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IPTAL\"}")).andReturn());
        for (MvcResult r : results) {
            String b = text(r);
            assertThat(r.getResponse().getStatus()).isBetween(400, 499);
            assertThat(b).doesNotContain("Exception").doesNotContain("org.springframework").doesNotContain("hibernate")
                    .doesNotContain("java.").doesNotContain("select ").doesNotContain("\tat ");
        }
    }

    @Test
    @DisplayName("hicbir yanit parola ozeti ($2a$...) icermez")
    void noPasswordHashInAnyResponse() throws Exception {
        Account acc = registerCustomer();
        String admin = adminToken();
        for (String url : new String[]{"/api/v1/admin/users?size=100", "/api/v1/auth/me", "/api/v1/customers?size=100"}) {
            String b = text(mvc.perform(auth(get(url), url.contains("auth/me") ? acc.token() : admin)).andReturn());
            assertThat(b).as(url).doesNotContain("$2a$").doesNotContain("passwordHash").doesNotContain("password_hash");
        }
    }

    // =====================================================================
    //  4) Basliklar / tarayici tarafi savunmalar
    // =====================================================================

    @Test
    @DisplayName("guvenlik basliklari: CSP, Permissions-Policy, CORP, nosniff, frame deny")
    void securityHeaders() throws Exception {
        for (String url : new String[]{"/", "/api/v1/auth/me", "/actuator/health"}) {
            mvc.perform(get(url))
                    .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                    .andExpect(header().string("X-Frame-Options", "DENY"))
                    .andExpect(header().string("Content-Security-Policy", containsString("default-src 'self'")))
                    .andExpect(header().string("Permissions-Policy", containsString("camera=()")))
                    .andExpect(header().string("Cross-Origin-Resource-Policy", "same-origin"))
                    // TLS ters vekilde sonlanir (Render...): istek sunucuya HTTP gorunse bile HSTS gonderilir
                    .andExpect(header().string("Strict-Transport-Security", containsString("max-age=31536000")));
        }
    }

    @Test
    @DisplayName("jeton adres cubugundan (?access_token=) KABUL EDILMEZ (log/Referer sizintisi)")
    void tokenInUrlIsIgnored() throws Exception {
        String token = registerCustomer().token();
        mvc.perform(get("/api/v1/auth/me").param("access_token", token)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/password").param("access_token", token)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("CORS: yabanci origin'e izin verilmez")
    void corsIsClosed() throws Exception {
        MvcResult pre = mvc.perform(options("/api/v1/customers").header("Origin", "https://evil.example")
                .header("Access-Control-Request-Method", "GET")).andReturn();
        assertThat(pre.getResponse().getHeader("Access-Control-Allow-Origin")).isNull();
        MvcResult get = mvc.perform(auth(get("/api/v1/auth/me"), registerCustomer().token()).header("Origin", "https://evil.example")).andReturn();
        assertThat(get.getResponse().getHeader("Access-Control-Allow-Origin")).isNull();
    }

    @Test
    @DisplayName("actuator: yalnizca /health acik; env/beans/heapdump/loggers kapali")
    void actuatorIsLockedDown() throws Exception {
        String admin = adminToken();
        for (String ep : new String[]{"env", "beans", "heapdump", "loggers", "mappings", "configprops", "threaddump"}) {
            mvc.perform(get("/actuator/" + ep)).andExpect(status().isUnauthorized());
            int s = mvc.perform(auth(get("/actuator/" + ep), admin)).andReturn().getResponse().getStatus();
            assertThat(s).as(ep).isIn(403, 404);
        }
        MvcResult h = mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andReturn();
        assertThat(text(h)).doesNotContain("diskSpace").doesNotContain("db");
    }

    @Test
    @DisplayName("yukleme klasorunden disari cikis (path traversal) denemeleri dosya sizdirmaz")
    void uploadPathTraversal() throws Exception {
        for (String p : new String[]{"/uploads/..%2f..%2fpom.xml", "/uploads/../pom.xml", "/uploads/%2e%2e/%2e%2e/pom.xml",
                "/uploads/..\\..\\pom.xml", "/uploads/%252e%252e/pom.xml", "/img/../../application.properties"}) {
            MvcResult r = mvc.perform(get(p)).andReturn();
            assertThat(r.getResponse().getStatus()).as(p).isNotEqualTo(200);
            assertThat(r.getResponse().getContentAsString()).as(p).doesNotContain("<project").doesNotContain("spring.datasource");
        }
    }

    // =====================================================================
    //  5) Jeton sahteciligi / yetki yukseltme
    // =====================================================================

    @Test
    @DisplayName("sahte jetonlar: yanlis anahtar, suresi dolmus, yanlis yayinlayan, bos sub, olmayan kullanici -> 401")
    void forgedTokens() throws Exception {
        Account acc = registerCustomer();
        SecretKey evilKey = new SecretKeySpec("0123456789-0123456789-0123456789-xx".getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        Instant future = Instant.now().plusSeconds(3600);
        Map<String, String> tokens = new LinkedHashMap<>();
        tokens.put("yanlis anahtar + ADMIN", jwt(evilKey, jwtProps.issuer(), future, String.valueOf(acc.userId()), "ADMIN"));
        tokens.put("suresi dolmus", jwt(jwtSecretKey, jwtProps.issuer(), Instant.now().minusSeconds(60), String.valueOf(acc.userId()), "CUSTOMER"));
        tokens.put("yanlis yayinlayan", jwt(jwtSecretKey, "baska-uygulama", future, String.valueOf(acc.userId()), "CUSTOMER"));
        tokens.put("sub yok", jwt(jwtSecretKey, jwtProps.issuer(), future, null, "ADMIN"));
        tokens.put("sub sayi degil", jwt(jwtSecretKey, jwtProps.issuer(), future, "admin", "ADMIN"));
        tokens.put("olmayan kullanici", jwt(jwtSecretKey, jwtProps.issuer(), future, "9999999", "ADMIN"));
        tokens.put("sub negatif", jwt(jwtSecretKey, jwtProps.issuer(), future, "-1", "ADMIN"));
        for (var e : tokens.entrySet()) {
            mvc.perform(auth(get("/api/v1/admin/stats"), e.getValue())).andExpect(status().isUnauthorized());
        }
    }

    @Test
    @DisplayName("gecerli imzali jetonda rol iddiasi ADMIN olsa bile ROL VERITABANINDAN okunur (yetki yukseltme yok)")
    void roleClaimIsNotTrusted() throws Exception {
        Account acc = registerCustomer();
        String escalated = jwt(jwtSecretKey, jwtProps.issuer(), Instant.now().plusSeconds(3600), String.valueOf(acc.userId()), "ADMIN");
        mvc.perform(auth(get("/api/v1/admin/stats"), escalated)).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/v1/customers"), escalated)).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/v1/auth/me"), escalated)).andExpect(status().isOk()).andExpect(jsonPath("$.role").value("CUSTOMER"));
    }

    @Test
    @DisplayName("toplu atama (mass assignment): kayitta role/enabled/id/customerId gonderilse de yok sayilir")
    void massAssignmentOnRegister() throws Exception {
        String email = uniqueEmail();
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("firstName", "Mal"); req.put("lastName", "Lory"); req.put("phone", "5551234567");
        req.put("email", email); req.put("password", PASSWORD);
        req.put("role", "ADMIN"); req.put("enabled", false); req.put("id", 1); req.put("customerId", 1); req.put("passwordHash", "x");
        MvcResult r = mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(body(req)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.user.role").value("CUSTOMER")).andReturn();
        String token = read(r).get("token").asText();
        long myCustomer = read(r).get("user").get("customerId").asLong();
        assertThat(myCustomer).isNotEqualTo(1L);
        mvc.perform(auth(get("/api/v1/admin/stats"), token)).andExpect(status().isForbidden());
    }

    // =====================================================================
    //  6) IDOR taramasi: A musterisi, B musterisinin HER kaynagina erismeyi dener
    // =====================================================================

    @Test
    @DisplayName("IDOR taramasi: baskasinin arac/randevusu uzerindeki HICBIR istek 2xx donmez")
    void idorSweep() throws Exception {
        String admin = adminToken();
        createMechanic(admin, true);
        Account a = registerCustomer();
        Account b = registerCustomer();
        long vehB = createVehicle(b.token(), null);
        long apptB = book(b.token(), vehB, slot(bookableDay(3), 10));

        String vehBody = body(Map.of("plate", uniquePlate(), "brand", "X", "model", "Y", "modelYear", 2020, "mileage", 1, "customerId", b.customerId()));
        String apptBody = body(Map.of("vehicleId", vehB, "appointmentDate", slot(bookableDay(3), 14).toString(), "serviceType", "ARIZA"));
        Object[][] attacks = {
                {get("/api/v1/vehicles/" + vehB), null},
                {get("/api/v1/vehicles/" + vehB + "/appointments"), null},
                {put("/api/v1/vehicles/" + vehB), vehBody},
                {delete("/api/v1/vehicles/" + vehB), null},
                {get("/api/v1/appointments/" + apptB), null},
                {put("/api/v1/appointments/" + apptB), apptBody},
                {patch("/api/v1/appointments/" + apptB + "/status"), "{\"status\":\"IPTAL\"}"},
                {patch("/api/v1/appointments/" + apptB + "/manage"), "{\"estimatedCost\":1}"},
                {delete("/api/v1/appointments/" + apptB), null},
                {get("/api/v1/appointments/slots").param("date", bookableDay(3).toString()).param("vehicleId", String.valueOf(vehB)), null},
                {get("/api/v1/customers/" + b.customerId()), null},
                {get("/api/v1/customers/" + b.customerId() + "/vehicles"), null},
                {delete("/api/v1/customers/" + b.customerId()), null},
                {patch("/api/v1/admin/users/" + b.userId() + "/enabled"), "{\"enabled\":false}"},
        };
        for (Object[] atk : attacks) {
            MockHttpServletRequestBuilder req = auth((MockHttpServletRequestBuilder) atk[0], a.token());
            if (atk[1] != null) req.contentType(MediaType.APPLICATION_JSON).content((String) atk[1]);
            MvcResult r = mvc.perform(req).andReturn();
            assertThat(r.getResponse().getStatus()).as(req.toString()).isIn(403, 404);
        }
        // B'nin verisi bozulmadi
        mvc.perform(auth(get("/api/v1/appointments/" + apptB), b.token())).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BEKLEMEDE"));
        mvc.perform(auth(get("/api/v1/auth/me"), b.token())).andExpect(status().isOk());
    }

    // =====================================================================
    //  7) Saklanan XSS: kotu niyetli metin API'de oldugu gibi, ama guvenli basliklarla doner
    // =====================================================================

    @Test
    @DisplayName("saldiri metni (XSS) JSON olarak, nosniff ve application/json ile doner; HTML olarak yorumlanamaz")
    void storedXssIsServedAsInertJson() throws Exception {
        String payload = "<img src=x onerror=alert(1)>\"'><b>";
        Account acc = registerCustomer();
        mvc.perform(auth(put("/api/v1/auth/me"), acc.token()).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("firstName", payload, "lastName", "X", "phone", "5551112233", "address", payload)))).andExpect(status().isOk());
        MvcResult r = mvc.perform(auth(get("/api/v1/auth/me"), acc.token())).andExpect(status().isOk()).andReturn();
        assertThat(r.getResponse().getContentType()).startsWith("application/json");
        assertThat(r.getResponse().getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
    }
}
