package com.beykent.servisrandevu.config;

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
import com.beykent.servisrandevu.repository.AppUserRepository;
import com.beykent.servisrandevu.repository.CustomerRepository;
import com.beykent.servisrandevu.repository.MechanicRepository;
import com.beykent.servisrandevu.repository.ServiceAppointmentRepository;
import com.beykent.servisrandevu.repository.VehicleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Yerel gelistirme (h2) ve herkese acik demo (demo) profilleri icin ornek veri yukler; <b>mysql/uretimde calismaz</b>.
 * Demo profilinde {@code app.seed.demo-password} bostur: 3. adim (bilinen parolali hesaplar) atlanir.
 *
 * <ol>
 *     <li>Veritabani bossa musteri/arac/usta ornekleri ({@code seed.sql}).</li>
 *     <li>Randevu yoksa, <b>bugunun tarihine gore</b> ornek randevular uretir
 *         (gecmis tamamlananlar, bugun devam edenler, gelecek bekleyenler). Sabit tarihli SQL kullanilmaz;
 *         boylece ornek veri zamanla "gecmis" kalmaz.</li>
 *     <li>Hic musteri hesabi yoksa ilk uc ornek musteri icin giris hesabi olusturur
 *         (parola: {@code app.seed.demo-password}).</li>
 * </ol>
 * Kullanicinin kendi ekledigi kayitlar korunur: her adim yalnizca ilgili tablo bossa calisir.
 */
@Component
@Profile({"h2", "demo"})
@Order(2)
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    /** Giris hesabi olusturulacak ornek musterilerin e-postalari. */
    private static final List<String> DEMO_CUSTOMER_EMAILS =
            List.of("ahmet.yilmaz@example.com", "ayse.kaya@example.com", "mehmet.demir@example.com");

    /** Ornek randevu tanimi (mechanicId 0 = usta atanmamis). */
    private record Seed(int dayOffset, int hour, ServiceType type, AppointmentStatus status,
                        long vehicleId, long mechanicId, String description, String cost) {
    }

    private static final List<Seed> APPOINTMENTS = List.of(
            // --- gecmis ---
            new Seed(-21, 10, ServiceType.PERIYODIK_BAKIM, AppointmentStatus.TAMAMLANDI, 3, 1, "Yağ ve filtre değişimi", "3500"),
            new Seed(-14, 14, ServiceType.LASTIK, AppointmentStatus.TAMAMLANDI, 9, 4, "4 mevsim lastik değişimi", "9000"),
            new Seed(-10, 11, ServiceType.ARIZA, AppointmentStatus.IPTAL, 7, 0, "Klima soğutmuyor", "3000"),
            new Seed(-7, 9, ServiceType.MUAYENE, AppointmentStatus.TAMAMLANDI, 12, 5, "Egzoz emisyon ölçümü", "1800"),
            new Seed(-5, 15, ServiceType.KAPORTA, AppointmentStatus.TAMAMLANDI, 4, 2, "Sol çapraz çizik onarımı", "6500"),
            new Seed(-3, 13, ServiceType.PERIYODIK_BAKIM, AppointmentStatus.TAMAMLANDI, 1, 1, "Yağ ve filtre değişimi", "2500"),
            // --- bugun ---
            new Seed(0, 10, ServiceType.ARIZA, AppointmentStatus.DEVAM_EDIYOR, 11, 1, "Şanzıman arıza tespiti", "12000"),
            new Seed(0, 11, ServiceType.KAPORTA, AppointmentStatus.DEVAM_EDIYOR, 10, 2, "Ön tampon değişimi", "8000"),
            new Seed(0, 14, ServiceType.PERIYODIK_BAKIM, AppointmentStatus.ONAYLANDI, 6, 5, "60.000 km periyodik bakım", "5200"),
            // --- gelecek ---
            new Seed(1, 9, ServiceType.PERIYODIK_BAKIM, AppointmentStatus.BEKLEMEDE, 13, 0, "Genel bakım ve kontrol", null),
            new Seed(1, 10, ServiceType.LASTIK, AppointmentStatus.ONAYLANDI, 14, 4, "Yaz lastiği takımı", "7500"),
            new Seed(2, 11, ServiceType.MUAYENE, AppointmentStatus.BEKLEMEDE, 5, 0, "Muayene öncesi kontrol", null),
            new Seed(2, 14, ServiceType.ARIZA, AppointmentStatus.BEKLEMEDE, 2, 0, "Motor uyarı ışığı yanıyor", null),
            new Seed(3, 9, ServiceType.KAPORTA, AppointmentStatus.ONAYLANDI, 17, 2, "Boya rötuş işlemi", "5500"),
            new Seed(3, 11, ServiceType.ARIZA, AppointmentStatus.IPTAL, 18, 0, "Marş motoru sorunu", null),
            new Seed(4, 10, ServiceType.PERIYODIK_BAKIM, AppointmentStatus.BEKLEMEDE, 16, 0, "Elektrikli araç bakımı", null),
            new Seed(5, 15, ServiceType.LASTIK, AppointmentStatus.BEKLEMEDE, 8, 0, "Balans ve rot ayarı", null),
            new Seed(6, 11, ServiceType.ARIZA, AppointmentStatus.BEKLEMEDE, 15, 0, "Akü değişimi", null),
            new Seed(8, 13, ServiceType.PERIYODIK_BAKIM, AppointmentStatus.BEKLEMEDE, 1, 0, "Fren balata kontrolü", null)
    );

    /** Ornek is kalemleri (randevu aciklamasina gore): biri musteri onayi bekleyen ek is (ahmet.yilmaz'in araci). */
    private record ItemSeed(ItemKind kind, String description, String amount, ItemStatus status) {
    }

    private static final Map<String, List<ItemSeed>> ITEMS = Map.of(
            "Sol çapraz çizik onarımı", List.of(
                    new ItemSeed(ItemKind.ISCILIK, "Kaporta düzeltme ve boya işçiliği", "4000", ItemStatus.ONAYLANDI),
                    new ItemSeed(ItemKind.PARCA, "Boya ve vernik malzemesi", "2500", ItemStatus.ONAYLANDI)),
            "Ön tampon değişimi", List.of(
                    new ItemSeed(ItemKind.PARCA, "Ön tampon (orijinal)", "5200", ItemStatus.ONAYLANDI),
                    new ItemSeed(ItemKind.ISCILIK, "Söküm, takma ve boya", "2800", ItemStatus.ONAYLANDI)),
            "Boya rötuş işlemi", List.of(
                    new ItemSeed(ItemKind.ISCILIK, "Rötuş ve pasta cila işçiliği", "3500", ItemStatus.ONAYLANDI),
                    new ItemSeed(ItemKind.PARCA, "Boya malzemesi", "2000", ItemStatus.ONAYLANDI),
                    new ItemSeed(ItemKind.PARCA, "Ek iş: sağ ayna kapağı boyası", "900", ItemStatus.ONAY_BEKLIYOR)));

    private final DataSource dataSource;
    private final CustomerRepository customerRepository;
    private final VehicleRepository vehicleRepository;
    private final MechanicRepository mechanicRepository;
    private final ServiceAppointmentRepository appointmentRepository;
    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final String demoPassword;

    public DemoDataSeeder(DataSource dataSource,
                          CustomerRepository customerRepository,
                          VehicleRepository vehicleRepository,
                          MechanicRepository mechanicRepository,
                          ServiceAppointmentRepository appointmentRepository,
                          AppUserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          Clock clock,
                          @Value("${app.seed.demo-password:}") String demoPassword) {
        this.dataSource = dataSource;
        this.customerRepository = customerRepository;
        this.vehicleRepository = vehicleRepository;
        this.mechanicRepository = mechanicRepository;
        this.appointmentRepository = appointmentRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.demoPassword = demoPassword;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (demoPassword.isBlank()) {
            // demo profili: bilinen parolali hesap yok; ziyaretciler gecici misafir hesabiyla girer
            log.info("Herkese açık DEMO profili: örnek müşteri/araç/usta verisi yükleniyor; bilinen parolalı hesap oluşturulmuyor.");
        } else {
            log.warn("H2 GELİŞTİRME profili etkin: bilinen demo kimlik bilgileri kullanılıyor. "
                    + "Bu profili İNTERNETE AÇMAYIN; üretimde mysql profili + JWT_SECRET/APP_ADMIN_* ortam değişkenlerini kullanın.");
        }
        if (customerRepository.count() == 0) {
            try (Connection conn = dataSource.getConnection()) {
                ScriptUtils.executeSqlScript(conn, new ClassPathResource("seed.sql"));
            }
        }
        if (appointmentRepository.count() == 0) {
            seedAppointments();
        }
        seedDemoCustomerAccounts();
    }

    private void seedAppointments() {
        LocalDate today = LocalDate.now(clock);
        int created = 0;
        for (Seed s : APPOINTMENTS) {
            Optional<Vehicle> vehicle = vehicleRepository.findById(s.vehicleId());
            if (vehicle.isEmpty()) {
                continue; // ornek arac silinmisse atla
            }
            Mechanic mechanic = s.mechanicId() == 0 ? null : mechanicRepository.findById(s.mechanicId()).orElse(null);
            ServiceAppointment saved = appointmentRepository.save(ServiceAppointment.builder()
                    .appointmentDate(LocalDateTime.of(businessDay(today, s.dayOffset()), LocalTime.of(s.hour(), 0)))
                    .serviceType(s.type())
                    .status(s.status())
                    .description(s.description())
                    .estimatedCost(s.cost() == null ? null : new BigDecimal(s.cost()))
                    .vehicle(vehicle.get())
                    .mechanic(mechanic)
                    .build());
            for (ItemSeed i : ITEMS.getOrDefault(s.description(), List.of())) {
                saved.getItems().add(AppointmentItem.builder().appointment(saved).kind(i.kind()).description(i.description())
                        .amount(new BigDecimal(i.amount())).status(i.status()).build());
            }
            appointmentRepository.save(saved); // kalemler cascade ile yazilir
            created++;
        }
        log.info("Demo: {} örnek randevu oluşturuldu.", created);
    }

    /** Pazar (kapali gun) ise gecmiste bir gun geri, gelecekte bir gun ileri kaydirir. */
    private static LocalDate businessDay(LocalDate today, int offset) {
        LocalDate d = today.plusDays(offset);
        if (d.getDayOfWeek() == DayOfWeek.SUNDAY) {
            return offset < 0 ? d.minusDays(1) : d.plusDays(1);
        }
        return d;
    }

    private void seedDemoCustomerAccounts() {
        if (demoPassword.isBlank() || userRepository.countByRoleAndEnabledTrue(Role.CUSTOMER) > 0) {
            return;
        }
        for (String email : DEMO_CUSTOMER_EMAILS) {
            Optional<Customer> customer = customerRepository.findFirstByEmailIgnoreCase(email);
            if (customer.isPresent() && !userRepository.existsByEmail(email)) {
                userRepository.save(AppUser.builder()
                        .email(email)
                        .passwordHash(passwordEncoder.encode(demoPassword))
                        .role(Role.CUSTOMER)
                        .enabled(true)
                        .customer(customer.get())
                        .build());
            }
        }
        log.info("Demo: örnek müşteri hesapları oluşturuldu ({}).", String.join(", ", DEMO_CUSTOMER_EMAILS));
    }
}
