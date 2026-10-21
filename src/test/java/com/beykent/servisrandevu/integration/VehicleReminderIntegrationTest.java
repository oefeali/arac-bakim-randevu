package com.beykent.servisrandevu.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Muayene / bakim hatirlaticisi: aracin opsiyonel tarih ve km alanlari kaydedilir, dogrulanir ve yonetici panelinde
 * "yaklasan" (30 gun icinde ya da gecikmis) araclar listelenir.
 */
class VehicleReminderIntegrationTest extends AbstractIntegrationTest {

    private Map<String, Object> vehicle(String plate) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("plate", plate);
        m.put("brand", "Fiat");
        m.put("model", "Egea");
        m.put("modelYear", 2021);
        m.put("mileage", 40000);
        return m;
    }

    @Test
    @DisplayName("muayene ve sonraki bakim alanlari kaydedilir, guncellenir ve bos birakilabilir")
    void savesReminderFields() throws Exception {
        Account acc = registerCustomer();
        LocalDate inspection = LocalDate.now().plusDays(20);
        Map<String, Object> req = vehicle(uniquePlate());
        req.put("inspectionDate", inspection.toString());
        req.put("nextServiceDate", LocalDate.now().plusMonths(5).toString());
        req.put("nextServiceMileage", 50000);

        MvcResult r = mvc.perform(auth(post("/api/v1/vehicles"), acc.token())
                        .contentType(MediaType.APPLICATION_JSON).content(body(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.inspectionDate").value(inspection.toString()))
                .andExpect(jsonPath("$.nextServiceMileage").value(50000))
                .andReturn();
        long id = read(r).get("id").asLong();

        req.remove("inspectionDate");
        req.remove("nextServiceDate");
        req.remove("nextServiceMileage");
        mvc.perform(auth(put("/api/v1/vehicles/" + id), acc.token())
                        .contentType(MediaType.APPLICATION_JSON).content(body(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inspectionDate").isEmpty())
                .andExpect(jsonPath("$.nextServiceMileage").isEmpty());
    }

    @Test
    @DisplayName("sonraki bakim km'si mevcut km'den buyuk olmali (400)")
    void rejectsServiceMileageBelowCurrent() throws Exception {
        Account acc = registerCustomer();
        Map<String, Object> req = vehicle(uniquePlate());
        req.put("nextServiceMileage", 39000);
        mvc.perform(auth(post("/api/v1/vehicles"), acc.token())
                        .contentType(MediaType.APPLICATION_JSON).content(body(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[0].field").value("nextServiceMileageAboveCurrent"));
    }

    @Test
    @DisplayName("panel: 30 gun icinde veya gecikmis muayene/bakim listelenir, uzak tarih listelenmez")
    void adminStatsListsDueVehicles() throws Exception {
        Account acc = registerCustomer();
        String admin = adminToken();
        String soon = uniquePlate();
        String overdue = uniquePlate();
        String far = uniquePlate();

        Map<String, Object> a = vehicle(soon);
        a.put("inspectionDate", LocalDate.now().plusDays(10).toString());
        Map<String, Object> b = vehicle(overdue);
        b.put("nextServiceDate", LocalDate.now().minusDays(3).toString());
        Map<String, Object> c = vehicle(far);
        c.put("inspectionDate", LocalDate.now().plusDays(90).toString());
        for (Map<String, Object> v : new Map[]{a, b, c}) {
            mvc.perform(auth(post("/api/v1/vehicles"), acc.token())
                    .contentType(MediaType.APPLICATION_JSON).content(body(v))).andExpect(status().isCreated());
        }

        JsonNode s = read(getAs(admin, "/api/v1/admin/stats"));
        assertThat(s.get("vehicleRemindersTotal").asLong()).isGreaterThanOrEqualTo(2);
        String plates = s.get("vehicleReminders").findValuesAsText("plate").toString();
        assertThat(plates).contains(soon, overdue).doesNotContain(far);
        JsonNode first = s.get("vehicleReminders").get(0);
        assertThat(first.get("customerName").asText()).isNotBlank();
        assertThat(first.get("dueDate").asText()).isNotBlank();
    }
}
