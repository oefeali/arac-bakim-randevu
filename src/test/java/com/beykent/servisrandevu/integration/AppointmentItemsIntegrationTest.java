package com.beykent.servisrandevu.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Paket D: is kalemleri ve musterinin ek is onayi. Nihai ucret = onayli kalemlerin toplami (BigDecimal).
 * Sahiplik (404), rol (403) ve sonuclanmis randevu (409) kurallari.
 */
class AppointmentItemsIntegrationTest extends AbstractIntegrationTest {

    private record Booking(Account owner, long id) {
    }

    private int hour = 9;

    /** Her cagrida ayri saat: testte usta yok, kapasite 1. */
    private Booking booking() throws Exception {
        Account a = registerCustomer();
        return new Booking(a, book(a.token(), createVehicle(a.token(), null), slot(bookableDay(3), hour++)));
    }

    private MvcResult addItem(String token, long apptId, String kind, String description, Object amount, boolean extra) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("kind", kind);
        req.put("description", description);
        req.put("amount", amount);
        req.put("requiresApproval", extra);
        return mvc.perform(auth(post("/api/v1/appointments/" + apptId + "/items"), token)
                .contentType(MediaType.APPLICATION_JSON).content(body(req))).andReturn();
    }

    private long addOk(String admin, long apptId, String kind, String amount, boolean extra) throws Exception {
        MvcResult r = addItem(admin, apptId, kind, "Kalem " + amount, amount, extra);
        assertThat(r.getResponse().getStatus()).as(text(r)).isEqualTo(201);
        return read(r).get("id").asLong();
    }

    private MvcResult decide(String token, long apptId, long itemId, boolean approved) throws Exception {
        return mvc.perform(auth(patch("/api/v1/appointments/" + apptId + "/items/" + itemId + "/decision"), token)
                .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("approved", approved)))).andReturn();
    }

    private int status(String token, long apptId, Map<String, Object> req) throws Exception {
        return mvc.perform(auth(patch("/api/v1/appointments/" + apptId + "/status"), token)
                .contentType(MediaType.APPLICATION_JSON).content(body(req))).andReturn().getResponse().getStatus();
    }

    @Test
    @DisplayName("yonetici kalem ekler; onayli toplam nihai ucrettir, ek is onay bekler (kurus hassasiyetinde)")
    void totals() throws Exception {
        String admin = adminToken();
        Booking b = booking();
        addOk(admin, b.id(), "ISCILIK", "1500.50", false);
        addOk(admin, b.id(), "PARCA", "999.99", false);
        long extra = addOk(admin, b.id(), "PARCA", "450", true);

        JsonNode items = read(getAs(b.owner().token(), "/api/v1/appointments/" + b.id() + "/items"));
        assertThat(items.get("items")).hasSize(3);
        assertThat(items.get("approvedTotal").decimalValue()).isEqualByComparingTo("2500.49");
        assertThat(items.get("pendingTotal").decimalValue()).isEqualByComparingTo("450");
        JsonNode pending = items.get("items").get(2);
        assertThat(pending.get("id").asLong()).isEqualTo(extra);
        assertThat(pending.get("status").asText()).isEqualTo("ONAY_BEKLIYOR");

        flushAndClear();
        JsonNode appt = read(getAs(b.owner().token(), "/api/v1/appointments/" + b.id()));
        assertThat(appt.get("finalCost").decimalValue()).isEqualByComparingTo("2500.49");
        assertThat(appt.get("pendingItemCount").asInt()).isEqualTo(1);
        JsonNode listed = read(getAs(admin, "/api/v1/appointments?size=100")).get("content");
        for (JsonNode a : listed) {
            if (a.get("id").asLong() == b.id()) assertThat(a.get("finalCost").decimalValue()).isEqualByComparingTo("2500.49");
        }
    }

    @Test
    @DisplayName("kalemi olmayan randevuda nihai ucret yok (null)")
    void noItemsNoFinalCost() throws Exception {
        Booking b = booking();
        JsonNode appt = read(getAs(b.owner().token(), "/api/v1/appointments/" + b.id()));
        assertThat(appt.get("finalCost").isNull()).isTrue();
        assertThat(appt.get("pendingItemCount").asInt()).isZero();
    }

    @Test
    @DisplayName("musteri ek isi onaylar ya da reddeder; karar bir kez verilir")
    void customerDecides() throws Exception {
        String admin = adminToken();
        Booking b = booking();
        addOk(admin, b.id(), "ISCILIK", "1000", false);
        long yes = addOk(admin, b.id(), "PARCA", "300", true);
        long no = addOk(admin, b.id(), "PARCA", "700", true);

        MvcResult ok = decide(b.owner().token(), b.id(), yes, true);
        assertThat(ok.getResponse().getStatus()).isEqualTo(200);
        assertThat(read(ok).get("status").asText()).isEqualTo("ONAYLANDI");
        assertThat(read(decide(b.owner().token(), b.id(), no, false)).get("status").asText()).isEqualTo("REDDEDILDI");
        assertThat(decide(b.owner().token(), b.id(), yes, false).getResponse().getStatus()).as("ikinci karar").isEqualTo(409);

        JsonNode items = read(getAs(b.owner().token(), "/api/v1/appointments/" + b.id() + "/items"));
        assertThat(items.get("approvedTotal").decimalValue()).isEqualByComparingTo("1300");
        assertThat(items.get("pendingTotal").decimalValue()).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("guvenlik: musteri kalem ekleyemez/silemez (403), baskasinin randevusu 404, yonetici musteri adina karar veremez (403), oturumsuz 401")
    void accessRules() throws Exception {
        String admin = adminToken();
        Booking b = booking();
        long item = addOk(admin, b.id(), "PARCA", "100", true);
        String owner = b.owner().token();
        String stranger = registerCustomer().token();

        assertThat(addItem(owner, b.id(), "PARCA", "Kendi kalemim", "1", false).getResponse().getStatus()).isEqualTo(403);
        assertThat(mvc.perform(auth(delete("/api/v1/appointments/" + b.id() + "/items/" + item), owner)).andReturn()
                .getResponse().getStatus()).isEqualTo(403);
        assertThat(getAs(stranger, "/api/v1/appointments/" + b.id() + "/items").getResponse().getStatus()).isEqualTo(404);
        assertThat(decide(stranger, b.id(), item, true).getResponse().getStatus()).isEqualTo(404);
        assertThat(decide(admin, b.id(), item, true).getResponse().getStatus()).isEqualTo(403);
        assertThat(mvc.perform(get("/api/v1/appointments/" + b.id() + "/items")).andReturn().getResponse().getStatus()).isEqualTo(401);

        // baska randevunun kalemi bu randevu yolundan karara acilmaz
        Booking other = booking();
        assertThat(decide(other.owner().token(), other.id(), item, true).getResponse().getStatus()).isEqualTo(404);
    }

    @Test
    @DisplayName("dogrulama: tutar > 0 ve en fazla 2 ondalik, aciklama zorunlu, tur gecerli")
    void validation() throws Exception {
        String admin = adminToken();
        long id = booking().id();
        assertThat(addItem(admin, id, "PARCA", "Bedava", "0", false).getResponse().getStatus()).isEqualTo(400);
        assertThat(addItem(admin, id, "PARCA", "Kusurat", "1.234", false).getResponse().getStatus()).isEqualTo(400);
        assertThat(addItem(admin, id, "PARCA", " ", "10", false).getResponse().getStatus()).isEqualTo(400);
        assertThat(addItem(admin, id, "HEDIYE", "Tur yok", "10", false).getResponse().getStatus()).isEqualTo(400);
        assertThat(addItem(admin, 999_999, "PARCA", "Randevu yok", "10", false).getResponse().getStatus()).isEqualTo(404);
    }

    @Test
    @DisplayName("onay bekleyen kalem varken is tamamlanamaz; tamamlanan randevuda kalem degismez (409)")
    void completionRules() throws Exception {
        String admin = adminToken();
        long mech = createMechanic(admin, true);
        Booking b = booking();
        long done = addOk(admin, b.id(), "ISCILIK", "800", false);
        long pending = addOk(admin, b.id(), "PARCA", "250", true);
        assertThat(status(admin, b.id(), Map.of("status", "ONAYLANDI", "mechanicId", mech))).isEqualTo(200);
        assertThat(status(admin, b.id(), Map.of("status", "DEVAM_EDIYOR"))).isEqualTo(200);

        assertThat(status(admin, b.id(), Map.of("status", "TAMAMLANDI"))).as("musteri yaniti bekleniyor").isEqualTo(409);
        assertThat(decide(b.owner().token(), b.id(), pending, true).getResponse().getStatus()).isEqualTo(200);
        assertThat(status(admin, b.id(), Map.of("status", "TAMAMLANDI"))).isEqualTo(200);

        assertThat(addItem(admin, b.id(), "PARCA", "Sonradan", "10", false).getResponse().getStatus()).isEqualTo(409);
        assertThat(mvc.perform(auth(delete("/api/v1/appointments/" + b.id() + "/items/" + done), admin)).andReturn()
                .getResponse().getStatus()).isEqualTo(409);
        JsonNode items = read(getAs(b.owner().token(), "/api/v1/appointments/" + b.id() + "/items"));
        assertThat(items.get("approvedTotal").decimalValue()).isEqualByComparingTo("1050");
    }

    @Test
    @DisplayName("yonetici yanlis kalemi silebilir; iptal edilen randevuda karar verilemez")
    void deleteAndCancelled() throws Exception {
        String admin = adminToken();
        Booking b = booking();
        long wrong = addOk(admin, b.id(), "PARCA", "5000", false);
        long extra = addOk(admin, b.id(), "PARCA", "40", true);
        assertThat(mvc.perform(auth(delete("/api/v1/appointments/" + b.id() + "/items/" + wrong), admin)).andReturn()
                .getResponse().getStatus()).isEqualTo(204);
        assertThat(read(getAs(admin, "/api/v1/appointments/" + b.id() + "/items")).get("items")).hasSize(1);

        assertThat(status(b.owner().token(), b.id(), Map.of("status", "IPTAL"))).isEqualTo(200);
        assertThat(decide(b.owner().token(), b.id(), extra, true).getResponse().getStatus()).isEqualTo(409);
    }
}
