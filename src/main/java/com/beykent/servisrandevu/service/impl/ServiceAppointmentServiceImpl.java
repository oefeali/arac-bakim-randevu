package com.beykent.servisrandevu.service.impl;

import com.beykent.servisrandevu.config.SiteProperties;
import com.beykent.servisrandevu.dto.request.AppointmentManageRequest;
import com.beykent.servisrandevu.dto.request.AppointmentStatusUpdateRequest;
import com.beykent.servisrandevu.dto.request.ServiceAppointmentRequest;
import com.beykent.servisrandevu.dto.response.PageResponse;
import com.beykent.servisrandevu.dto.response.ServiceAppointmentResponse;
import com.beykent.servisrandevu.dto.response.SlotsResponse;
import com.beykent.servisrandevu.entity.Mechanic;
import com.beykent.servisrandevu.entity.ServiceAppointment;
import com.beykent.servisrandevu.entity.Vehicle;
import com.beykent.servisrandevu.enums.AppointmentStatus;
import com.beykent.servisrandevu.exception.BusinessRuleException;
import com.beykent.servisrandevu.exception.DuplicateResourceException;
import com.beykent.servisrandevu.exception.ResourceNotFoundException;
import com.beykent.servisrandevu.mapper.ServiceAppointmentMapper;
import com.beykent.servisrandevu.repository.BookingLockRepository;
import com.beykent.servisrandevu.repository.MechanicRepository;
import com.beykent.servisrandevu.repository.ServiceAppointmentRepository;
import com.beykent.servisrandevu.repository.VehicleRepository;
import com.beykent.servisrandevu.repository.spec.ServiceAppointmentSpecifications;
import com.beykent.servisrandevu.security.CurrentUser;
import com.beykent.servisrandevu.service.BookingPolicy;
import com.beykent.servisrandevu.service.GuestPolicy;
import com.beykent.servisrandevu.service.ServiceAppointmentService;
import com.beykent.servisrandevu.notification.AppointmentMails;
import com.beykent.servisrandevu.util.IcsCalendar;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Servis randevusu is mantigi uygulamasi - sistemin is kurallarinin merkezi.
 *
 * <p>Uygulanan kurallar:
 * <ol>
 *     <li><b>Sahiplik:</b> musteri yalnizca kendi araclarinin randevularini gorur/olusturur/iptal eder;
 *         baskasinin randevusu {@code 404} verir. Yonetici hepsini yonetir.</li>
 *     <li><b>Politika:</b> gecmis/uzak tarih, kapali gun ve calisma saati disi randevu alinamaz ({@link BookingPolicy}).</li>
 *     <li><b>Cakisma:</b> ayni arac ayni saatte iki (IPTAL disi) randevu alamaz; <b>iptal edilen randevu saati serbest birakir</b>.</li>
 *     <li><b>Kapasite:</b> bir saat diliminde en fazla musait usta sayisi kadar randevu.</li>
 *     <li><b>Usta:</b> yalnizca musait usta atanir; ayni usta ayni saatte iki is alamaz; usta atanmadan is baslatilamaz.</li>
 *     <li>Randevu yalnizca BEKLEMEDE iken guncellenebilir; durum gecisleri {@code canTransitionTo} ile sinirlidir.</li>
 *     <li>Musteri yalnizca <b>iptal</b> edebilir (BEKLEMEDE/ONAYLANDI); ucret ve usta yalnizca yoneticidedir.</li>
 * </ol>
 * Durum degistiren metotlar satir kilidiyle ({@code SELECT ... FOR UPDATE}) calisir; ayni randevuya
 * es zamanli iki istek birbirini ezemez.
 */
@Service
@Transactional
public class ServiceAppointmentServiceImpl implements ServiceAppointmentService {

    /** Yeni kayitta "kendisi haric" filtresinin etkisiz kalmasi icin (hicbir id -1 degildir). */
    private static final long NO_EXCLUDE = -1L;

    /** Onayli randevuya bu kadar saat kala hatirlatma e-postasi. */
    private static final int REMINDER_HOURS = 24;

    /** Otomatik iptal edilen talebe musterinin gordugu aciklama. */
    static final String STALE_NOTE = "Randevu günü geçtiği hâlde onaylanmadığı için talep otomatik iptal edildi.";

    private final ServiceAppointmentRepository appointmentRepository;
    private final VehicleRepository vehicleRepository;
    private final MechanicRepository mechanicRepository;
    private final ServiceAppointmentMapper appointmentMapper;
    private final CurrentUser currentUser;
    private final BookingPolicy bookingPolicy;
    private final BookingLockRepository bookingLock;
    private final GuestPolicy guestPolicy;
    private final SiteProperties site;
    private final ApplicationEventPublisher events;
    private final AppointmentMails mails;

    public ServiceAppointmentServiceImpl(ServiceAppointmentRepository appointmentRepository,
                                         VehicleRepository vehicleRepository,
                                         MechanicRepository mechanicRepository,
                                         ServiceAppointmentMapper appointmentMapper,
                                         CurrentUser currentUser,
                                         BookingPolicy bookingPolicy,
                                         BookingLockRepository bookingLock,
                                         GuestPolicy guestPolicy,
                                         SiteProperties site,
                                         ApplicationEventPublisher events,
                                         AppointmentMails mails) {
        this.mails = mails;
        this.guestPolicy = guestPolicy;
        this.site = site;
        this.events = events;
        this.bookingLock = bookingLock;
        this.appointmentRepository = appointmentRepository;
        this.vehicleRepository = vehicleRepository;
        this.mechanicRepository = mechanicRepository;
        this.appointmentMapper = appointmentMapper;
        this.currentUser = currentUser;
        this.bookingPolicy = bookingPolicy;
    }

    // =========================================================
    //  Olustur / Oku
    // =========================================================

    @Override
    public ServiceAppointmentResponse create(ServiceAppointmentRequest request) {
        lockBookings(); // kontrol + ekleme tek tek siralanir (yaris durumu)
        Vehicle vehicle = findAccessibleVehicleOrThrow(request.getVehicleId());
        LocalDateTime date = request.getAppointmentDate();

        guestPolicy.checkAppointmentQuota(vehicle.getCustomer().getId()); // yalnizca misafir hesaplarinda calisir
        bookingPolicy.assertBookable(date);
        assertVehicleFree(vehicle.getId(), date, NO_EXCLUDE);
        assertCapacity(date, NO_EXCLUDE);

        ServiceAppointment appointment = appointmentMapper.toEntity(request);
        appointment.setVehicle(vehicle);
        appointment.setStatus(AppointmentStatus.BEKLEMEDE); // yeni randevu daima BEKLEMEDE baslar

        if (currentUser.isAdmin()) {
            appointment.setEstimatedCost(request.getEstimatedCost());
            applyMechanic(appointment, request.getMechanicId());
        } // musteri: ucret ve usta yok sayilir

        return appointmentMapper.toResponse(appointmentRepository.save(appointment));
    }

    @Override
    @Transactional(readOnly = true)
    public ServiceAppointmentResponse getById(Long id) {
        return appointmentMapper.toResponse(findAccessibleOrThrow(appointmentRepository.findById(id), id));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ServiceAppointmentResponse> getAll(Filter filter, Pageable pageable) {
        Specification<ServiceAppointment> spec = Specification.allOf(
                ServiceAppointmentSpecifications.ofCustomer(currentUser.isAdmin() ? null : currentUser.customerId()),
                ServiceAppointmentSpecifications.hasStatus(filter.status()),
                ServiceAppointmentSpecifications.onDate(filter.date()),
                ServiceAppointmentSpecifications.between(filter.from(), filter.to()),
                ServiceAppointmentSpecifications.forMechanic(filter.mechanicId()),
                ServiceAppointmentSpecifications.search(filter.q()));

        return PageResponse.of(appointmentRepository.findAll(spec, pageable), appointmentMapper::toResponse);
    }

    // =========================================================
    //  Guncelle
    // =========================================================

    @Override
    public ServiceAppointmentResponse update(Long id, ServiceAppointmentRequest request) {
        lockBookings(); // kilit sirasi: ONCE zamanlama kilidi, SONRA randevu satiri (kilitlenme/deadlock onlenir)
        ServiceAppointment appointment = findAccessibleOrThrow(appointmentRepository.findByIdForUpdate(id), id);

        // Is kurali: yalnizca BEKLEMEDE randevu guncellenebilir
        if (!appointment.getStatus().isEditable()) {
            throw new BusinessRuleException(
                    "Randevu yalnızca BEKLEMEDE durumundayken güncellenebilir. Mevcut durum: " + appointment.getStatus());
        }

        // Arac degisiyorsa yeni aracin da erisilebilir (musteri icin: kendi araci) olmasi gerekir
        Vehicle vehicle = appointment.getVehicle();
        if (request.getVehicleId() != null && !request.getVehicleId().equals(vehicle.getId())) {
            vehicle = findAccessibleVehicleOrThrow(request.getVehicleId());
        }

        LocalDateTime date = request.getAppointmentDate();
        boolean timeChanged = !date.equals(appointment.getAppointmentDate());
        boolean vehicleChanged = !vehicle.getId().equals(appointment.getVehicle().getId());
        if (timeChanged) {
            bookingPolicy.assertBookable(date);
            assertCapacity(date, id);
        }
        if (timeChanged || vehicleChanged) {
            assertVehicleFree(vehicle.getId(), date, id);
        }

        appointmentMapper.updateEntity(appointment, request);
        appointment.setVehicle(vehicle);

        if (currentUser.isAdmin()) {
            appointment.setEstimatedCost(request.getEstimatedCost());
            applyMechanic(appointment, request.getMechanicId());
        } else if (timeChanged && appointment.getMechanic() != null) {
            // musteri saati degistirdi: atanmis usta yeni saatte cakisiyorsa atama dusurulur
            Mechanic m = appointment.getMechanic();
            if (!m.isAvailable() || appointmentRepository.existsMechanicBusy(m.getId(), date, id)) {
                appointment.setMechanic(null);
            }
        }

        return appointmentMapper.toResponse(appointmentRepository.save(appointment));
    }

    @Override
    public ServiceAppointmentResponse updateStatus(Long id, AppointmentStatusUpdateRequest request) {
        if (currentUser.isAdmin() && request.getMechanicId() != null) {
            lockBookings(); // usta atamasi usta cakismasi kontrolu gerektirir
        }
        ServiceAppointment appointment = findAccessibleOrThrow(appointmentRepository.findByIdForUpdate(id), id);
        AppointmentStatus current = appointment.getStatus();
        AppointmentStatus target = request.getStatus();

        if (!currentUser.isAdmin()) {
            // Musteri yalnizca iptal edebilir; usta/ucret/not alanlari yoneticiye ozeldir
            if (target != AppointmentStatus.IPTAL) {
                throw new AccessDeniedException("Müşteri yalnızca randevusunu iptal edebilir.");
            }
            if (current != AppointmentStatus.BEKLEMEDE && current != AppointmentStatus.ONAYLANDI) {
                throw new BusinessRuleException(
                        "Devam eden veya sonuçlanmış randevu iptal edilemez. Mevcut durum: " + current);
            }
            // Onaylanan saat ustaya ayrilmistir: son anda iptal yerine servis aranmali
            int cutoff = bookingPolicy.cancelCutoffHours();
            if (current == AppointmentStatus.ONAYLANDI
                    && bookingPolicy.now().isAfter(appointment.getAppointmentDate().minusHours(cutoff))) {
                throw new BusinessRuleException(
                        "Onaylanmış randevu, saatine %d saatten az kala iptal edilemez. Lütfen servisi arayın.".formatted(cutoff));
            }
        }

        // Is kurali: durum gecisi mantikli olmali (or. TAMAMLANDI -> BEKLEMEDE yasak)
        if (!current.canTransitionTo(target)) {
            throw new BusinessRuleException("Geçersiz durum geçişi: %s -> %s".formatted(current, target));
        }

        // Zaman kurallari: gunu gecmis talep onaylanmaz (ayni gun serbest: musteri kapida olabilir);
        // "gelmedi" ancak randevu saati geldikten sonra denebilir
        LocalDateTime now = bookingPolicy.now();
        LocalDateTime date = appointment.getAppointmentDate();
        if (target == AppointmentStatus.ONAYLANDI && date.toLocalDate().isBefore(now.toLocalDate())) {
            throw new BusinessRuleException("Tarihi geçmiş randevu onaylanamaz. Tarihini güncelleyin veya iptal edin.");
        }
        if (target == AppointmentStatus.GELMEDI && date.isAfter(now)) {
            throw new BusinessRuleException("Randevu saati gelmeden 'Gelmedi' olarak işaretlenemez.");
        }

        if (currentUser.isAdmin()) {
            if (request.getMechanicId() != null) {
                applyMechanic(appointment, request.getMechanicId());
            }
            if (request.getEstimatedCost() != null) {
                appointment.setEstimatedCost(request.getEstimatedCost());
            }
            if (request.getAdminNote() != null) {
                appointment.setAdminNote(blankToNull(request.getAdminNote()));
            }
            if (target == AppointmentStatus.DEVAM_EDIYOR && appointment.getMechanic() == null) {
                throw new BusinessRuleException("Usta atanmadan iş başlatılamaz. Önce bir usta atayın.");
            }
        }

        appointment.setStatus(target);
        // e-posta islem tamamlaninca gider (MailEventListener); 24 saatten az kalmissa onay e-postasi hatirlatma yerine gecer
        if (target == AppointmentStatus.ONAYLANDI) {
            if (date.isBefore(now.plusHours(REMINDER_HOURS))) {
                appointment.setReminderSentAt(now);
            }
            events.publishEvent(mails.approved(appointment));
        } else if (target == AppointmentStatus.TAMAMLANDI) {
            events.publishEvent(mails.completed(appointment));
        }
        return appointmentMapper.toResponse(appointmentRepository.save(appointment));
    }

    @Override
    public ServiceAppointmentResponse manage(Long id, AppointmentManageRequest request) {
        requireAdmin();
        lockBookings();
        ServiceAppointment appointment = findAccessibleOrThrow(appointmentRepository.findByIdForUpdate(id), id);
        if (appointment.getStatus().isTerminal()) {
            throw new BusinessRuleException(
                    "Sonuçlanmış randevu düzenlenemez. Mevcut durum: " + appointment.getStatus());
        }
        applyMechanic(appointment, request.getMechanicId());
        appointment.setEstimatedCost(request.getEstimatedCost());
        appointment.setAdminNote(blankToNull(request.getAdminNote()));
        return appointmentMapper.toResponse(appointmentRepository.save(appointment));
    }

    // =========================================================
    //  Sil
    // =========================================================

    @Override
    public void delete(Long id) {
        requireAdmin();
        ServiceAppointment appointment = findAccessibleOrThrow(appointmentRepository.findByIdForUpdate(id), id);

        // Is kurali: yalnizca BEKLEMEDE veya IPTAL randevu silinebilir (tamamlanan/devam eden kayit korunur)
        AppointmentStatus status = appointment.getStatus();
        if (!status.isEditable() && status != AppointmentStatus.IPTAL) {
            throw new BusinessRuleException(
                    "Randevu yalnızca BEKLEMEDE veya IPTAL durumundayken silinebilir. Mevcut durum: " + status);
        }
        appointmentRepository.delete(appointment);
    }

    // =========================================================
    //  Saat dilimleri
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public SlotsResponse getSlots(LocalDate date, Long vehicleId) {
        LocalDate day = date != null ? date : bookingPolicy.now().toLocalDate();
        if (vehicleId != null) {
            findAccessibleVehicleOrThrow(vehicleId); // baskasinin araci icin bilgi sizdirma
        }

        int capacity = (int) Math.max(1, mechanicRepository.countByAvailableTrue());
        if (!bookingPolicy.isBusinessDay(day)) {
            return SlotsResponse.builder().date(day).open(false).capacity(capacity).slots(List.of()).build();
        }

        LocalDateTime dayStart = day.atStartOfDay();
        LocalDateTime dayEnd = day.plusDays(1).atStartOfDay();
        Map<LocalDateTime, Integer> taken = new HashMap<>();
        for (LocalDateTime t : appointmentRepository.findTakenDates(dayStart, dayEnd)) {
            taken.merge(t, 1, Integer::sum);
        }
        Set<LocalDateTime> vehicleTaken = vehicleId == null ? Set.of()
                : new HashSet<>(appointmentRepository.findVehicleTakenDates(vehicleId, dayStart, dayEnd));

        LocalDateTime now = bookingPolicy.now();
        LocalDateTime limit = now.plusDays(bookingPolicy.maxAdvanceDays());
        List<SlotsResponse.Slot> slots = new ArrayList<>();
        for (LocalTime time : bookingPolicy.slotTimes()) {
            LocalDateTime dt = day.atTime(time);
            int used = taken.getOrDefault(dt, 0);
            String reason = null;
            if (!dt.isAfter(now)) {
                reason = "GECMIS";
            } else if (dt.isAfter(limit)) {
                reason = "UZAK";
            } else if (vehicleTaken.contains(dt)) {
                reason = "ARAC_MESGUL";
            } else if (used >= capacity) {
                reason = "DOLU";
            }
            slots.add(SlotsResponse.Slot.builder()
                    .time(time.toString())
                    .available(reason == null)
                    .remaining(Math.max(0, capacity - used))
                    .reason(reason)
                    .build());
        }
        return SlotsResponse.builder().date(day).open(true).capacity(capacity).slots(slots).build();
    }

    @Override
    @Transactional(readOnly = true)
    public String calendar(Long id) {
        ServiceAppointment a = findAccessibleOrThrow(appointmentRepository.findById(id), id);
        AppointmentStatus status = a.getStatus();
        if (status != AppointmentStatus.BEKLEMEDE && status != AppointmentStatus.ONAYLANDI) {
            throw new BusinessRuleException("Yalnızca bekleyen veya onaylanmış randevu takvime eklenebilir. Mevcut durum: " + status);
        }
        Vehicle v = a.getVehicle();
        StringBuilder desc = new StringBuilder()
                .append("Araç: ").append(v.getBrand()).append(' ').append(v.getModel()).append(" (").append(v.getPlate()).append(')')
                .append("\nDurum: ").append(status == AppointmentStatus.ONAYLANDI ? "Onaylandı" : "Servis onayı bekleniyor");
        if (a.getMechanic() != null) {
            desc.append("\nUsta: ").append(a.getMechanic().getFirstName()).append(' ').append(a.getMechanic().getLastName());
        }
        if (a.getAdminNote() != null) {
            desc.append("\nServis notu: ").append(a.getAdminNote());
        }
        if (!site.phone().isBlank()) {
            desc.append("\nTelefon: ").append(site.phone());
        }
        return IcsCalendar.event(new IcsCalendar.Event(
                "appointment-" + a.getId() + "@autoservis",
                bookingPolicy.now().atZone(ZoneId.systemDefault()).toInstant(),
                a.getAppointmentDate(),
                a.getServiceType().durationMinutes(),
                a.getServiceType().label() + " — " + v.getPlate() + " (" + site.name() + ")",
                desc.toString(),
                site.address(),
                status == AppointmentStatus.ONAYLANDI));
    }

    @Override
    public int sendDueReminders() {
        LocalDateTime now = bookingPolicy.now();
        List<ServiceAppointment> due = appointmentRepository.findDueForReminder(now, now.plusHours(REMINDER_HOURS));
        for (ServiceAppointment a : due) {
            a.setReminderSentAt(now); // ayni randevuya ikinci kez gonderilmez
            events.publishEvent(mails.reminder(a));
        }
        return due.size();
    }

    @Override
    public int expireStalePending() {
        LocalDateTime now = bookingPolicy.now();
        return appointmentRepository.cancelStalePending(now.toLocalDate().atStartOfDay(), STALE_NOTE, now);
    }

    // =========================================================
    //  Yardimci metotlar
    // =========================================================

    /** Randevu zamanlamasini serilestirir (bkz. BookingLock). Islem sonuna kadar tutulur. */
    private void lockBookings() {
        bookingLock.lockSingleton();
    }

    private void requireAdmin() {
        if (!currentUser.isAdmin()) {
            throw new AccessDeniedException("Bu işlem için yönetici yetkisi gerekir.");
        }
    }

    /** Randevu yoksa VEYA baskasinin ise 404 (varligi sizdirilmaz). */
    private ServiceAppointment findAccessibleOrThrow(Optional<ServiceAppointment> found, Long id) {
        ServiceAppointment appointment = found.orElseThrow(() -> new ResourceNotFoundException("Randevu", "id", id));
        if (!currentUser.isAdmin()) {
            Long ownerId = appointment.getVehicle().getCustomer().getId();
            if (!Objects.equals(ownerId, currentUser.customerId())) {
                throw new ResourceNotFoundException("Randevu", "id", id);
            }
        }
        return appointment;
    }

    /** Arac yoksa VEYA baskasinin ise 404. */
    private Vehicle findAccessibleVehicleOrThrow(Long id) {
        Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Araç", "id", id));
        if (!currentUser.isAdmin() && !vehicle.getCustomer().getId().equals(currentUser.customerId())) {
            throw new ResourceNotFoundException("Araç", "id", id);
        }
        return vehicle;
    }

    /** Ayni arac ayni saatte iki randevu alamaz (IPTAL edilenler yer tutmaz). */
    private void assertVehicleFree(Long vehicleId, LocalDateTime date, long excludeId) {
        if (appointmentRepository.existsVehicleBusy(vehicleId, date, excludeId)) {
            throw new DuplicateResourceException(
                    "Bu araç için seçilen tarih/saatte zaten bir randevu var: " + date);
        }
    }

    /** Bir saat diliminde en fazla musait usta sayisi kadar randevu olabilir. */
    private void assertCapacity(LocalDateTime date, long excludeId) {
        long capacity = Math.max(1, mechanicRepository.countByAvailableTrue());
        if (appointmentRepository.countTakenAt(date, excludeId) >= capacity) {
            throw new BusinessRuleException("Seçilen saat dolu. Lütfen başka bir saat seçin.");
        }
    }

    /**
     * Usta atamasi (null = atamayi kaldir). Yeni bir ustaysa musait olmali ve ayni saatte baska
     * isi bulunmamalidir.
     */
    private void applyMechanic(ServiceAppointment appointment, Long mechanicId) {
        if (mechanicId == null) {
            appointment.setMechanic(null);
            return;
        }
        Mechanic mechanic = mechanicRepository.findById(mechanicId)
                .orElseThrow(() -> new ResourceNotFoundException("Usta", "id", mechanicId));
        Mechanic current = appointment.getMechanic();
        boolean changed = current == null || !current.getId().equals(mechanic.getId());
        // Musaitlik yalnizca YENI atamada aranir (zaten atanmis usta sonradan mesgul isaretlense de is korunur)
        if (changed && !mechanic.isAvailable()) {
            throw new BusinessRuleException(
                    "%s %s şu an müsait değil.".formatted(mechanic.getFirstName(), mechanic.getLastName()));
        }
        // Cakisma her zaman aranir: saat degismis olabilir
        long excludeId = appointment.getId() == null ? NO_EXCLUDE : appointment.getId();
        if (appointmentRepository.existsMechanicBusy(mechanic.getId(), appointment.getAppointmentDate(), excludeId)) {
            throw new DuplicateResourceException(
                    "%s %s bu saatte başka bir işte görevli.".formatted(mechanic.getFirstName(), mechanic.getLastName()));
        }
        appointment.setMechanic(mechanic);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
