package com.beykent.servisrandevu.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Musteri varligi.
 *
 * <p>Bir musterinin birden fazla araci olabilir (1-N). Iliski {@link Vehicle}
 * tarafindan sahiplenildigi icin burada {@code mappedBy = "customer"} kullanildi.
 *
 * <p>Tasarim notu: Entity'lerde {@code @Data} yerine yalnizca gerekli Lombok
 * anotasyonlari secildi. {@code @Data} JPA iliskilerinde sonsuz dongulu
 * toString/equals ve performans sorunlari uretebilir.
 */
@Entity
@Table(name = "customers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "first_name", nullable = false, length = 50)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 50)
    private String lastName;

    @Column(nullable = false, length = 20)
    private String phone;

    @Column(length = 100)
    private String email;

    @Column(length = 255)
    private String address;

    /** Musteriye ait araclar. Musteri silinince araclari da silinir (cascade + orphanRemoval). */
    @OneToMany(mappedBy = "customer", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<Vehicle> vehicles = new ArrayList<>();
}
