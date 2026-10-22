package com.beykent.servisrandevu.integration;

import com.beykent.servisrandevu.service.GuestService;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Herkese acik demo: servis tarafini sunucu "oynar". Misafirin bekleyen talebi kisa sure sonra onaylanir; misafirin
 * yetkisi degismez (hala yalnizca musteri) ve gercek musterilerin talepleri asla otomatik onaylanmaz.
 */
@TestPropertySource(properties = {
        "app.demo.guest-enabled=true",
        "app.demo.guest-max-per-hour-per-ip=1000",
        "app.demo.guest-auto-approve-seconds=0"})
class GuestAutoApproveIntegrationTest extends AbstractIntegrationTest {

    @Autowired GuestService guestService;

    @Test
    @DisplayName("demo: misafirin talebi otomatik onaylanir (usta, ucret, demo notu); gercek musterinin talebine dokunulmaz")
    void approvesOnlyGuestRequests() throws Exception {
        String admin = adminToken();
        for (int i = 0; i < 3; i++) {
            createMechanic(admin, true);
        }
        Account real = registerCustomer();
        long realAppt = book(real.token(), createVehicle(real.token(), null), slot(bookableDay(3), 10));

        String guest = read(mvc.perform(post("/api/v1/auth/guest")).andExpect(status().isCreated()).andReturn())
                .get("token").asText();
        long guestVehicle = read(getAs(guest, "/api/v1/vehicles")).get("content").get(0).get("id").asLong();
        long guestAppt = book(guest, guestVehicle, slot(bookableDay(4), 11));

        int approved = guestService.autoApprovePending();

        assertThat(approved).isPositive();
        JsonNode g = read(getAs(guest, "/api/v1/appointments/" + guestAppt));
        assertThat(g.get("status").asText()).isEqualTo("ONAYLANDI");
        assertThat(g.get("mechanicId").isNull()).isFalse();
        assertThat(g.get("estimatedCost").decimalValue()).isPositive();
        assertThat(g.get("adminNote").asText()).contains("Demo");

        // demo kalemleri: onayli iscilik + musteri onayi bekleyen ek is; misafir de musteri kurallarina tabi
        flushAndClear();
        JsonNode items = read(getAs(guest, "/api/v1/appointments/" + guestAppt + "/items"));
        assertThat(items.get("items")).hasSize(2);
        assertThat(items.get("approvedTotal").decimalValue()).isEqualByComparingTo(g.get("estimatedCost").decimalValue());
        long extra = items.get("items").get(1).get("id").asLong();
        assertThat(mvc.perform(auth(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch(
                        "/api/v1/appointments/" + guestAppt + "/items/" + extra + "/decision"), guest)
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(body(java.util.Map.of("approved", true))))
                .andReturn().getResponse().getStatus()).isEqualTo(200);
        assertThat(mvc.perform(auth(post("/api/v1/appointments/" + guestAppt + "/items"), guest)
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content(body(java.util.Map.of("kind", "PARCA", "description", "Misafir kalemi", "amount", 1))))
                .andReturn().getResponse().getStatus()).isEqualTo(403);
        assertThat(getAs(real.token(), "/api/v1/appointments/" + guestAppt + "/items").getResponse().getStatus()).isEqualTo(404);

        JsonNode r = read(getAs(real.token(), "/api/v1/appointments/" + realAppt));
        assertThat(r.get("status").asText()).isEqualTo("BEKLEMEDE");
        assertThat(r.path("adminNote").asText("")).isEmpty();
    }

    @Test
    @DisplayName("demo onayi hizmete uygun uzmanligi olan bos ustayi tercih eder (lastik isi -> lastik ustasi)")
    void prefersMatchingSpecialist() throws Exception {
        String admin = adminToken();
        createMechanic(admin, true); // Motor
        createMechanic(admin, true); // Motor
        long tyre = read(mvc.perform(auth(post("/api/v1/mechanics"), admin)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(body(java.util.Map.of("firstName", "Lastik", "lastName", "Usta", "specialization", "Lastik", "available", true))))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();

        String guest = read(mvc.perform(post("/api/v1/auth/guest")).andExpect(status().isCreated()).andReturn())
                .get("token").asText();
        long guestVehicle = read(getAs(guest, "/api/v1/vehicles")).get("content").get(0).get("id").asLong();
        long appt = read(bookRaw(guest, guestVehicle, slot(bookableDay(5), 14), "LASTIK")).get("id").asLong();

        guestService.autoApprovePending();

        assertThat(read(getAs(guest, "/api/v1/appointments/" + appt)).get("mechanicId").asLong()).isEqualTo(tyre);
    }
}
