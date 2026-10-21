package com.beykent.servisrandevu.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Varsayilan yapilandirma (misafir girisi KAPALI): uc nokta 404 verir, hesap uretmez, zamanlayici kurulmaz.
 */
class GuestDisabledIntegrationTest extends AbstractIntegrationTest {

    @Autowired ApplicationContext context;

    @Test
    @DisplayName("varsayilan: POST /auth/guest 404; jeton ve hesap uretilmez")
    void endpointIsNotFoundWhenDisabled() throws Exception {
        long usersBefore = em.createQuery("select count(u) from AppUser u", Long.class).getSingleResult();
        mvc.perform(post("/api/v1/auth/guest")).andExpect(status().isNotFound());
        assertThat(em.createQuery("select count(u) from AppUser u", Long.class).getSingleResult()).isEqualTo(usersBefore);
    }

    @Test
    @DisplayName("varsayilan: /public/site misafir girisini kapali bildirir; temizlik zamanlayicisi yok")
    void siteInfoAndNoScheduler() throws Exception {
        JsonNode n = read(mvc.perform(get("/api/v1/public/site")).andExpect(status().isOk()).andReturn());
        assertThat(n.get("guestLogin").asBoolean()).isFalse();
        assertThat(n.path("cancelCutoffHours").asInt(-1)).isEqualTo(2); // musteri arayuzu iptal dugmesini buna gore kapatir
        assertThat(context.getBeanNamesForType(com.beykent.servisrandevu.config.GuestCleanupJob.class)).isEmpty();
    }
}
