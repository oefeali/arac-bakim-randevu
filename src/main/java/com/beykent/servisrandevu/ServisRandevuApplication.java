package com.beykent.servisrandevu;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Uygulamanin giris noktasi (bootstrap sinifi).
 *
 * <p>{@code @SpringBootApplication} su uc anotasyonu birlestirir:
 * <ul>
 *     <li>{@code @Configuration} - bean tanim kaynagi</li>
 *     <li>{@code @EnableAutoConfiguration} - Spring Boot otomatik yapilandirma</li>
 *     <li>{@code @ComponentScan} - bu paket ve alt paketleri tarar</li>
 * </ul>
 * Bu sayede entity/repository/service/controller bilesenleri otomatik bulunur.
 * {@code @ConfigurationPropertiesScan} ise {@code app.jwt.*} / {@code app.booking.*} gibi
 * tipli ayar siniflarini otomatik kaydeder.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class ServisRandevuApplication {

    public static void main(String[] args) {
        SpringApplication.run(ServisRandevuApplication.class, args);
    }
}
