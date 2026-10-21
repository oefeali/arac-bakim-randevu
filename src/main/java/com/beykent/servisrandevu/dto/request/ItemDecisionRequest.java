package com.beykent.servisrandevu.dto.request;

import jakarta.validation.constraints.NotNull;

/** Musterinin ek is karari: onay (true) / ret (false). */
public record ItemDecisionRequest(@NotNull(message = "Karar zorunludur") Boolean approved) {
}
