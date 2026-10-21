package com.beykent.servisrandevu.service;

import com.beykent.servisrandevu.entity.ServiceAppointment;
import com.beykent.servisrandevu.enums.ServiceType;
import com.beykent.servisrandevu.repository.MechanicRepository;
import com.beykent.servisrandevu.repository.ServiceAppointmentRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Atolyenin doluluk resmi: kapasite, arac ve usta cakismasi isin kapladigi TUM dilimlerde hesaplanir.
 *
 * <p>Bitis saklanmaz; her isin dilimleri baslangic + hizmet turunden {@link BookingPolicy#occupiedSlots} ile uretilir.
 * Aday isler tek sorguyla gelir (baslangici en uzun isin suresi kadar geriden). Cagiran, yazmadan once
 * {@code booking_lock} kilidini almis olmalidir (kontrol + ekleme yarisi).
 */
@Component
public class WorkshopSchedule {

    private final ServiceAppointmentRepository appointments;
    private final MechanicRepository mechanics;
    private final BookingPolicy policy;

    public WorkshopSchedule(ServiceAppointmentRepository appointments, MechanicRepository mechanics, BookingPolicy policy) {
        this.appointments = appointments;
        this.mechanics = mechanics;
        this.policy = policy;
    }

    /** Bir dilimde ayni anda yurutulebilecek is sayisi: musait usta sayisi (en az 1). */
    public int capacity() {
        return (int) Math.max(1, mechanics.countByAvailableTrue());
    }

    /** {@code [from, to)} araligindaki dilimlere uzanabilecek tum aktif isler ({@code excludeId} haric; yeni kayit icin -1). */
    public Snapshot load(LocalDateTime from, LocalDateTime to, long excludeId) {
        List<Job> jobs = appointments.findActiveStartingBetween(from.minusDays(policy.lookbackDays()), to).stream()
                .filter(a -> a.getId() == null || a.getId() != excludeId)
                .map(this::toJob)
                .toList();
        return new Snapshot(jobs);
    }

    /** Verilen isin kaplayacagi dilimlerin cevresindeki doluluk. */
    public Snapshot around(List<LocalDateTime> slots, long excludeId) {
        return load(slots.get(0), slots.get(slots.size() - 1).plusMinutes(1), excludeId);
    }

    public List<LocalDateTime> slotsOf(LocalDateTime start, ServiceType type) {
        return policy.occupiedSlots(start, type);
    }

    private Job toJob(ServiceAppointment a) {
        // proxy uzerinden id okumak iliskiyi yuklemez
        Long vehicleId = a.getVehicle() == null ? null : a.getVehicle().getId();
        Long mechanicId = a.getMechanic() == null ? null : a.getMechanic().getId();
        return new Job(vehicleId, mechanicId, Set.copyOf(policy.occupiedSlots(a.getAppointmentDate(), a.getServiceType())));
    }

    record Job(Long vehicleId, Long mechanicId, Set<LocalDateTime> slots) {
        boolean overlaps(Collection<LocalDateTime> other) {
            return other.stream().anyMatch(slots::contains);
        }
    }

    /** Sorgulanan pencerenin doluluk resmi. */
    public static final class Snapshot {
        private final List<Job> jobs;

        Snapshot(List<Job> jobs) {
            this.jobs = jobs;
        }

        /** Verilen dilimlerden en kalabaliginda kac is var? */
        public int maxUsed(Collection<LocalDateTime> slots) {
            int max = 0;
            for (LocalDateTime s : slots) {
                max = Math.max(max, (int) jobs.stream().filter(j -> j.slots().contains(s)).count());
            }
            return max;
        }

        public boolean vehicleBusy(Long vehicleId, Collection<LocalDateTime> slots) {
            return jobs.stream().anyMatch(j -> Objects.equals(j.vehicleId(), vehicleId) && j.overlaps(slots));
        }

        public boolean mechanicBusy(Long mechanicId, Collection<LocalDateTime> slots) {
            return jobs.stream().anyMatch(j -> Objects.equals(j.mechanicId(), mechanicId) && j.overlaps(slots));
        }
    }
}
