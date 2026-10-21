package com.beykent.servisrandevu.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** "Takvime ekle": GET /appointments/{id}/calendar.ics — sahiplik kurali diger randevu uclariyla ayni. */
class CalendarIntegrationTest extends AbstractIntegrationTest {

    @Test
    @DisplayName("sahibi bekleyen randevusunu .ics olarak indirir (TENTATIVE, yerel saat, hizmete gore sure)")
    void ownerDownloadsPending() throws Exception {
        Account acc = registerCustomer();
        LocalDateTime when = slot(bookableDay(3), 10);
        long id = read(bookRaw(acc.token(), createVehicle(acc.token(), null), when, "PERIYODIK_BAKIM")).get("id").asLong();

        MvcResult r = mvc.perform(auth(get("/api/v1/appointments/" + id + "/calendar.ics"), acc.token()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", startsWith("text/calendar")))
                .andExpect(header().string("Content-Disposition", containsString("randevu-" + id + ".ics")))
                .andReturn();
        String ics = text(r);
        String day = when.toLocalDate().toString().replace("-", "");
        assertThat(ics).contains("DTSTART;TZID=Europe/Istanbul:" + day + "T100000");
        assertThat(ics).contains("DTEND;TZID=Europe/Istanbul:" + day + "T120000"); // periyodik bakim 2 saat
        assertThat(ics).contains("STATUS:TENTATIVE").contains("UID:appointment-" + id + "@");
        assertThat(ics).contains("SUMMARY:Periyodik Bakım");
    }

    @Test
    @DisplayName("onaylanan randevu CONFIRMED; yonetici de indirebilir")
    void approvedIsConfirmed() throws Exception {
        Account acc = registerCustomer();
        String admin = adminToken();
        long id = book(acc.token(), createVehicle(acc.token(), null), slot(bookableDay(3), 11));
        mvc.perform(auth(patch("/api/v1/appointments/" + id + "/status"), admin)
                .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("status", "ONAYLANDI"))))
                .andExpect(status().isOk());

        assertThat(text(getAs(acc.token(), "/api/v1/appointments/" + id + "/calendar.ics"))).contains("STATUS:CONFIRMED");
        assertThat(getAs(admin, "/api/v1/appointments/" + id + "/calendar.ics").getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("baskasinin randevusu 404, oturumsuz istek 401")
    void otherCustomerGets404() throws Exception {
        Account owner = registerCustomer();
        Account other = registerCustomer();
        long id = book(owner.token(), createVehicle(owner.token(), null), slot(bookableDay(3), 14));

        assertThat(getAs(other.token(), "/api/v1/appointments/" + id + "/calendar.ics").getResponse().getStatus()).isEqualTo(404);
        mvc.perform(get("/api/v1/appointments/" + id + "/calendar.ics")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("iptal edilen randevu icin takvim dosyasi uretilmez (409)")
    void cancelledGets409() throws Exception {
        Account acc = registerCustomer();
        long id = book(acc.token(), createVehicle(acc.token(), null), slot(bookableDay(3), 15));
        mvc.perform(auth(patch("/api/v1/appointments/" + id + "/status"), acc.token())
                .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("status", "IPTAL"))))
                .andExpect(status().isOk());

        assertThat(getAs(acc.token(), "/api/v1/appointments/" + id + "/calendar.ics").getResponse().getStatus()).isEqualTo(409);
    }
}
