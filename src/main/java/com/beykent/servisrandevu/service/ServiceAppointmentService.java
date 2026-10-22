package com.beykent.servisrandevu.service;

import com.beykent.servisrandevu.dto.request.AppointmentManageRequest;
import com.beykent.servisrandevu.dto.request.AppointmentStatusUpdateRequest;
import com.beykent.servisrandevu.dto.request.ServiceAppointmentRequest;
import com.beykent.servisrandevu.dto.response.PageResponse;
import com.beykent.servisrandevu.dto.response.ServiceAppointmentResponse;
import com.beykent.servisrandevu.dto.response.SlotsResponse;
import com.beykent.servisrandevu.enums.AppointmentStatus;
import com.beykent.servisrandevu.enums.ServiceType;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;

/**
 * Servis randevusu is mantigi sozlesmesi.
 * Tum is kurallari (cakisma, kapasite, durum gecisi, yetki) bu katmanda uygulanir.
 */
public interface ServiceAppointmentService {

    /**
     * Listeleme filtresi. Tum alanlar istege baglidir.
     *
     * @param status     duruma gore
     * @param date       tek gun
     * @param from       baslangic gunu (dahil)
     * @param to         bitis gunu (dahil)
     * @param mechanicId atanan usta
     * @param q          serbest metin (plaka, musteri, telefon, aciklama)
     */
    record Filter(AppointmentStatus status, LocalDate date, LocalDate from, LocalDate to,
                  Long mechanicId, String q) {
        public static Filter none() {
            return new Filter(null, null, null, null, null, null);
        }
    }

    ServiceAppointmentResponse create(ServiceAppointmentRequest request);

    ServiceAppointmentResponse getById(Long id);

    /** Filtreli sayfali liste. Musteri icin kapsam kendi randevularina otomatik daraltilir. */
    PageResponse<ServiceAppointmentResponse> getAll(Filter filter, Pageable pageable);

    /** Yalnizca BEKLEMEDE iken duzenlenebilir. */
    ServiceAppointmentResponse update(Long id, ServiceAppointmentRequest request);

    /** Durum gecisi (PATCH .../status). Musteri yalnizca iptal edebilir. */
    ServiceAppointmentResponse updateStatus(Long id, AppointmentStatusUpdateRequest request);

    /** Yonetici: usta atama, ucret, musteriye gorunen not (PATCH .../manage). */
    ServiceAppointmentResponse manage(Long id, AppointmentManageRequest request);

    /** Yonetici: yalnizca BEKLEMEDE veya IPTAL randevu silinebilir. */
    void delete(Long id);

    /**
     * Bir gunun baslangic saatleri ve doluluk durumu; her saat, {@code serviceType} isinin kaplayacagi tum dilimlere gore
     * isaretlenir (null = 1 dilim). {@code vehicleId} verilirse arac cakismasi, {@code appointmentId} verilirse o randevu
     * (duzenlenen) yok sayilir; ikisi de erisim denetiminden gecer (baskasininki 404).
     */
    SlotsResponse getSlots(LocalDate date, Long vehicleId, ServiceType serviceType, Long appointmentId);

    /**
     * Randevu gunu gecmis ama hic onaylanmamis (BEKLEMEDE) talepleri IPTAL eder; var olan not korunur.
     * Kullanici baglami gerektirmez (zamanlanmis is cagirir).
     *
     * @return iptal edilen talep sayisi
     */
    int expireStalePending();

    /**
     * "Takvime ekle": randevunun iCalendar (.ics) metni. Sahiplik kurali digerleriyle ayni (baskasinin randevusu 404);
     * yalnizca BEKLEMEDE ve ONAYLANDI randevular icin uretilir (digerleri 409).
     */
    String calendar(Long id);

    /**
     * Onayli ve 24 saat icinde baslayacak, hatirlatmasi henuz uretilmemis randevular icin hatirlatma e-postasi yayinlar ve
     * randevuyu isaretler (bir kez). Kullanici baglami gerektirmez (zamanlanmis is cagirir).
     *
     * @return hatirlatma uretilen randevu sayisi
     */
    int sendDueReminders();
}