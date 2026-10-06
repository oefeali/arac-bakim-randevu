package com.beykent.servisrandevu.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class UploadStorageTest {

    @TempDir Path dir;

    @Test
    @DisplayName("sunucunun urettigi bicimdeki dosya silinir; baska bicimler / ust dizin denemeleri ASLA silmez")
    void deletesOnlyServerGeneratedNames() throws IOException {
        Path ok = Files.writeString(dir.resolve("0123456789abcdef0123456789abcdef.png"), "x");
        Path outside = Files.writeString(dir.getParent().resolve("secret-" + dir.getFileName() + ".txt"), "keep");
        Path other = Files.writeString(dir.resolve("notes.txt"), "keep");
        UploadStorage storage = new UploadStorage(dir.toString());

        storage.deleteQuietly("/uploads/../secret-" + dir.getFileName() + ".txt");
        storage.deleteQuietly("/uploads/notes.txt");
        storage.deleteQuietly("/uploads/..%2f..%2fetc");
        storage.deleteQuietly("https://evil.example/uploads/0123456789abcdef0123456789abcdef.png");
        storage.deleteQuietly(null);
        storage.deleteQuietly("");
        assertThat(ok).exists();
        assertThat(outside).exists();
        assertThat(other).exists();

        storage.deleteQuietly("/uploads/0123456789abcdef0123456789abcdef.png");
        assertThat(ok).doesNotExist();
        storage.deleteQuietly("/uploads/0123456789abcdef0123456789abcdef.png"); // yok: hata vermez
        Files.deleteIfExists(outside);
    }
}