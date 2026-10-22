package com.beykent.servisrandevu.controller;

import com.beykent.servisrandevu.dto.request.AppointmentItemRequest;
import com.beykent.servisrandevu.dto.request.AppointmentManageRequest;
import com.beykent.servisrandevu.dto.request.ItemDecisionRequest;
import com.beykent.servisrandevu.dto.response.AppointmentItemsResponse;
import com.beykent.servisrandevu.service.AppointmentItemService;
import org.springframework.http.HttpStatus;
import com.beykent.servisrandevu.dto.request.AppointmentStatusUpdateRequest;
import com.beykent.servisrandevu.dto.request.ServiceAppointmentRequest;
import com.beykent.servisrandevu.dto.response.PageResponse;
import com.beykent.servisrandevu.dto.response.ServiceAppointmentResponse;
import com.beykent.servisrandevu.dto.response.SlotsResponse;
import com.beykent.servisrandevu.enums.AppointmentStatus;
import com.beykent.servisrandevu.enums.ServiceType;
import com.beykent.servisrandevu.service.ServiceAppointmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

/**
 * Servis randevusu REST uc noktalari.
 *
 * <p>Yetki: musteri yalnizca kendi randevularini gorur/olusturur/iptal eder; yonetici hepsini
 * yonetir (onay, usta atama, ucret, silme). Sahiplik kurallari servis katmanindadir.
 */
@RestController
@RequestMapping("/api/v1/appointments")
@Tag(name = "ServiceAppointment", description = "Servis randevusu yonetimi")
public class ServiceAppointmentController {

    private final ServiceAppointmentService appointmentService;
    private final AppointmentItemService itemService;

    public ServiceAppointmentController(ServiceAppointmentService appointmentService, AppointmentItemService itemService) {
        this.appointmentService = appointmentService;
        this.itemService = itemService;
    }

    // ---------------- is kalemleri ----------------

    @GetMapping("/{id}/items")
    @Operation(summary = "Is kalemleri ve toplamlar (onayli toplam = nihai ucret)")
    public ResponseEntity<AppointmentItemsResponse> items(@PathVariable Long id) {
        return ResponseEntity.ok(itemService.list(id));
    }

    @PostMapping("/{id}/items")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "[Yonetici] Kalem ekle (requiresApproval: ek is, musteri onayi gerekir)")
    public ResponseEntity<AppointmentItemsResponse.Item> addItem(@PathVariable Long id,
                                                                 @Valid @RequestBody AppointmentItemRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(itemService.add(id, request));
    }

    @DeleteMapping("/{id}/items/{itemId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "[Yonetici] Kalemi sil (sonuclanmamis randevuda)")
    public ResponseEntity<Void> deleteItem(@PathVariable Long id, @PathVariable Long itemId) {
        itemService.delete(id, itemId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/items/{itemId}/decision")
    @Operation(summary = "[Musteri] Onay bekleyen ek isi onayla / reddet")
    public ResponseEntity<AppointmentItemsResponse.Item> decide(@PathVariable Long id, @PathVariable Long itemId,
                                                                @Valid @RequestBody ItemDecisionRequest request) {
        return ResponseEntity.ok(itemService.decide(id, itemId, request.approved()));
    }

    @PostMapping
    @Operation(summary = "Yeni randevu olustur")
    public ResponseEntity<ServiceAppointmentResponse> create(@Valid @RequestBody ServiceAppointmentRequest request) {
        ServiceAppointmentResponse created = appointmentService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.getId()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    @Operation(summary = "Randevulari sayfali listele (durum, tarih, usta, arama ile filtrelenebilir)")
    public ResponseEntity<PageResponse<ServiceAppointmentResponse>> getAll(
            @Parameter(description = "Duruma gore filtre (or. BEKLEMEDE)")
            @RequestParam(required = false) AppointmentStatus status,
            @Parameter(description = "Tek gun (yyyy-MM-dd)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Parameter(description = "Baslangic gunu (dahil)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "Bitis gunu (dahil)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @Parameter(description = "Atanan usta id'si")
            @RequestParam(required = false) Long mechanicId,
            @Parameter(description = "Plaka, musteri adi/telefonu veya aciklamada ara")
            @RequestParam(required = false) String q,
            @PageableDefault(size = 10, sort = "appointmentDate") Pageable pageable) {
        var filter = new ServiceAppointmentService.Filter(status, date, from, to, mechanicId, q);
        return ResponseEntity.ok(appointmentService.getAll(filter, pageable));
    }

    @GetMapping("/slots")
    @Operation(summary = "Bir gunun randevu saatleri ve doluluk durumu")
    public ResponseEntity<SlotsResponse> slots(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Parameter(description = "Verilirse bu aracin cakisan saatleri de isaretlenir")
            @RequestParam(required = false) Long vehicleId,
            @Parameter(description = "Hizmet turu: her saat bu isin kaplayacagi tum dilimlere gore isaretlenir (bos = 1 dilim)")
            @RequestParam(required = false) ServiceType serviceType,
            @Parameter(description = "Duzenlenen randevu: kendi yeri dolu sayilmaz")
            @RequestParam(required = false) Long appointmentId) {
        return ResponseEntity.ok(appointmentService.getSlots(date, vehicleId, serviceType, appointmentId));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Id ile randevu getir")
    public ResponseEntity<ServiceAppointmentResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(appointmentService.getById(id));
    }

    @GetMapping("/{id}/calendar.ics")
    @Operation(summary = "Takvime ekle: randevunun iCalendar (.ics) dosyasi (yalnizca BEKLEMEDE/ONAYLANDI)")
    public ResponseEntity<String> calendar(@PathVariable Long id) {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "calendar", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("randevu-" + id + ".ics").build().toString())
                .body(appointmentService.calendar(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Randevuyu guncelle (yalnizca BEKLEMEDE iken)")
    public ResponseEntity<ServiceAppointmentResponse> update(@PathVariable Long id,
                                                             @Valid @RequestBody ServiceAppointmentRequest request) {
        return ResponseEntity.ok(appointmentService.update(id, request));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Randevu durumunu guncelle (gecerli gecislerle). Musteri yalnizca iptal edebilir.")
    public ResponseEntity<ServiceAppointmentResponse> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody AppointmentStatusUpdateRequest request) {
        return ResponseEntity.ok(appointmentService.updateStatus(id, request));
    }

    @PatchMapping("/{id}/manage")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "[Yonetici] Usta ata, ucret ve musteri notunu guncelle")
    public ResponseEntity<ServiceAppointmentResponse> manage(@PathVariable Long id,
                                                             @Valid @RequestBody AppointmentManageRequest request) {
        return ResponseEntity.ok(appointmentService.manage(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "[Yonetici] Randevuyu sil (yalnizca BEKLEMEDE veya IPTAL iken)")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        appointmentService.delete(id);
        return ResponseEntity.noContent().build();
    }
}