package com.beykent.servisrandevu.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Usta yanit modeli.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MechanicResponse {

    private Long id;
    private String firstName;
    private String lastName;
    private String specialization;
    private boolean available;
}
