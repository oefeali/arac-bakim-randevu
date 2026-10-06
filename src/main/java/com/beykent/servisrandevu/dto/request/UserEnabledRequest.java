package com.beykent.servisrandevu.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Hesabi etkinlestirme/devre disi birakma istegi (yonetici).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class UserEnabledRequest {

    @NotNull(message = "enabled alanı boş olamaz")
    private Boolean enabled;
}