package com.beykent.servisrandevu.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Hesap silinince yuklenen fotograf DISKTEN de silinir. Dosya silme islem tamamlandiktan (afterCommit) sonra
 * oldugundan bu test {@code @Transactional} DEGILDIR (gercek commit gerekir).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AccountDeletionFilesIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Value("${app.upload-dir}") String uploadDir;

    private JsonNode body(org.springframework.test.web.servlet.MvcResult r) throws Exception {
        return json.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("hesap silme: araca bagli yuklenmis fotograf diskten kalkar")
    void photoIsRemovedFromDisk() throws Exception {
        String email = "files-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        var reg = body(mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(
                Map.of("firstName", "Dosya", "lastName", "Testi", "phone", "5551234567", "email", email, "password", "Sifre1234")))).andReturn());
        String token = reg.get("token").asText();

        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};
        String url = body(mvc.perform(multipart("/api/v1/uploads").file(new MockMultipartFile("file", "a.png", "image/png", png))
                .header("Authorization", "Bearer " + token)).andReturn()).get("url").asText();
        Path file = Paths.get(uploadDir).toAbsolutePath().resolve(url.substring("/uploads/".length()));
        assertThat(file).exists();

        mvc.perform(post("/api/v1/vehicles").header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("plate", "34 FL 4242", "brand", "A", "model", "B", "modelYear", 2020, "mileage", 1, "imageUrl", url))))
                .andExpect(status().isCreated());

        mvc.perform(delete("/api/v1/auth/me").header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("password", "Sifre1234")))).andExpect(status().isNoContent());

        assertThat(Files.exists(file)).as("fotograf diskten silinmeli: %s", file).isFalse();
    }
}