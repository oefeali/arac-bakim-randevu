package com.beykent.servisrandevu.service.impl;

import com.beykent.servisrandevu.config.UploadStorage;
import com.beykent.servisrandevu.dto.request.ChangePasswordRequest;
import com.beykent.servisrandevu.dto.request.DeleteAccountRequest;
import com.beykent.servisrandevu.entity.Vehicle;
import com.beykent.servisrandevu.enums.AppointmentStatus;
import com.beykent.servisrandevu.repository.ServiceAppointmentRepository;
import com.beykent.servisrandevu.repository.VehicleRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import com.beykent.servisrandevu.dto.request.LoginRequest;
import com.beykent.servisrandevu.dto.request.ProfileUpdateRequest;
import com.beykent.servisrandevu.dto.request.RegisterRequest;
import com.beykent.servisrandevu.dto.response.AuthResponse;
import com.beykent.servisrandevu.dto.response.UserResponse;
import com.beykent.servisrandevu.entity.AppUser;
import com.beykent.servisrandevu.entity.Customer;
import com.beykent.servisrandevu.enums.Role;
import com.beykent.servisrandevu.exception.BusinessRuleException;
import com.beykent.servisrandevu.exception.DuplicateResourceException;
import com.beykent.servisrandevu.repository.AppUserRepository;
import com.beykent.servisrandevu.repository.CustomerRepository;
import com.beykent.servisrandevu.security.AuthUser;
import com.beykent.servisrandevu.security.CurrentUser;
import com.beykent.servisrandevu.security.JwtService;
import com.beykent.servisrandevu.security.LoginAttemptService;
import com.beykent.servisrandevu.mapper.UserMapper;
import com.beykent.servisrandevu.service.AuthService;
import com.beykent.servisrandevu.service.GuestPolicy;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * Kimlik dogrulama is mantigi.
 *
 * <p>Guvenlik notlari:
 * <ul>
 *     <li>Parola BCrypt ile ozetlenir, acik saklanmaz/loglanmaz.</li>
 *     <li>Giriste "kullanici yok" ile "parola yanlis" ayni mesaji ve benzer sureyi uretir
 *         (kullanici numaralandirma ve zamanlama sizintisi onlenir).</li>
 *     <li>Hatali denemeler {@link LoginAttemptService} ile sinirlanir.</li>
 * </ul>
 */
@Service
@Transactional
public class AuthServiceImpl implements AuthService {

    private static final String BAD_CREDENTIALS = "E-posta veya parola hatalı.";

    private final AppUserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginAttemptService loginAttempts;
    private final CurrentUser currentUser;
    private final ServiceAppointmentRepository appointmentRepository;
    private final VehicleRepository vehicleRepository;
    private final UploadStorage uploadStorage;
    private final GuestPolicy guestPolicy;

    /** Var olmayan kullanici icin de BCrypt karsilastirmasi yapmak (zamanlama esitleme) icin sahte ozet. */
    private final String dummyHash;

    public AuthServiceImpl(AppUserRepository userRepository,
                           CustomerRepository customerRepository,
                           PasswordEncoder passwordEncoder,
                           JwtService jwtService,
                           LoginAttemptService loginAttempts,
                           CurrentUser currentUser,
                           ServiceAppointmentRepository appointmentRepository,
                           VehicleRepository vehicleRepository,
                           UploadStorage uploadStorage,
                           GuestPolicy guestPolicy) {
        this.guestPolicy = guestPolicy;
        this.appointmentRepository = appointmentRepository;
        this.vehicleRepository = vehicleRepository;
        this.uploadStorage = uploadStorage;
        this.userRepository = userRepository;
        this.customerRepository = customerRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.loginAttempts = loginAttempts;
        this.currentUser = currentUser;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    @Override
    public AuthResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.getEmail());
        if (userRepository.existsByEmail(email) || customerRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("Bu e-posta ile zaten bir hesap var.");
        }
        Customer customer = customerRepository.save(Customer.builder()
                .firstName(request.getFirstName().trim())
                .lastName(request.getLastName().trim())
                .phone(request.getPhone())
                .email(email)
                .address(blankToNull(request.getAddress()))
                .build());

        AppUser user = userRepository.save(AppUser.builder()
                .email(email)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .role(Role.CUSTOMER)
                .enabled(true)
                .customer(customer)
                .build());
        return authResponse(user);
    }

    @Override
    public AuthResponse login(LoginRequest request, String clientKey) {
        String email = normalizeEmail(request.getEmail());
        String ipKey = email + "|" + clientKey;   // e-posta + IP
        String accountKey = email;                // hesap (IP'den bagimsiz tavan)
        loginAttempts.assertNotLocked(ipKey, accountKey);

        AppUser user = userRepository.findWithCustomerByEmail(email).orElse(null);
        boolean passwordOk = passwordEncoder.matches(request.getPassword(), user != null ? user.getPasswordHash() : dummyHash);
        if (user == null || !passwordOk) {
            loginAttempts.recordFailure(ipKey, accountKey);
            throw new BadCredentialsException(BAD_CREDENTIALS);
        }
        if (!user.isEnabled()) {
            throw new DisabledException("Hesabınız devre dışı bırakılmış. Lütfen servisle iletişime geçin.");
        }
        loginAttempts.reset(ipKey, accountKey);
        return authResponse(user);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse me() {
        return toUserResponse(loadCurrentUser());
    }

    @Override
    public UserResponse updateProfile(ProfileUpdateRequest request) {
        AppUser user = loadCurrentUser();
        Customer customer = user.getCustomer();
        if (customer == null) {
            throw new BusinessRuleException("Yönetici hesabının düzenlenecek bir müşteri profili yok.");
        }
        customer.setFirstName(request.getFirstName().trim());
        customer.setLastName(request.getLastName().trim());
        customer.setPhone(request.getPhone());
        customer.setAddress(blankToNull(request.getAddress()));
        customerRepository.save(customer);
        return toUserResponse(user);
    }

    @Override
    public void changePassword(ChangePasswordRequest request) {
        guestPolicy.forbidForGuest("parola değiştirme");
        AppUser user = loadCurrentUser();
        verifyPasswordOrFail(user, request.getCurrentPassword(), "Mevcut parola hatalı.");
        if (passwordEncoder.matches(request.getNewPassword(), user.getPasswordHash())) {
            throw new BusinessRuleException("Yeni parola mevcut parolayla aynı olamaz.");
        }
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.setMustChangePassword(false); // gecici parola kullanildi
        user.setResetTokenHash(null);      // acik sifirlama baglantisi da gecersiz olur
        user.setResetTokenExpiresAt(null);
        userRepository.save(user);
    }

    @Override
    public void deleteAccount(DeleteAccountRequest request) {
        guestPolicy.forbidForGuest("hesap silme (hesap zaten süre dolunca verileriyle birlikte silinir)");
        AppUser user = loadCurrentUser();
        Customer customer = user.getCustomer();
        if (customer == null) {
            throw new BusinessRuleException("Yönetici hesabı buradan silinemez.");
        }
        verifyPasswordOrFail(user, request.getPassword(), "Parola hatalı.");
        if (appointmentRepository.existsByVehicleCustomerIdAndStatusIn(customer.getId(), AppointmentStatus.ACTIVE)) {
            throw new BusinessRuleException(
                    "Aktif randevunuz varken hesabınızı silemezsiniz. Önce randevularınızı iptal edin veya tamamlanmasını bekleyin.");
        }
        List<String> photos = vehicleRepository.findByCustomerId(customer.getId(), Pageable.unpaged())
                .stream().map(Vehicle::getImageUrl).toList();
        userRepository.delete(user);
        customerRepository.delete(customer); // cascade: araclar + servis gecmisi
        // dosyalar YALNIZCA islem basariyla tamamlandiktan sonra silinir (geri alinirsa veri de dosya da kalir)
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    photos.forEach(uploadStorage::deleteQuietly);
                }
            });
        } else {
            photos.forEach(uploadStorage::deleteQuietly);
        }
    }

    // ---- yardimcilar ----

    /** Parola dogrulamasi; yanlis denemeler giris ile AYNI kilit mekanizmasina sayilir (calinmis jetonla parola tahmini onlenir). */
    private void verifyPasswordOrFail(AppUser user, String rawPassword, String message) {
        String key = "pw|" + user.getEmail();
        loginAttempts.assertNotLocked(key, key);
        if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            loginAttempts.recordFailure(key, key);
            throw new BusinessRuleException(message);
        }
        loginAttempts.reset(key, key);
    }

    private AppUser loadCurrentUser() {
        AuthUser auth = currentUser.require();
        return userRepository.findWithCustomerById(auth.id())
                .orElseThrow(() -> new BadCredentialsException("Hesap bulunamadı."));
    }

    private AuthResponse authResponse(AppUser user) {
        JwtService.IssuedToken token = jwtService.issue(user);
        return AuthResponse.builder()
                .token(token.value())
                .expiresAt(token.expiresAt())
                .user(toUserResponse(user))
                .build();
    }

    private static UserResponse toUserResponse(AppUser user) {
        return UserMapper.toResponse(user);
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}