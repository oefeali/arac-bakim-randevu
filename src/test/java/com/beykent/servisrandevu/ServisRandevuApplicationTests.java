package com.beykent.servisrandevu;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Spring uygulama baglaminin (context) sorunsuz yuklendigini dogrular.
 * Bu test, tum bean'lerin dogru sekilde olusturulup baglandigini (wiring) garanti eder.
 *
 * <p>{@code test} profili bellek ici H2 kullanir: gelistirme veritabanina (./data) dokunmaz ve
 * uygulama baska bir yerde calisirken de (dosya kilidi) sorunsuz gecer.
 */
@SpringBootTest
@ActiveProfiles("test")
class ServisRandevuApplicationTests {

    @Test
    void contextLoads() {
        // Baglam yuklenebiliyorsa test gecer
    }
}
