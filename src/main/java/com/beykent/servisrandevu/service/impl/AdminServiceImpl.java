package com.beykent.servisrandevu.service.impl;

import com.beykent.servisrandevu.dto.response.AdminStatsResponse;
import com.beykent.servisrandevu.dto.response.AdminUserResponse;
import com.beykent.servisrandevu.dto.response.PageResponse;
import com.beykent.servisrandevu.dto.response.ServiceAppointmentResponse;
import com.beykent.servisrandevu.entity.AppUser;
import com.beykent.servisrandevu.entity.Customer;
import com.beykent.servisrandevu.entity.Mechanic;
import com.beykent.servisrandevu.entity.ServiceAppointment;
import com.beykent.servisrandevu.entity.Vehicle;
import com.beykent.servisrandevu.enums.AppointmentStatus;
import com.beykent.servisrandevu.enums.Role;
import com.beykent.servisrandevu.exception.BusinessRuleException;
import com.beykent.servisrandevu.exception.ResourceNotFoundException;
import com.beykent.servisrandevu.mapper.ServiceAppointmentMapper;
import com.beykent.servisrandevu.repository.AppUserRepository;
import com.beykent.servisrandevu.repository.CustomerRepository;
import com.beykent.servisrandevu.repository.MechanicRepository;
import com.beykent.servisrandevu.repository.ServiceAppointmentRepository;
import com.beykent.servisrandevu.repository.VehicleRepository;
import com.beykent.servisrandevu.repository.spec.ServiceAppointmentSpecifications;
import com.beykent.servisrandevu.repository.spec.UserSpecifications;
import com.beykent.servisrandevu.security.CurrentUser;
import com.beykent.servisrandevu.service.AdminService;
import com.beykent.servisrandevu.service.BookingPolicy;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Yonetici paneli is mantigi. Tum metotlar yalnizca ADMIN rolune aciktir
 * (URL kurali + {@code @PreAuthorize} ile cift katmanli).
 */
@Service
@Transactional(readOnly = true)
@PreAuthorize("hasRole('ADMIN')")
public class AdminServiceImpl implements AdminService {

    /** "Yaklasan" muayene/bakim esigi (gun); arayuzdeki REMINDER_DAYS ile ayni. */
    static final int REMINDER_DAYS = 30;
    private static final int REMINDER_LIST_SIZE = 8;

    private final CustomerRepository customerRepository;
    private final VehicleRepository vehicleRepository;
    private final MechanicRepository mechanicRepository;
    private final ServiceAppointmentRepository appointmentRepository;
    private final AppUserRepository userRepository;
    private final ServiceAppointmentMapper appointmentMapper;
    private final BookingPolicy bookingPolicy;
    private final CurrentUser currentUser;

    public AdminServiceImpl(CustomerRepository customerRepository,
                            VehicleRepository vehicleRepository,
                            MechanicRepository mechanicRepository,
                            ServiceAppointmentRepository appointmentRepository,
                            AppUserRepository userRepository,
                            ServiceAppointmentMapper appointmentMapper,
                            BookingPolicy bookingPolicy,
                            CurrentUser currentUser) {
        this.customerRepository = customerRepository;
        this.vehicleRepository = vehicleRepository;
        this.mechanicRepository = mechanicRepository;
        this.appointmentRepository = appointmentRepository;
        this.userRepository = userRepository;
        this.appointmentMapper = appointmentMapper;
        this.bookingPolicy = bookingPolicy;
        this.currentUser = currentUser;
    }

    @Override
    public AdminStatsResponse getStats() {
        LocalDateTime now = bookingPolicy.now();
        LocalDate today = now.toLocalDate();
        LocalDateTime todayStart = today.atStartOfDay();
        LocalDateTime tomorrowStart = today.plusDays(1).atStartOfDay();
        LocalDateTime weekEnd = today.plusDays(7).atStartOfDay();
        LocalDateTime monthStart = today.withDayOfMonth(1).atStartOfDay();
        LocalDateTime nextMonthStart = monthStart.plusMonths(1);

        Map<AppointmentStatus, Long> byStatus = new EnumMap<>(AppointmentStatus.class);
        for (AppointmentStatus s : AppointmentStatus.values()) {
            byStatus.put(s, 0L); // hic kaydi olmayan durum da 0 olarak doner
        }
        for (Object[] row : appointmentRepository.countGroupedByStatus()) {
            byStatus.put((AppointmentStatus) row[0], (Long) row[1]);
        }

        Specification<ServiceAppointment> todaySpec = Specification.allOf(
                ServiceAppointmentSpecifications.onDate(today),
                ServiceAppointmentSpecifications.notCancelled());
        List<ServiceAppointmentResponse> schedule = appointmentRepository
                .findAll(todaySpec, Sort.by("appointmentDate"))
                .stream().map(appointmentMapper::toResponse).toList();

        Map<Long, Long> activeByMechanic = new HashMap<>();
        for (Object[] row : appointmentRepository.countActiveByMechanic(AppointmentStatus.ACTIVE, todayStart)) {
            activeByMechanic.put((Long) row[0], (Long) row[1]);
        }
        List<AdminStatsResponse.MechanicLoad> load = new ArrayList<>();
        for (Mechanic m : mechanicRepository.findAll()) {
            load.add(AdminStatsResponse.MechanicLoad.builder()
                    .mechanicId(m.getId())
                    .name(m.getFirstName() + " " + m.getLastName())
                    .available(m.isAvailable())
                    .activeAppointments(activeByMechanic.getOrDefault(m.getId(), 0L))
                    .build());
        }
        load.sort(Comparator.comparingLong(AdminStatsResponse.MechanicLoad::getActiveAppointments).reversed());

        BigDecimal revenue = appointmentRepository.sumCompletedCost(monthStart, nextMonthStart);
        List<AdminStatsResponse.VehicleReminder> reminders = vehicleReminders(today);

        return AdminStatsResponse.builder()
                .customers(customerRepository.count())
                .vehicles(vehicleRepository.count())
                .mechanics(mechanicRepository.count())
                .availableMechanics(mechanicRepository.countByAvailableTrue())
                .appointmentsByStatus(byStatus)
                .pendingApproval(byStatus.get(AppointmentStatus.BEKLEMEDE))
                .today(appointmentRepository.countBetween(todayStart, tomorrowStart))
                .next7Days(appointmentRepository.countBetween(todayStart, weekEnd))
                .monthCompletedRevenue(revenue == null ? BigDecimal.ZERO : revenue)
                .todaySchedule(schedule)
                .mechanicLoad(load)
                .vehicleReminders(reminders.stream().limit(REMINDER_LIST_SIZE).toList())
                .vehicleRemindersTotal(reminders.size())
                .build();
    }

    /** Muayenesi/bakimi {@link #REMINDER_DAYS} gun icinde dolan (gecikmisler dahil) araclar, en yakin tarih once. */
    private List<AdminStatsResponse.VehicleReminder> vehicleReminders(LocalDate today) {
        LocalDate limit = today.plusDays(REMINDER_DAYS);
        List<AdminStatsResponse.VehicleReminder> list = new ArrayList<>();
        for (Vehicle v : vehicleRepository.findDueForReminder(limit)) {
            LocalDate inspection = v.getInspectionDate();
            LocalDate service = v.getNextServiceDate();
            boolean inspectionFirst = inspection != null && !inspection.isAfter(limit)
                    && (service == null || service.isAfter(limit) || !inspection.isAfter(service));
            Customer c = v.getCustomer();
            list.add(AdminStatsResponse.VehicleReminder.builder()
                    .vehicleId(v.getId())
                    .plate(v.getPlate())
                    .customerName(c.getFirstName() + " " + c.getLastName())
                    .customerPhone(c.getPhone())
                    .kind(inspectionFirst ? "MUAYENE" : "BAKIM")
                    .dueDate(inspectionFirst ? inspection : service)
                    .build());
        }
        list.sort(Comparator.comparing(AdminStatsResponse.VehicleReminder::getDueDate));
        return list;
    }

    @Override
    public PageResponse<AdminUserResponse> getUsers(String q, Pageable pageable) {
        Specification<AppUser> spec = Specification.allOf(UserSpecifications.search(q));
        return PageResponse.of(userRepository.findAll(spec, pageable), this::toUserResponse);
    }

    @Override
    @Transactional
    public AdminUserResponse setUserEnabled(Long userId, boolean enabled) {
        AppUser user = userRepository.findWithCustomerById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Kullanıcı", "id", userId));
        if (!enabled) {
            if (user.getId().equals(currentUser.require().id())) {
                throw new BusinessRuleException("Kendi hesabınızı devre dışı bırakamazsınız.");
            }
            if (user.getRole() == Role.ADMIN && user.isEnabled()
                    && userRepository.countByRoleAndEnabledTrue(Role.ADMIN) <= 1) {
                throw new BusinessRuleException("Son aktif yönetici devre dışı bırakılamaz.");
            }
        }
        user.setEnabled(enabled);
        return toUserResponse(userRepository.save(user));
    }

    private AdminUserResponse toUserResponse(AppUser u) {
        Customer c = u.getCustomer();
        return AdminUserResponse.builder()
                .id(u.getId())
                .email(u.getEmail())
                .role(u.getRole())
                .enabled(u.isEnabled())
                .createdAt(u.getCreatedAt())
                .customerId(c != null ? c.getId() : null)
                .customerName(c != null ? c.getFirstName() + " " + c.getLastName() : null)
                .guest(u.isGuest())
                .build();
    }
}