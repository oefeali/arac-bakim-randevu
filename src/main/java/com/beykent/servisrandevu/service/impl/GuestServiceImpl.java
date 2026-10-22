package com.beykent.servisrandevu.service.impl;

import com.beykent.servisrandevu.config.DemoProperties;
import com.beykent.servisrandevu.dto.response.AuthResponse;
import com.beykent.servisrandevu.entity.AppUser;
import com.beykent.servisrandevu.entity.AppointmentItem;
import com.beykent.servisrandevu.entity.Customer;
import com.beykent.servisrandevu.entity.Mechanic;
import com.beykent.servisrandevu.entity.ServiceAppointment;
import com.beykent.servisrandevu.entity.Vehicle;
import com.beykent.servisrandevu.enums.AppointmentStatus;
import com.beykent.servisrandevu.enums.ItemKind;
import com.beykent.servisrandevu.enums.ItemStatus;
import com.beykent.servisrandevu.enums.Role;
import com.beykent.servisrandevu.enums.ServiceType;
import com.beykent.servisrandevu.exception.ResourceNotFoundException;
import com.beykent.servisrandevu.exception.TooManyRequestsException;
import com.beykent.servisrandevu.mapper.UserMapper;
import com.beykent.servisrandevu.repository.AppUserRepository;
import com.beykent.servisrandevu.repository.AppointmentItemRepository;
import com.beykent.servisrandevu.repository.BookingLockRepository;
import com.beykent.servisrandevu.repository.CustomerRepository;
import com.beykent.servisrandevu.repository.MechanicRepository;
import com.beykent.servisrandevu.repository.ServiceAppointmentRepository;
import com.beykent.servisrandevu.repository.VehicleRepository;
import com.beykent.servisrandevu.security.JwtService;
import com.beykent.servisrandevu.security.RateLimiter;
import com.beykent.servisrandevu.service.BookingPolicy;
import com.beykent.servisrandevu.service.GuestService;
import com.beykent.servisrandevu.service.WorkshopSchedule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/**
 * Misafir (demo) hesaplari: olusturma, ornek veri uretme ve suresi dolanlari temizleme.
 *
 * <p>Guvenlik tasarimi:
 * <ul>
 *     <li>Hesap yalnizca {@link Role#CUSTOMER}; yonetici yetkisi hicbir kosulda verilmez.</li>
 *     <li>Parola 24 bayt rastgele degerdir ve hicbir yerde saklanmaz/gosterilmez: hesaba yalnizca bu yolla verilen
 *         jetonla girilebilir, parola tahmini mumkun degildir. E-posta {@code .invalid} (ayrilmis, hic cozumlenmeyen) uzantilidir.</li>
 *     <li>IP basina saatlik oturum siniri + es zamanli hesap tavani: veritabani ve CPU tuketimi sinirlidir.</li>
 *     <li>Ornek <b>gecmis</b> randevular ve (kapasite elverirse) tek bir gelecek randevu uretilir; gelecek randevu
 *         bir saat diliminde son bos yeri asla almaz.</li>
 * </ul>
 */
@Service
@Transactional
public class GuestServiceImpl implements GuestService {

    private static final Logger log = LoggerFactory.getLogger(GuestServiceImpl.class);

    private static final String EMAIL_DOMAIN = "@misafir.invalid";
    private static final String PLATE_LETTERS = "ABCDEFGHJKLMNPRSTUVYZ";
    private static final int[] PROVINCES = {34, 6, 35, 16, 41, 7};
    private static final int PURGE_BATCH = 200;
    private static final int SLOT_ATTEMPTS = 30;
    private static final long NO_EXCLUDE = -1L;
    private static final int APPROVE_BATCH = 50;

    /** Demo onayinda yazilan tahmini ucret; tanitim sayfasindaki fiyat araliklarinin icindedir (static/js/core.js SERVICES). */
    private static final Map<ServiceType, BigDecimal> DEMO_COST = Map.of(
            ServiceType.PERIYODIK_BAKIM, new BigDecimal("3500"),
            ServiceType.ARIZA, new BigDecimal("750"),
            ServiceType.LASTIK, new BigDecimal("1800"),
            ServiceType.KAPORTA, new BigDecimal("4500"),
            ServiceType.MUAYENE, new BigDecimal("1200"));

    /** Demo onayinda onerilen ek is (musteri onayi bekler). */
    private static final String DEMO_EXTRA_TEXT = "Ek iş önerisi: silecek süpürgesi takımı (yıpranmış)";
    private static final BigDecimal DEMO_EXTRA_AMOUNT = new BigDecimal("450");

    /** Ornek arac katalogu (gorseller static/img/cars altindaki ozgun SVG cizimlerdir). */
    private record CarModel(String brand, String model, int year, int mileage, String image) {
    }

    private static final List<CarModel> CARS = List.of(
            new CarModel("Toyota", "Corolla", 2021, 41000, "/img/cars/c09.svg"),
            new CarModel("Volkswagen", "Golf", 2019, 68000, "/img/cars/c07.svg"),
            new CarModel("BMW", "320i", 2020, 59000, "/img/cars/c03.svg"),
            new CarModel("Renault", "Clio", 2018, 104000, "/img/cars/c14.svg"),
            new CarModel("Honda", "Civic", 2020, 52000, "/img/cars/c11.svg"),
            new CarModel("Ford", "Focus", 2019, 77000, "/img/cars/c12.svg"),
            new CarModel("Audi", "A4", 2021, 36000, "/img/cars/c05.svg"),
            new CarModel("Hyundai", "i20", 2022, 24000, "/img/cars/c18.svg"),
            new CarModel("Fiat", "Egea", 2021, 47000, "/img/cars/c19.svg"),
            new CarModel("Tesla", "Model 3", 2023, 18000, "/img/cars/c16.svg"));

    private final DemoProperties props;
    private final AppUserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final VehicleRepository vehicleRepository;
    private final MechanicRepository mechanicRepository;
    private final ServiceAppointmentRepository appointmentRepository;
    private final BookingLockRepository bookingLock;
    private final BookingPolicy bookingPolicy;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RateLimiter rateLimiter;
    private final Clock clock;
    private final WorkshopSchedule schedule;
    private final AppointmentItemRepository itemRepository;
    private final SecureRandom random = new SecureRandom();

    public GuestServiceImpl(DemoProperties props,
                            AppUserRepository userRepository,
                            CustomerRepository customerRepository,
                            VehicleRepository vehicleRepository,
                            MechanicRepository mechanicRepository,
                            ServiceAppointmentRepository appointmentRepository,
                            BookingLockRepository bookingLock,
                            BookingPolicy bookingPolicy,
                            PasswordEncoder passwordEncoder,
                            JwtService jwtService,
                            RateLimiter rateLimiter,
                            Clock clock,
                            WorkshopSchedule schedule,
                            AppointmentItemRepository itemRepository) {
        this.itemRepository = itemRepository;
        this.schedule = schedule;
        this.props = props;
        this.userRepository = userRepository;
        this.customerRepository = customerRepository;
        this.vehicleRepository = vehicleRepository;
        this.mechanicRepository = mechanicRepository;
        this.appointmentRepository = appointmentRepository;
        this.bookingLock = bookingLock;
        this.bookingPolicy = bookingPolicy;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.rateLimiter = rateLimiter;
        this.clock = clock;
    }

    @Override
    public AuthResponse startSession(String clientKey) {
        if (!props.guestEnabled()) {
            throw new ResourceNotFoundException("İstenen kaynak bulunamadı.");
        }
        rateLimiter.hit("guest", clientKey, props.guestMaxPerHourPerIp(), Duration.ofHours(1));
        if (userRepository.countByGuestTrue() >= props.guestMaxActive()) {
            purgeExpired(); // yer acilmis olabilir
            if (userRepository.countByGuestTrue() >= props.guestMaxActive()) {
                throw new TooManyRequestsException(
                        "Demo şu an çok yoğun. Lütfen birkaç dakika sonra tekrar deneyin.", 120);
            }
        }

        String email = "misafir-" + HexFormat.of().formatHex(randomBytes(6)) + EMAIL_DOMAIN;
        Customer customer = customerRepository.save(Customer.builder()
                .firstName("Misafir")
                .lastName("Ziyaretçi")
                .phone("5550000000")
                .email(email)
                .address("Demo hesabı")
                .build());
        AppUser user = userRepository.save(AppUser.builder()
                .email(email)
                .passwordHash(passwordEncoder.encode(Base64.getEncoder().encodeToString(randomBytes(24))))
                .role(Role.CUSTOMER)
                .enabled(true)
                .guest(true)
                .customer(customer)
                .createdAt(LocalDateTime.now(clock))
                .build());
        seedSampleData(customer);

        Duration lifetime = Duration.ofMinutes(props.guestSessionMinutes());
        JwtService.IssuedToken token = jwtService.issue(user, lifetime);
        return AuthResponse.builder()
                .token(token.value())
                .expiresAt(token.expiresAt())
                .user(UserMapper.toResponse(user))
                .build();
    }

    @Override
    public int purgeExpired() {
        LocalDateTime cutoff = LocalDateTime.now(clock).minusHours(props.guestTtlHours());
        int total = 0;
        List<AppUser> batch;
        do {
            batch = userRepository.findExpiredGuests(cutoff, PageRequest.of(0, PURGE_BATCH));
            for (AppUser user : batch) {
                Customer customer = user.getCustomer();
                userRepository.delete(user);
                if (customer != null) {
                    customerRepository.delete(customer); // cascade: araclar + randevular
                }
            }
            userRepository.flush(); // silinenler sonraki sorguda gelmesin
            total += batch.size();
        } while (batch.size() == PURGE_BATCH);
        if (total > 0) {
            log.info("Demo: süresi dolan {} misafir hesabı silindi.", total);
        }
        return total;
    }

    @Override
    public int autoApprovePending() {
        if (!props.guestEnabled() || props.guestAutoApproveSeconds() < 0) {
            return 0;
        }
        LocalDateTime now = LocalDateTime.now(clock);
        List<Long> ids = appointmentRepository.findGuestPendingIdsCreatedBefore(
                now.minusSeconds(props.guestAutoApproveSeconds()), now, PageRequest.of(0, APPROVE_BATCH));
        if (ids.isEmpty()) {
            return 0;
        }
        bookingLock.lockSingleton(); // usta cakismasi denetimi normal atama akisiyla ayni kilit altinda
        List<Mechanic> mechanics = mechanicRepository.findAll().stream().filter(Mechanic::isAvailable).toList();
        int approved = 0;
        for (Long id : ids) {
            // satir kilidiyle yeniden oku: misafir tam bu anda iptal ettiyse onay iptali ezmesin
            ServiceAppointment a = appointmentRepository.findByIdForUpdate(id).orElse(null);
            if (a == null || a.getStatus() != AppointmentStatus.BEKLEMEDE) {
                continue;
            }
            // isin tum dilimlerinde bos ustalar; hizmete uygun uzmanlik once (yoksa herhangi bos usta)
            List<LocalDateTime> slots = schedule.slotsOf(a.getAppointmentDate(), a.getServiceType());
            WorkshopSchedule.Snapshot load = schedule.around(slots, a.getId());
            Mechanic mechanic = mechanics.stream()
                    .filter(m -> !load.mechanicBusy(m.getId(), slots))
                    .min(Comparator.comparing((Mechanic m) -> !a.getServiceType().matchesSpecialization(m.getSpecialization())))
                    .orElse(null);
            a.setMechanic(mechanic);
            a.setEstimatedCost(DEMO_COST.get(a.getServiceType()));
            a.setAdminNote(mechanic == null
                    ? "Talebiniz onaylandı; ustanız randevu günü atanacak. (Demo: bu onay otomatik verildi.)"
                    : "Talebiniz onaylandı, ustanız %s %s. Aracınızı randevu saatinde bekliyoruz. Ek iş önerimiz onayınızı bekliyor. (Demo: bu onay otomatik verildi.)"
                            .formatted(mechanic.getFirstName(), mechanic.getLastName()));
            a.setStatus(AppointmentStatus.ONAYLANDI);
            appointmentRepository.saveAndFlush(a); // sonraki talebin usta cakismasi sorgusu bu atamayi gorsun
            // ziyaretci kalem dokumunu ve ek is onayini da gorsun
            itemRepository.save(AppointmentItem.builder().appointment(a).kind(ItemKind.ISCILIK)
                    .description(a.getServiceType().label() + " işçiliği").amount(a.getEstimatedCost()).status(ItemStatus.ONAYLANDI).build());
            itemRepository.save(AppointmentItem.builder().appointment(a).kind(ItemKind.PARCA)
                    .description(DEMO_EXTRA_TEXT).amount(DEMO_EXTRA_AMOUNT).status(ItemStatus.ONAY_BEKLIYOR).build());
            approved++;
        }
        return approved;
    }

    // ---- ornek veri ----

    private void seedSampleData(Customer customer) {
        List<CarModel> pool = new ArrayList<>(CARS);
        Collections.shuffle(pool, random);
        Vehicle first = saveVehicle(customer, pool.get(0));
        Vehicle second = saveVehicle(customer, pool.get(1));
        LocalDate today = LocalDate.now(clock);
        // hatirlatici demoda bos gorunmesin: biri yaklasan muayene, digeri km'si yaklasan bakim
        first.setInspectionDate(today.plusDays(18));
        second.setNextServiceDate(today.plusDays(75));
        second.setNextServiceMileage(second.getMileage() + 600);

        List<Mechanic> mechanics = mechanicRepository.findAll().stream().filter(Mechanic::isAvailable).toList();
        saveAppointment(first, ServiceType.PERIYODIK_BAKIM, AppointmentStatus.TAMAMLANDI,
                "Yağ ve filtre değişimi", "3500", pastBusinessDay(today, 21), 10, anyOf(mechanics));
        saveAppointment(second, ServiceType.LASTIK, AppointmentStatus.TAMAMLANDI,
                "4 mevsim lastik değişimi", "8200", pastBusinessDay(today, 12), 14, anyOf(mechanics));
        saveAppointment(second, ServiceType.ARIZA, AppointmentStatus.IPTAL,
                "Klima soğutmuyor", null, pastBusinessDay(today, 6), 11, null);
        seedUpcoming(first, today);
    }

    private Vehicle saveVehicle(Customer customer, CarModel car) {
        return vehicleRepository.save(Vehicle.builder()
                .plate(uniquePlate())
                .brand(car.brand())
                .model(car.model())
                .modelYear(car.year())
                .mileage(car.mileage())
                .imageUrl(car.image())
                .customer(customer)
                .build());
    }

    /** Il kodu + 2 harf + 3 rakam; benzersiz plaka bulunana kadar dener. */
    private String uniquePlate() {
        for (int i = 0; i < 50; i++) {
            String plate = "%02d %s%s %03d".formatted(
                    PROVINCES[random.nextInt(PROVINCES.length)],
                    PLATE_LETTERS.charAt(random.nextInt(PLATE_LETTERS.length())),
                    PLATE_LETTERS.charAt(random.nextInt(PLATE_LETTERS.length())),
                    100 + random.nextInt(900));
            if (!vehicleRepository.existsByPlate(plate)) {
                return plate;
            }
        }
        // cok dusuk olasilik: uzun rastgele sonek (plaka sutunu 20 karakter)
        return "34 MSF " + HexFormat.of().formatHex(randomBytes(3)).toUpperCase();
    }

    /**
     * Gelecege tek bir BEKLEMEDE randevu koyar (ziyaretci "iptal et" gibi islemleri hemen gorsun).
     * Bir saat diliminde son bos yeri almaz; uygun dilim bulunamazsa hic eklenmez.
     */
    private void seedUpcoming(Vehicle vehicle, LocalDate today) {
        bookingLock.lockSingleton(); // kapasite sayimi ve ekleme normal randevu akisiyla ayni kilit altinda
        long capacity = schedule.capacity();
        List<LocalTime> slots = bookingPolicy.slotTimes();
        if (slots.isEmpty()) {
            return;
        }
        for (int attempt = 0; attempt < SLOT_ATTEMPTS; attempt++) {
            LocalDate day = today.plusDays(1 + random.nextInt(10));
            if (!bookingPolicy.isBusinessDay(day)) {
                continue;
            }
            LocalDateTime when = day.atTime(slots.get(random.nextInt(slots.size())));
            List<LocalDateTime> occupied = schedule.slotsOf(when, ServiceType.MUAYENE);
            if (schedule.around(occupied, NO_EXCLUDE).maxUsed(occupied) >= capacity - 1) {
                continue;
            }
            appointmentRepository.save(ServiceAppointment.builder()
                    .appointmentDate(when)
                    .serviceType(ServiceType.MUAYENE)
                    .status(AppointmentStatus.BEKLEMEDE)
                    .description("Muayene öncesi genel kontrol")
                    .vehicle(vehicle)
                    .build());
            return;
        }
    }

    private void saveAppointment(Vehicle vehicle, ServiceType type, AppointmentStatus status, String description,
                                 String cost, LocalDate day, int hour, Mechanic mechanic) {
        appointmentRepository.save(ServiceAppointment.builder()
                .appointmentDate(day.atTime(hour, 0))
                .serviceType(type)
                .status(status)
                .description(description)
                .estimatedCost(cost == null ? null : new BigDecimal(cost))
                .vehicle(vehicle)
                .mechanic(mechanic)
                .build());
    }

    /** {@code daysAgo} gun oncesi; kapali gune (Pazar) denk gelirse bir gun geri kaydirir. */
    private LocalDate pastBusinessDay(LocalDate today, int daysAgo) {
        LocalDate d = today.minusDays(daysAgo);
        while (!bookingPolicy.isBusinessDay(d)) {
            d = d.minusDays(1);
        }
        return d;
    }

    private Mechanic anyOf(List<Mechanic> mechanics) {
        return mechanics.isEmpty() ? null : mechanics.get(random.nextInt(mechanics.size()));
    }

    private byte[] randomBytes(int n) {
        byte[] b = new byte[n];
        random.nextBytes(b);
        return b;
    }
}
