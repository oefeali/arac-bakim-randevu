package com.beykent.servisrandevu.repository;

import com.beykent.servisrandevu.entity.ServiceAppointment;
import com.beykent.servisrandevu.enums.AppointmentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Servis randevusu veritabani erisim katmani.
 *
 * <p>{@link JpaSpecificationExecutor} ile dinamik filtreleme yapilir. Listeleme metotlari
 * arac, arac sahibi ve ustayi tek sorguda getirir ({@link EntityGraph}); boylece kart basina
 * ek sorgu (N+1) atilmaz.
 *
 * <p>Cakisma sorgularinda {@code excludeId} her zaman dolu verilir (yeni kayit icin {@code -1});
 * boylece "kendi kaydi haric" kontrolu tek sorguyla, null parametre belirsizligi olmadan yapilir.
 */
@Repository
public interface ServiceAppointmentRepository
        extends JpaRepository<ServiceAppointment, Long>, JpaSpecificationExecutor<ServiceAppointment> {

    @Override
    @EntityGraph(attributePaths = {"vehicle", "vehicle.customer", "mechanic"})
    Page<ServiceAppointment> findAll(Specification<ServiceAppointment> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"vehicle", "vehicle.customer", "mechanic"})
    List<ServiceAppointment> findAll(Specification<ServiceAppointment> spec, Sort sort);

    /** Bir aracin servis gecmisini sayfali getir. */
    @EntityGraph(attributePaths = {"vehicle", "vehicle.customer", "mechanic"})
    Page<ServiceAppointment> findByVehicleId(Long vehicleId, Pageable pageable);

    /** Durum degisikligi/duzenleme icin satir kilidiyle getirir (es zamanli degisiklik yarisini onler). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from ServiceAppointment a where a.id = :id")
    Optional<ServiceAppointment> findByIdForUpdate(@Param("id") Long id);

    // ---------------- Cakisma / kapasite kontrolleri (IPTAL edilenler yer tutmaz) ----------------

    /** Ayni arac icin ayni tarih/saatte iptal disi baska randevu var mi? */
    @Query("""
            select count(a) > 0 from ServiceAppointment a
            where a.vehicle.id = :vehicleId and a.appointmentDate = :date
              and a.status <> com.beykent.servisrandevu.enums.AppointmentStatus.IPTAL
              and a.id <> :excludeId""")
    boolean existsVehicleBusy(@Param("vehicleId") Long vehicleId,
                              @Param("date") LocalDateTime date,
                              @Param("excludeId") Long excludeId);

    /** Ayni usta icin ayni tarih/saatte iptal disi baska randevu var mi? */
    @Query("""
            select count(a) > 0 from ServiceAppointment a
            where a.mechanic.id = :mechanicId and a.appointmentDate = :date
              and a.status <> com.beykent.servisrandevu.enums.AppointmentStatus.IPTAL
              and a.id <> :excludeId""")
    boolean existsMechanicBusy(@Param("mechanicId") Long mechanicId,
                               @Param("date") LocalDateTime date,
                               @Param("excludeId") Long excludeId);

    /** Bir saat diliminde (iptal disi) kac randevu var? Kapasite kontrolu icin. */
    @Query("""
            select count(a) from ServiceAppointment a
            where a.appointmentDate = :date
              and a.status <> com.beykent.servisrandevu.enums.AppointmentStatus.IPTAL
              and a.id <> :excludeId""")
    long countTakenAt(@Param("date") LocalDateTime date, @Param("excludeId") Long excludeId);

    /** Bir gun araligindaki iptal disi randevu tarihleri (slot doluluk hesabi icin). */
    @Query("""
            select a.appointmentDate from ServiceAppointment a
            where a.appointmentDate >= :from and a.appointmentDate < :to
              and a.status <> com.beykent.servisrandevu.enums.AppointmentStatus.IPTAL""")
    List<LocalDateTime> findTakenDates(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** Bir aracin belirtilen saatte iptal disi randevusu var mi? (slot ekraninda "arac mesgul") */
    @Query("""
            select a.appointmentDate from ServiceAppointment a
            where a.vehicle.id = :vehicleId and a.appointmentDate >= :from and a.appointmentDate < :to
              and a.status <> com.beykent.servisrandevu.enums.AppointmentStatus.IPTAL""")
    List<LocalDateTime> findVehicleTakenDates(@Param("vehicleId") Long vehicleId,
                                              @Param("from") LocalDateTime from,
                                              @Param("to") LocalDateTime to);

    // ---------------- Silme korumalari ----------------

    boolean existsByVehicleId(Long vehicleId);

    boolean existsByVehicleIdAndStatusIn(Long vehicleId, Collection<AppointmentStatus> statuses);

    boolean existsByVehicleCustomerIdAndStatusIn(Long customerId, Collection<AppointmentStatus> statuses);

    /** Bir musterinin belirtilen durumlardaki randevu sayisi (misafir hesaplarinda aktif randevu siniri). */
    long countByVehicleCustomerIdAndStatusIn(Long customerId, Collection<AppointmentStatus> statuses);

    boolean existsByMechanicIdAndStatus(Long mechanicId, AppointmentStatus status);

    /**
     * Bir usta silinmeden once, o ustaya atanmis tum randevulardaki atamayi kaldirir
     * (mechanic_id = NULL). Atama opsiyonel oldugundan randevular silinmez, gecmis korunur.
     * Toplu (bulk) guncellemedir; persistence context senkron kalsin diye flush/clear yapilir.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update ServiceAppointment a set a.mechanic = null where a.mechanic.id = :mechanicId")
    void unassignMechanic(@Param("mechanicId") Long mechanicId);

    /**
     * {@code cutoff} oncesine ait, hala BEKLEMEDE olan talepleri IPTAL eder (not bossa {@code note} yazilir).
     * Toplu guncelleme {@code @UpdateTimestamp}'i tetiklemedigi icin {@code updatedAt} elle verilir.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update ServiceAppointment a
               set a.status = com.beykent.servisrandevu.enums.AppointmentStatus.IPTAL,
                   a.adminNote = coalesce(a.adminNote, :note),
                   a.updatedAt = :now
             where a.status = com.beykent.servisrandevu.enums.AppointmentStatus.BEKLEMEDE
               and a.appointmentDate < :cutoff""")
    int cancelStalePending(@Param("cutoff") LocalDateTime cutoff, @Param("note") String note,
                           @Param("now") LocalDateTime now);

    /**
     * Demo otomatik onayi icin: yalnizca MISAFIR hesaplarina ait, {@code cutoff}'tan once acilmis ve saati henuz gelmemis
     * bekleyen talepler (kimlik listesi; her biri kilit altinda yeniden okunur).
     */
    @Query("""
            select a.id from ServiceAppointment a
            where a.status = com.beykent.servisrandevu.enums.AppointmentStatus.BEKLEMEDE
              and a.createdAt < :cutoff and a.appointmentDate > :now
              and exists (select u.id from AppUser u where u.customer = a.vehicle.customer and u.guest = true)
            order by a.createdAt""")
    List<Long> findGuestPendingIdsCreatedBefore(@Param("cutoff") LocalDateTime cutoff, @Param("now") LocalDateTime now,
                                                Pageable page);

    // ---------------- Istatistik ----------------

    /** Duruma gore randevu sayilari ([durum, adet]). */
    @Query("select a.status, count(a) from ServiceAppointment a group by a.status")
    List<Object[]> countGroupedByStatus();

    /** Tarih araliginda (iptal disi) randevu sayisi. */
    @Query("""
            select count(a) from ServiceAppointment a
            where a.appointmentDate >= :from and a.appointmentDate < :to
              and a.status <> com.beykent.servisrandevu.enums.AppointmentStatus.IPTAL""")
    long countBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** Tarih araliginda TAMAMLANAN islerin toplam tutari. */
    @Query("""
            select coalesce(sum(a.estimatedCost), 0) from ServiceAppointment a
            where a.status = com.beykent.servisrandevu.enums.AppointmentStatus.TAMAMLANDI
              and a.appointmentDate >= :from and a.appointmentDate < :to""")
    BigDecimal sumCompletedCost(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** Ustalarin (verilen tarihten itibaren) aktif is yuku ([ustaId, adet]). */
    @Query("""
            select a.mechanic.id, count(a) from ServiceAppointment a
            where a.mechanic is not null and a.status in :statuses and a.appointmentDate >= :from
            group by a.mechanic.id""")
    List<Object[]> countActiveByMechanic(@Param("statuses") Collection<AppointmentStatus> statuses,
                                         @Param("from") LocalDateTime from);

    /** Hatirlatma bekleyen onayli randevular ({@code from} <= saat < {@code to}); musteri ve usta ayni sorguda gelir. */
    @Query("""
            select a from ServiceAppointment a join fetch a.vehicle v join fetch v.customer left join fetch a.mechanic
            where a.status = com.beykent.servisrandevu.enums.AppointmentStatus.ONAYLANDI
              and a.reminderSentAt is null and a.appointmentDate >= :from and a.appointmentDate < :to""")
    List<ServiceAppointment> findDueForReminder(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
