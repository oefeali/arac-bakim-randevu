package com.beykent.servisrandevu.config;

import com.beykent.servisrandevu.repository.VehicleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Eski surumlerde ornek araclar {@code /img/cars/cNN.jpg} fotograflarini kullaniyordu; fotograflar
 * lisans belgelenemedigi icin projeden cikarildi ve yerine ozgun SVG cizimler ({@code cNN.svg}) kondu.
 * Bu calistirici, mevcut veritabanlarindaki eski adresleri bir kez yeni adrese cevirir (tekrar calistirmak zararsizdir).
 */
@Component
@Order(0)
public class LegacyImageMigration implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LegacyImageMigration.class);

    private final VehicleRepository vehicleRepository;

    public LegacyImageMigration(VehicleRepository vehicleRepository) {
        this.vehicleRepository = vehicleRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        int updated = vehicleRepository.migrateLegacyCarPhotos();
        if (updated > 0) {
            log.info("{} aracın eski örnek fotoğraf adresi yeni çizim adresine çevrildi.", updated);
        }
    }
}
