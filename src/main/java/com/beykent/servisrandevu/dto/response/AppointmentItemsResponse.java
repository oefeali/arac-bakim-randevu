package com.beykent.servisrandevu.dto.response;

import com.beykent.servisrandevu.enums.ItemKind;
import com.beykent.servisrandevu.enums.ItemStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Randevunun is kalemleri ve toplamlari. {@code approvedTotal} nihai ucrettir (onayli kalemler); {@code pendingTotal}
 * musteri onayi bekleyen ek islerin toplami.
 */
public record AppointmentItemsResponse(List<Item> items, BigDecimal approvedTotal, BigDecimal pendingTotal) {

    public record Item(Long id, ItemKind kind, String description, BigDecimal amount, ItemStatus status,
                       LocalDateTime createdAt, LocalDateTime decidedAt) {
    }
}
