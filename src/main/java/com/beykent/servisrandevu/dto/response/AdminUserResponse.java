package com.beykent.servisrandevu.dto.response;

import com.beykent.servisrandevu.enums.Role;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Yonetici kullanici listesi satiri.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminUserResponse {

    private Long id;
    private String email;
    private Role role;
    private boolean enabled;
    private LocalDateTime createdAt;

    private Long customerId;
    private String customerName;

    /** Demo misafir hesabi (gecici parola uretilemez). */
    private boolean guest;
}