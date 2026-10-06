package com.beykent.servisrandevu.controller;

import com.beykent.servisrandevu.dto.request.MechanicRequest;
import com.beykent.servisrandevu.dto.response.MechanicResponse;
import com.beykent.servisrandevu.dto.response.PageResponse;
import com.beykent.servisrandevu.service.MechanicService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

/**
 * Usta REST uc noktalari (tam CRUD + musait ustalar). Yalnizca yonetici (ADMIN).
 */
@RestController
@RequestMapping("/api/v1/mechanics")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Mechanic", description = "Usta/teknisyen yonetimi")
public class MechanicController {

    private final MechanicService mechanicService;

    public MechanicController(MechanicService mechanicService) {
        this.mechanicService = mechanicService;
    }

    @PostMapping
    @Operation(summary = "Yeni usta olustur")
    public ResponseEntity<MechanicResponse> create(@Valid @RequestBody MechanicRequest request) {
        MechanicResponse created = mechanicService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.getId()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    @Operation(summary = "Ustalari sayfali listele")
    public ResponseEntity<PageResponse<MechanicResponse>> getAll(
            @PageableDefault(size = 10, sort = "id") Pageable pageable) {
        return ResponseEntity.ok(mechanicService.getAll(pageable));
    }

    @GetMapping("/available")
    @Operation(summary = "Musait ustalari listele")
    public ResponseEntity<PageResponse<MechanicResponse>> getAvailable(
            @PageableDefault(size = 10, sort = "id") Pageable pageable) {
        return ResponseEntity.ok(mechanicService.getAvailable(pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Id ile usta getir")
    public ResponseEntity<MechanicResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(mechanicService.getById(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Ustayi guncelle")
    public ResponseEntity<MechanicResponse> update(@PathVariable Long id,
                                                   @Valid @RequestBody MechanicRequest request) {
        return ResponseEntity.ok(mechanicService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Ustayi sil")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        mechanicService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
