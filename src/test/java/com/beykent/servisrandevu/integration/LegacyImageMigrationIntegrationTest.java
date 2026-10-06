package com.beykent.servisrandevu.integration;

import com.beykent.servisrandevu.config.LegacyImageMigration;
import com.beykent.servisrandevu.entity.Customer;
import com.beykent.servisrandevu.entity.Vehicle;
import com.beykent.servisrandevu.repository.CustomerRepository;
import com.beykent.servisrandevu.repository.VehicleRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

/** Eski surumdeki ornek fotograf adresleri ({@code .jpg}) yeni SVG cizimlere cevrilir; baska adreslere dokunulmaz. */
class LegacyImageMigrationIntegrationTest extends AbstractIntegrationTest {

    @Autowired LegacyImageMigration migration;
    @Autowired VehicleRepository vehicles;
    @Autowired CustomerRepository customers;

    private Vehicle vehicle(Customer owner, String plate, String image) {
        return vehicles.save(Vehicle.builder().plate(plate).brand("Audi").model("A4").modelYear(2020).mileage(1)
                .imageUrl(image).customer(owner).build());
    }

    @Test
    @DisplayName("/img/cars/cNN.jpg -> cNN.svg; yuklenen dosya ve bos adres degismez; ikinci calistirma zararsiz")
    void migratesOnlyLegacySamplePhotos() throws Exception {
        Customer owner = customers.save(Customer.builder().firstName("A").lastName("B").phone("5551112233").build());
        Vehicle legacy = vehicle(owner, "34 MG 101", "/img/cars/c05.jpg");
        Vehicle upload = vehicle(owner, "34 MG 102", "/uploads/abc123.jpg");
        Vehicle none = vehicle(owner, "34 MG 103", null);
        Vehicle already = vehicle(owner, "34 MG 104", "/img/cars/c07.svg");
        flushAndClear();

        migration.run(null);
        migration.run(null); // idempotent
        flushAndClear();

        assertThat(vehicles.findById(legacy.getId()).orElseThrow().getImageUrl()).isEqualTo("/img/cars/c05.svg");
        assertThat(vehicles.findById(upload.getId()).orElseThrow().getImageUrl()).isEqualTo("/uploads/abc123.jpg");
        assertThat(vehicles.findById(none.getId()).orElseThrow().getImageUrl()).isNull();
        assertThat(vehicles.findById(already.getId()).orElseThrow().getImageUrl()).isEqualTo("/img/cars/c07.svg");
    }
}
