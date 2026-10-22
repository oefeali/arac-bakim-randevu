package com.beykent.servisrandevu.dto.response;

import com.beykent.servisrandevu.enums.AppointmentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Yonetici paneli ozeti (GET /admin/stats). Tum sayilar sunucuda hesaplanir;
 * istemci listeleri cekip saymak zorunda kalmaz.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminStatsResponse {

    private long customers;
    private long vehicles;
    private long mechanics;
    private long availableMechanics;

    /** Duruma gore randevu sayilari (0 olanlar dahil, tum durumlar). */
    private Map<AppointmentStatus, Long> appointmentsByStatus;

    /** Onay bekleyen (BEKLEMEDE) randevu sayisi. */
    private long pendingApproval;

    /** Bugunku (iptal disi) randevu sayisi. */
    private long today;

    /** Bugunden itibaren 7 gunluk (iptal disi) randevu sayisi. */
    private long next7Days;

    /** Bu ay TAMAMLANAN islerin toplam tutari. */
    private BigDecimal monthCompletedRevenue;

    /** Bugunun programi (saat sirali, iptal disi). */
    private List<ServiceAppointmentResponse> todaySchedule;

    /** Ustalarin aktif is yuku (bugunden itibaren). */
    private List<MechanicLoad> mechanicLoad;

    /** Muayenesi/bakimi 30 gun icinde dolan veya gecikmis araclar (en yakin tarih once, en fazla 8). */
    private List<VehicleReminder> vehicleReminders;

    /** Hatirlatmasi olan toplam arac sayisi (liste kisaltilmis olabilir). */
    private long vehicleRemindersTotal;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class VehicleReminder {
        private Long vehicleId;
        private String plate;
        private String customerName;
        private String customerPhone;
        /** MUAYENE veya BAKIM (iki tarih de yaklasiyorsa en yakini). */
        private String kind;
        private LocalDate dueDate;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class MechanicLoad {
        private Long mechanicId;
        private String name;
        private boolean available;
        private long activeAppointments;
    }
}