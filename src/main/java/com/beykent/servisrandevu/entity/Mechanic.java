package com.beykent.servisrandevu.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Usta / teknisyen varligi.
 *
 * <p>Bir ustaya birden fazla servis randevusu atanabilir (1-N).
 * {@code available} alani ustanin yeni ise musait olup olmadigini belirtir.
 */
@Entity
@Table(name = "mechanics")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Mechanic {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "first_name", nullable = false, length = 50)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 50)
    private String lastName;

    /** Uzmanlik alani (or. Motor, Kaporta, Elektrik). */
    @Column(length = 100)
    private String specialization;

    /** Musait mi? Atama yapilirken kontrol edilebilir. */
    @Column(nullable = false)
    private boolean available;

    @OneToMany(mappedBy = "mechanic")
    @Builder.Default
    private List<ServiceAppointment> appointments = new ArrayList<>();
}
