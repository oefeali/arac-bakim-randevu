package com.beykent.servisrandevu.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Musteri yanit modeli. Entity yerine bu DTO dis dunyaya acilir.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CustomerResponse {

    private Long id;
    private String firstName;
    private String lastName;
    private String phone;
    private String email;
    private String address;

    /** Musterinin kayitli arac sayisi (turetilmis bilgi). */
    private long vehicleCount;
}
