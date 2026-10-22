package com.beykent.servisrandevu.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/**
 * Arac yanit modeli. Sahibi (musteri) entity yerine yalnizca id + ad olarak doner.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VehicleResponse {

    private Long id;
    private String plate;
    private String brand;
    private String model;
    private Integer modelYear;
    private Integer mileage;

    /** Sahip musterinin id'si. */
    private Long customerId;

    /** Sahip musterinin tam adi (turetilmis bilgi). */
    private String customerName;

    /** Arac gorsel adresi (opsiyonel). */
    private String imageUrl;

    /** Hatirlatma alanlari (opsiyonel). "Yaklasiyor" hesabi arayuzde ve yonetici panelinde yapilir. */
    private LocalDate inspectionDate;
    private LocalDate nextServiceDate;
    private Integer nextServiceMileage;
}
