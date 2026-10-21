package com.beykent.servisrandevu.controller;

import com.beykent.servisrandevu.dto.request.UserEnabledRequest;
import com.beykent.servisrandevu.dto.response.AdminStatsResponse;
import com.beykent.servisrandevu.dto.response.AdminUserResponse;
import com.beykent.servisrandevu.dto.response.PageResponse;
import com.beykent.servisrandevu.dto.response.TemporaryPasswordResponse;
import com.beykent.servisrandevu.service.AdminService;
import com.beykent.servisrandevu.service.PasswordRecoveryService;
import org.springframework.http.CacheControl;
import org.springframework.web.bind.annotation.PostMapping;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Yonetici paneli uc noktalari (yalnizca ADMIN).
 */
@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin", description = "Yonetici paneli: istatistikler ve kullanici yonetimi")
public class AdminController {

    private final AdminService adminService;
    private final PasswordRecoveryService passwordRecovery;

    public AdminController(AdminService adminService, PasswordRecoveryService passwordRecovery) {
        this.adminService = adminService;
        this.passwordRecovery = passwordRecovery;
    }

    @PostMapping("/users/{id}/temporary-password")
    @Operation(summary = "Gecici parola uret (parola yalnizca bu yanitta bir kez gorunur; kullanici ilk giriste degistirir). "
            + "Misafir hesabi ve kendi hesabiniz icin 409.")
    public ResponseEntity<TemporaryPasswordResponse> temporaryPassword(@PathVariable Long id) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new TemporaryPasswordResponse(passwordRecovery.issueTemporaryPassword(id)));
    }

    @GetMapping("/stats")
    @Operation(summary = "Panel ozeti: sayilar, bugunun programi, usta is yuku")
    public ResponseEntity<AdminStatsResponse> stats() {
        return ResponseEntity.ok(adminService.getStats());
    }

    @GetMapping("/users")
    @Operation(summary = "Kullanici hesaplarini listele")
    public ResponseEntity<PageResponse<AdminUserResponse>> users(
            @Parameter(description = "E-posta veya musteri adinda ara") @RequestParam(required = false) String q,
            @PageableDefault(size = 10, sort = "id") Pageable pageable) {
        return ResponseEntity.ok(adminService.getUsers(q, pageable));
    }

    @PatchMapping("/users/{id}/enabled")
    @Operation(summary = "Hesabi etkinlestir / devre disi birak")
    public ResponseEntity<AdminUserResponse> setEnabled(@PathVariable Long id,
                                                        @Valid @RequestBody UserEnabledRequest request) {
        return ResponseEntity.ok(adminService.setUserEnabled(id, request.getEnabled()));
    }
}