package com.beykent.servisrandevu.service;

import com.beykent.servisrandevu.dto.response.AdminStatsResponse;
import com.beykent.servisrandevu.dto.response.AdminUserResponse;
import com.beykent.servisrandevu.dto.response.PageResponse;
import org.springframework.data.domain.Pageable;

/**
 * Yonetici paneli islemleri: ozet istatistikler ve kullanici hesabi yonetimi.
 */
public interface AdminService {

    AdminStatsResponse getStats();

    PageResponse<AdminUserResponse> getUsers(String q, Pageable pageable);

    /** Hesabi etkinlestirir/devre disi birakir. Kendinizi veya son yoneticiyi devre disi birakamazsiniz. */
    AdminUserResponse setUserEnabled(Long userId, boolean enabled);
}