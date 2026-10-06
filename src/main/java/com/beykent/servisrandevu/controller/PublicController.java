package com.beykent.servisrandevu.controller;

import com.beykent.servisrandevu.config.DemoProperties;
import com.beykent.servisrandevu.config.SiteProperties;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Herkese acik, hassas olmayan bilgiler (gizlilik sayfasi icin isletme adi / iletisim; giris ekrani icin demo bilgisi).
 */
@RestController
@RequestMapping("/api/v1/public")
@Tag(name = "Public", description = "Herkese açık bilgiler")
public class PublicController {

    private final SiteProperties site;
    private final DemoProperties demo;

    public PublicController(SiteProperties site, DemoProperties demo) {
        this.site = site;
        this.demo = demo;
    }

    @GetMapping("/site")
    @SecurityRequirements
    @Operation(summary = "Isletme adi, iletisim e-postasi ve (varsa) misafir girisi bilgisi")
    public ResponseEntity<Map<String, Object>> site() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", site.name());
        body.put("contactEmail", site.contactEmail());
        body.put("guestLogin", demo.guestEnabled());
        body.put("guestTtlHours", demo.guestTtlHours());
        return ResponseEntity.ok(body);
    }
}
