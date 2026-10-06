package com.beykent.servisrandevu.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.regex.Pattern;

/**
 * Yuklenen gorsellerin SILINMESI (hesap/musteri silinince yetim dosya kalmasin; KVKK: veri silme).
 *
 * <p>Yalnizca sunucunun urettigi ad bicimine ({@code 32 hex + uzanti}) uyan dosyalar silinir; boylece
 * veritabanindaki degerden gelen {@code ../} gibi girdilerle baska bir dosya silinemez.
 */
@Component
public class UploadStorage {

    private static final Logger log = LoggerFactory.getLogger(UploadStorage.class);
    private static final Pattern URL = Pattern.compile("^/uploads/([0-9a-f]{32}\\.(jpg|png|gif|webp))$");

    private final Path root;

    public UploadStorage(@Value("${app.upload-dir:uploads}") String uploadDir) {
        this.root = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    /** {@code /uploads/<ad>} adresindeki dosyayi siler; biçim uymuyorsa veya dosya yoksa sessizce gecer. */
    public void deleteQuietly(String imageUrl) {
        if (imageUrl == null) {
            return;
        }
        var m = URL.matcher(imageUrl);
        if (!m.matches()) {
            return;
        }
        Path target = root.resolve(m.group(1)).normalize();
        if (!target.startsWith(root)) {
            return;
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException e) {
            log.warn("Yuklenen dosya silinemedi: {}", target.getFileName());
        }
    }
}