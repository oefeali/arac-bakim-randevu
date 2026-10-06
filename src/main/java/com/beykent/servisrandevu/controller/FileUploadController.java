package com.beykent.servisrandevu.controller;

import com.beykent.servisrandevu.config.SecurityProperties;
import com.beykent.servisrandevu.exception.BusinessRuleException;
import com.beykent.servisrandevu.security.CurrentUser;
import com.beykent.servisrandevu.security.RateLimiter;
import com.beykent.servisrandevu.service.GuestPolicy;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

/**
 * Gorsel yukleme uc noktasi (giris yapmis her kullanici).
 *
 * <p>Kullanici arac fotografi yukler; dosya 'uploads' klasorune benzersiz isimle kaydedilir ve
 * erisim URL'i ({@code /uploads/...}) dondurulur.
 *
 * <p>Guvenlik: istemcinin gonderdigi {@code Content-Type} basligina <b>guvenilmez</b> (sahte olabilir);
 * dosyanin ilk baytlari (magic number) okunarak gercek turu belirlenir ve uzanti buna gore verilir.
 * Dosya adi sunucuda uretilir; kullanicinin verdigi ad hic kullanilmaz (path traversal olmaz).
 */
@RestController
@RequestMapping("/api/v1/uploads")
@Tag(name = "Upload", description = "Görsel yükleme")
public class FileUploadController {

    private final Path uploadPath;
    private final CurrentUser currentUser;
    private final RateLimiter rateLimiter;
    private final SecurityProperties security;
    private final GuestPolicy guestPolicy;

    public FileUploadController(@Value("${app.upload-dir:uploads}") String uploadDir, CurrentUser currentUser,
                                RateLimiter rateLimiter, SecurityProperties security,
                                GuestPolicy guestPolicy) throws IOException {
        this.guestPolicy = guestPolicy;
        this.currentUser = currentUser;
        this.rateLimiter = rateLimiter;
        this.security = security;
        this.uploadPath = Paths.get(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(this.uploadPath); // klasor yoksa olustur
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Görsel yükle, erişim URL'i döndürür")
    public ResponseEntity<Map<String, String>> upload(@RequestParam("file") MultipartFile file) throws IOException {
        // herkese acik demoda anonim ziyaretciler sunucuya dosya koyamaz
        guestPolicy.forbidForGuest("dosya yükleme");
        // disk tuketimini sinirla: kullanici basina saatlik
        rateLimiter.hit("upload", String.valueOf(currentUser.require().id()), security.uploadMaxPerHour(), Duration.ofHours(1));
        if (file == null || file.isEmpty()) {
            throw new BusinessRuleException("Dosya boş.");
        }
        String ext;
        try (InputStream in = file.getInputStream()) {
            ext = detectImageExtension(in.readNBytes(12));
        }
        if (ext == null) {
            throw new BusinessRuleException("Yalnızca gerçek resim dosyaları yüklenebilir (JPG, PNG, WEBP, GIF).");
        }
        String fileName = UUID.randomUUID().toString().replace("-", "") + ext;
        Path target = uploadPath.resolve(fileName).normalize();
        if (!target.startsWith(uploadPath)) {
            throw new BusinessRuleException("Geçersiz dosya yolu.");
        }
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }
        return ResponseEntity.ok(Map.of("url", "/uploads/" + fileName));
    }

    /** Ilk baytlara gore uzanti; taninmiyorsa null. (JPEG: FFD8FF, PNG: 89 'PNG', GIF: 'GIF8', WEBP: 'RIFF'....'WEBP') */
    static String detectImageExtension(byte[] h) {
        if (h.length >= 3 && (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF) {
            return ".jpg";
        }
        if (h.length >= 8 && (h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G'
                && h[4] == 0x0D && h[5] == 0x0A && h[6] == 0x1A && h[7] == 0x0A) {
            return ".png";
        }
        if (h.length >= 4 && h[0] == 'G' && h[1] == 'I' && h[2] == 'F' && h[3] == '8') {
            return ".gif";
        }
        if (h.length >= 12 && h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F'
                && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P') {
            return ".webp";
        }
        return null;
    }
}
