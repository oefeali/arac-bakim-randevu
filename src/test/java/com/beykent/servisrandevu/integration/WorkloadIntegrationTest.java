package com.beykent.servisrandevu.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Paket D: hizmete gore sure. Kapasite, arac ve usta cakismasi isin kapladigi TUM dilimlerde denetlenir
 * (bakim 2 dilim, kaporta 2 is gunu; ogle arasi ve kapali gun atlanir). Kapasite = testte olusturulan musait usta sayisi.
 */
class WorkloadIntegrationTest extends AbstractIntegrationTest {

    /** En az {@code min} gun sonraki, pazartesi-persembe arasi bir gun (ertesi 2 gun is gunu). */
    private static LocalDate monToThu(int min) {
        LocalDate d = LocalDate.now().plusDays(min);
        while (d.getDayOfWeek().getValue() > DayOfWeek.THURSDAY.getValue()) {
            d = d.plusDays(1);
        }
        return d;
    }

    private record Car(String token, long vehicleId) {
    }

    private Car car() throws Exception {
        Account a = registerCustomer();
        return new Car(a.token(), createVehicle(a.token(), null));
    }

    private int book(Car c, LocalDateTime when, String type) throws Exception {
        return bookRaw(c.token(), c.vehicleId(), when, type).getResponse().getStatus();
    }

    private JsonNode slots(String token, LocalDate day, String query) throws Exception {
        MvcResult r = getAs(token, "/api/v1/appointments/slots?date=" + day + query);
        assertThat(r.getResponse().getStatus()).isEqualTo(200);
        return read(r).get("slots");
    }

    private static JsonNode slotAt(JsonNode slots, String time) {
        for (JsonNode s : slots) {
            if (s.get("time").asText().equals(time)) return s;
        }
        throw new AssertionError("dilim yok: " + time);
    }

    @Test
    @DisplayName("2 dilimli bakim ikinci dilimde de kapasite tutar; yaniti bitis saatini verir")
    void twoSlotJobHoldsSecondSlot() throws Exception {
        createMechanic(adminToken(), true); // kapasite 1
        LocalDate d = monToThu(3);
        Car a = car();
        MvcResult created = bookRaw(a.token(), a.vehicleId(), slot(d, 10), "PERIYODIK_BAKIM");
        assertThat(created.getResponse().getStatus()).isEqualTo(201);
        assertThat(read(created).get("endDate").asText()).startsWith(d + "T12:00");

        Car b = car();
        assertThat(book(b, slot(d, 11), "MUAYENE")).as("bakimin 2. dilimi dolu").isEqualTo(409);
        assertThat(book(b, slot(d, 9), "PERIYODIK_BAKIM")).as("09-11 bakim 10:00'a carpar").isEqualTo(409);
        assertThat(book(b, slot(d, 13), "MUAYENE")).isEqualTo(201);
    }

    @Test
    @DisplayName("11:00 bakim ogle arasini atlar ve 13:00'u tutar; 14:00 bos")
    void lunchBreakIsSkipped() throws Exception {
        createMechanic(adminToken(), true);
        LocalDate d = monToThu(3);
        Car a = car();
        MvcResult created = bookRaw(a.token(), a.vehicleId(), slot(d, 11), "PERIYODIK_BAKIM");
        assertThat(read(created).get("endDate").asText()).startsWith(d + "T14:00");
        Car b = car();
        assertThat(book(b, slot(d, 13), "MUAYENE")).isEqualTo(409);
        assertThat(book(b, slot(d, 14), "MUAYENE")).isEqualTo(201);
    }

    @Test
    @DisplayName("17:00 bakim kapanisi asar, ertesi is gunu 09:00'u tutar; 10:00 bos")
    void closingSpillsToNextMorning() throws Exception {
        createMechanic(adminToken(), true);
        LocalDate d = monToThu(3);
        assertThat(book(car(), slot(d, 17), "PERIYODIK_BAKIM")).isEqualTo(201);
        Car b = car();
        assertThat(book(b, slot(d.plusDays(1), 9), "MUAYENE")).isEqualTo(409);
        assertThat(book(b, slot(d.plusDays(1), 10), "MUAYENE")).isEqualTo(201);
    }

    @Test
    @DisplayName("kaporta 2 tam is gunu kaplar; iptal edilince dilimleri serbest kalir")
    void bodyworkTakesTwoDaysAndCancelFreesIt() throws Exception {
        createMechanic(adminToken(), true);
        LocalDate d = monToThu(3);
        Car a = car();
        MvcResult created = bookRaw(a.token(), a.vehicleId(), slot(d, 9), "KAPORTA");
        assertThat(created.getResponse().getStatus()).isEqualTo(201);
        assertThat(read(created).get("endDate").asText()).startsWith(d.plusDays(1) + "T18:00");
        long id = read(created).get("id").asLong();

        Car b = car();
        assertThat(book(b, slot(d.plusDays(1), 17), "MUAYENE")).as("ikinci gunun son dilimi").isEqualTo(409);
        assertThat(book(b, slot(d.plusDays(2), 9), "MUAYENE")).as("ucuncu gun bos").isEqualTo(201);

        mvc.perform(auth(patch("/api/v1/appointments/" + id + "/status"), a.token())
                .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("status", "IPTAL"))));
        assertThat(book(b, slot(d, 14), "MUAYENE")).as("iptal edilen kaporta yer tutmaz").isEqualTo(201);
    }

    @Test
    @DisplayName("ayni usta ust uste binen iki ise atanamaz; baska usta atanabilir")
    void mechanicOverlap() throws Exception {
        String admin = adminToken();
        long m1 = createMechanic(admin, true);
        long m2 = createMechanic(admin, true);
        LocalDate d = monToThu(3);
        Car a = car();
        Car b = car();
        assertThat(adminBook(admin, a.vehicleId(), slot(d, 10), "PERIYODIK_BAKIM", m1)).isEqualTo(201);
        assertThat(adminBook(admin, b.vehicleId(), slot(d, 11), "MUAYENE", m1)).as("usta 10-12 mesgul").isEqualTo(409);
        assertThat(adminBook(admin, b.vehicleId(), slot(d, 11), "MUAYENE", m2)).isEqualTo(201);
    }

    @Test
    @DisplayName("ayni arac ust uste binen iki randevu alamaz")
    void vehicleOverlap() throws Exception {
        String admin = adminToken();
        createMechanic(admin, true);
        createMechanic(admin, true);
        LocalDate d = monToThu(3);
        Car a = car();
        assertThat(book(a, slot(d, 10), "PERIYODIK_BAKIM")).isEqualTo(201);
        assertThat(book(a, slot(d, 11), "MUAYENE")).isEqualTo(409);
        assertThat(book(a, slot(d, 13), "MUAYENE")).isEqualTo(201);
    }

    @Test
    @DisplayName("hizmet turunu degistirmek de kapasiteyi denetler (1 dilim -> 2 dilim)")
    void typeChangeChecksCapacity() throws Exception {
        createMechanic(adminToken(), true);
        LocalDate d = monToThu(3);
        Car a = car();
        long id = read(bookRaw(a.token(), a.vehicleId(), slot(d, 10), "MUAYENE")).get("id").asLong();
        assertThat(book(car(), slot(d, 11), "MUAYENE")).isEqualTo(201);

        Map<String, Object> req = new LinkedHashMap<>();
        req.put("vehicleId", a.vehicleId());
        req.put("appointmentDate", slot(d, 10).toString());
        req.put("serviceType", "PERIYODIK_BAKIM");
        int status = mvc.perform(auth(put("/api/v1/appointments/" + id), a.token())
                .contentType(MediaType.APPLICATION_JSON).content(body(req))).andReturn().getResponse().getStatus();
        assertThat(status).isEqualTo(409);
    }

    @Test
    @DisplayName("slots: secilen hizmetin tum dilimlerine gore isaretlenir, bitis saati verilir")
    void slotsFollowServiceDuration() throws Exception {
        createMechanic(adminToken(), true);
        LocalDate d = monToThu(3);
        assertThat(book(car(), slot(d, 13), "PERIYODIK_BAKIM")).isEqualTo(201); // 13-15
        Car b = car();

        JsonNode service = slots(b.token(), d, "&serviceType=PERIYODIK_BAKIM&vehicleId=" + b.vehicleId());
        assertThat(slotAt(service, "10:00").get("available").asBoolean()).isTrue();
        assertThat(slotAt(service, "10:00").get("endsAt").asText()).startsWith(d + "T12:00");
        assertThat(slotAt(service, "11:00").get("reason").asText()).as("11 + 13").isEqualTo("DOLU");
        assertThat(slotAt(service, "14:00").get("reason").asText()).isEqualTo("DOLU");
        assertThat(slotAt(service, "15:00").get("available").asBoolean()).isTrue();
        assertThat(slotAt(service, "17:00").get("endsAt").asText()).startsWith(d.plusDays(1) + "T10:00");

        JsonNode single = slots(b.token(), d, "");
        assertThat(slotAt(single, "11:00").get("available").asBoolean()).as("1 dilim").isTrue();
        assertThat(slotAt(single, "14:00").get("reason").asText()).isEqualTo("DOLU");
    }

    @Test
    @DisplayName("slots: duzenlenen randevu kendi yerini engellemez; baskasinin randevusu verilirse 404")
    void slotsIgnoreOwnAppointmentWhenEditing() throws Exception {
        String admin = adminToken();
        createMechanic(admin, true);
        createMechanic(admin, true);
        LocalDate d = monToThu(3);
        Car a = car();
        long id = read(bookRaw(a.token(), a.vehicleId(), slot(d, 10), "PERIYODIK_BAKIM")).get("id").asLong();

        String q = "&serviceType=PERIYODIK_BAKIM&vehicleId=" + a.vehicleId();
        assertThat(slotAt(slots(a.token(), d, q), "11:00").get("reason").asText()).isEqualTo("ARAC_MESGUL");
        assertThat(slotAt(slots(a.token(), d, q + "&appointmentId=" + id), "11:00").get("available").asBoolean()).isTrue();

        Car other = car();
        assertThat(getAs(other.token(), "/api/v1/appointments/slots?date=" + d + "&appointmentId=" + id)
                .getResponse().getStatus()).isEqualTo(404);
    }

    private int adminBook(String admin, long vehicleId, LocalDateTime when, String type, long mechanicId) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("vehicleId", vehicleId);
        req.put("appointmentDate", when.toString());
        req.put("serviceType", type);
        req.put("mechanicId", mechanicId);
        return mvc.perform(auth(post("/api/v1/appointments"), admin)
                .contentType(MediaType.APPLICATION_JSON).content(body(req))).andReturn().getResponse().getStatus();
    }
}
