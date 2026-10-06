package com.beykent.servisrandevu.controller;

import com.beykent.servisrandevu.dto.request.VehicleRequest;
import com.beykent.servisrandevu.dto.response.PageResponse;
import com.beykent.servisrandevu.dto.response.ServiceAppointmentResponse;
import com.beykent.servisrandevu.dto.response.VehicleResponse;
import com.beykent.servisrandevu.service.VehicleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

/**
 * Arac REST uc noktalari (tam CRUD + servis gecmisi). Musteri yalnizca kendi araclarini gorur (servis katmani).
 */
@RestController
@RequestMapping("/api/v1/vehicles")
@Tag(name = "Vehicle", description = "Arac yonetimi")
public class VehicleController {

    private final VehicleService vehicleService;

    public VehicleController(VehicleService vehicleService) {
        this.vehicleService = vehicleService;
    }

    @PostMapping
    @Operation(summary = "Yeni arac olustur")
    public ResponseEntity<VehicleResponse> create(@Valid @RequestBody VehicleRequest request) {
        VehicleResponse created = vehicleService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.getId()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    @Operation(summary = "Araclari sayfali listele")
    public ResponseEntity<PageResponse<VehicleResponse>> getAll(
            @Parameter(description = "Plaka, marka, model veya sahip adinda ara")
            @RequestParam(required = false) String q,
            @PageableDefault(size = 10, sort = "id") Pageable pageable) {
        return ResponseEntity.ok(vehicleService.getAll(q, pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Id ile arac getir")
    public ResponseEntity<VehicleResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(vehicleService.getById(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Araci guncelle")
    public ResponseEntity<VehicleResponse> update(@PathVariable Long id,
                                                  @Valid @RequestBody VehicleRequest request) {
        return ResponseEntity.ok(vehicleService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Araci sil")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        vehicleService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/appointments")
    @Operation(summary = "Aracin servis gecmisini listele")
    public ResponseEntity<PageResponse<ServiceAppointmentResponse>> getServiceHistory(
            @PathVariable Long id,
            @PageableDefault(size = 10, sort = "appointmentDate") Pageable pageable) {
        return ResponseEntity.ok(vehicleService.getServiceHistory(id, pageable));
    }
}
