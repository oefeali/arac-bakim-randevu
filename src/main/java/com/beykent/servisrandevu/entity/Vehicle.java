package com.beykent.servisrandevu.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Arac varligi.
 *
 * <p>Her arac bir musteriye aittir (N-1). Plaka benzersizdir (is kurali).
 * Bir aracin birden fazla servis randevusu olabilir (1-N).
 */
@Entity
@Table(
        name = "vehicles",
        uniqueConstraints = @UniqueConstraint(name = "uk_vehicle_plate", columnNames = "plate")
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Vehicle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Plaka - benzersiz (DB seviyesinde unique constraint + servis seviyesinde kontrol). */
    @Column(nullable = false, unique = true, length = 20)
    private String plate;

    @Column(nullable = false, length = 50)
    private String brand;

    @Column(nullable = false, length = 50)
    private String model;

    @Column(name = "model_year")
    private Integer modelYear;

    @Column
    private Integer mileage;

    /** Aracin gorsel adresi (UI kartinda gosterilir). Opsiyonel. */
    @Column(name = "image_url", length = 500)
    private String imageUrl;

    /** Sonraki muayene tarihi (opsiyonel). Hatirlatma icin; gecmis tarih "gecikti" demektir. */
    @Column(name = "inspection_date")
    private LocalDate inspectionDate;

    /** Sonraki bakim tarihi (opsiyonel). */
    @Column(name = "next_service_date")
    private LocalDate nextServiceDate;

    /** Sonraki bakim kilometresi (opsiyonel; mevcut km'den buyuk olmali). */
    @Column(name = "next_service_mileage")
    private Integer nextServiceMileage;

    /** Aracin sahibi. LAZY: gerek olmadikca musteri yuklenmez. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    /** Araca ait servis randevulari. */
    @OneToMany(mappedBy = "vehicle", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ServiceAppointment> appointments = new ArrayList<>();
}
