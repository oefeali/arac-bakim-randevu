package com.beykent.servisrandevu.controller;

import com.beykent.servisrandevu.dto.request.CustomerRequest;
import com.beykent.servisrandevu.dto.response.CustomerResponse;
import com.beykent.servisrandevu.dto.response.PageResponse;
import com.beykent.servisrandevu.dto.response.VehicleResponse;
import com.beykent.servisrandevu.service.CustomerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
 * Musteri REST uc noktalari (tam CRUD + araclarini listele). Yalnizca yonetici (ADMIN).
 * Controller yalnizca istek/yanit yonetir; tum is mantigi servise delege edilir.
 */
@RestController
@RequestMapping("/api/v1/customers")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Customer", description = "Musteri yonetimi")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @PostMapping
    @Operation(summary = "Yeni musteri olustur")
    public ResponseEntity<CustomerResponse> create(@Valid @RequestBody CustomerRequest request) {
        CustomerResponse created = customerService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.getId()).toUri();
        return ResponseEntity.created(location).body(created); // 201 Created + Location
    }

    @GetMapping
    @Operation(summary = "Musterileri sayfali listele")
    public ResponseEntity<PageResponse<CustomerResponse>> getAll(
            @Parameter(description = "Ad, soyad, telefon veya e-postada ara")
            @RequestParam(required = false) String q,
            @PageableDefault(size = 10, sort = "id") Pageable pageable) {
        return ResponseEntity.ok(customerService.getAll(q, pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Id ile musteri getir")
    public ResponseEntity<CustomerResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(customerService.getById(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Musteriyi guncelle")
    public ResponseEntity<CustomerResponse> update(@PathVariable Long id,
                                                   @Valid @RequestBody CustomerRequest request) {
        return ResponseEntity.ok(customerService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Musteriyi sil")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        customerService.delete(id);
        return ResponseEntity.noContent().build(); // 204 No Content
    }

    @GetMapping("/{id}/vehicles")
    @Operation(summary = "Musterinin araclarini listele")
    public ResponseEntity<PageResponse<VehicleResponse>> getVehicles(
            @PathVariable Long id,
            @PageableDefault(size = 10, sort = "id") Pageable pageable) {
        return ResponseEntity.ok(customerService.getVehiclesByCustomer(id, pageable));
    }
}
