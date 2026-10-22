package com.beykent.servisrandevu.service.impl;

import com.beykent.servisrandevu.dto.request.AppointmentItemRequest;
import com.beykent.servisrandevu.dto.response.AppointmentItemsResponse;
import com.beykent.servisrandevu.entity.AppointmentItem;
import com.beykent.servisrandevu.entity.ServiceAppointment;
import com.beykent.servisrandevu.enums.ItemStatus;
import com.beykent.servisrandevu.exception.BusinessRuleException;
import com.beykent.servisrandevu.exception.ResourceNotFoundException;
import com.beykent.servisrandevu.repository.AppointmentItemRepository;
import com.beykent.servisrandevu.repository.ServiceAppointmentRepository;
import com.beykent.servisrandevu.security.CurrentUser;
import com.beykent.servisrandevu.service.AppointmentItemService;
import com.beykent.servisrandevu.service.BookingPolicy;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Is kalemleri. Degistiren islemler randevu satirini kilitler ({@code findByIdForUpdate}): ayni anda gelen
 * "tamamla" ile "ek isi onayla" birbirini ezemez (tamamlama, bekleyen kalem varken reddedilir).
 */
@Service
@Transactional
public class AppointmentItemServiceImpl implements AppointmentItemService {

    private final ServiceAppointmentRepository appointmentRepository;
    private final AppointmentItemRepository itemRepository;
    private final CurrentUser currentUser;
    private final BookingPolicy bookingPolicy;

    public AppointmentItemServiceImpl(ServiceAppointmentRepository appointmentRepository,
                                      AppointmentItemRepository itemRepository,
                                      CurrentUser currentUser,
                                      BookingPolicy bookingPolicy) {
        this.appointmentRepository = appointmentRepository;
        this.itemRepository = itemRepository;
        this.currentUser = currentUser;
        this.bookingPolicy = bookingPolicy;
    }

    @Override
    @Transactional(readOnly = true)
    public AppointmentItemsResponse list(Long appointmentId) {
        accessible(appointmentRepository.findById(appointmentId), appointmentId);
        List<AppointmentItem> items = itemRepository.findByAppointmentIdOrderById(appointmentId);
        return new AppointmentItemsResponse(items.stream().map(AppointmentItemServiceImpl::toItem).toList(),
                total(items, ItemStatus.ONAYLANDI), total(items, ItemStatus.ONAY_BEKLIYOR));
    }

    @Override
    public AppointmentItemsResponse.Item add(Long appointmentId, AppointmentItemRequest request) {
        requireAdmin();
        ServiceAppointment appointment = openForChange(appointmentId);
        AppointmentItem item = itemRepository.save(AppointmentItem.builder()
                .appointment(appointment)
                .kind(request.getKind())
                .description(request.getDescription().trim())
                .amount(request.getAmount())
                .status(request.isRequiresApproval() ? ItemStatus.ONAY_BEKLIYOR : ItemStatus.ONAYLANDI)
                .build());
        return toItem(item);
    }

    @Override
    public void delete(Long appointmentId, Long itemId) {
        requireAdmin();
        openForChange(appointmentId);
        itemRepository.delete(itemOf(appointmentId, itemId));
    }

    @Override
    public AppointmentItemsResponse.Item decide(Long appointmentId, Long itemId, boolean approved) {
        if (currentUser.isAdmin()) {
            throw new AccessDeniedException("Ek iş kararını yalnızca aracın sahibi verebilir.");
        }
        openForChange(appointmentId);
        AppointmentItem item = itemOf(appointmentId, itemId);
        if (item.getStatus() != ItemStatus.ONAY_BEKLIYOR) {
            throw new BusinessRuleException("Bu kalem için karar zaten verilmiş.");
        }
        item.setStatus(approved ? ItemStatus.ONAYLANDI : ItemStatus.REDDEDILDI);
        item.setDecidedAt(bookingPolicy.now());
        return toItem(item);
    }

    // ---------------- yardimcilar ----------------

    /** Erisilebilir (sahiplik) ve sonuclanmamis randevuyu satir kilidiyle getirir. */
    private ServiceAppointment openForChange(Long appointmentId) {
        ServiceAppointment a = accessible(appointmentRepository.findByIdForUpdate(appointmentId), appointmentId);
        if (a.getStatus().isTerminal()) {
            throw new BusinessRuleException("Sonuçlanmış randevunun kalemleri değiştirilemez. Mevcut durum: " + a.getStatus());
        }
        return a;
    }

    /** Randevu yoksa VEYA baskasinin ise 404 (ServiceAppointmentServiceImpl ile ayni kural). */
    private ServiceAppointment accessible(Optional<ServiceAppointment> found, Long id) {
        ServiceAppointment a = found.orElseThrow(() -> new ResourceNotFoundException("Randevu", "id", id));
        if (!currentUser.isAdmin() && !Objects.equals(a.getVehicle().getCustomer().getId(), currentUser.customerId())) {
            throw new ResourceNotFoundException("Randevu", "id", id);
        }
        return a;
    }

    /** Kalem bu randevuya ait degilse 404 (baska randevunun kalemi bu yoldan acilmaz). */
    private AppointmentItem itemOf(Long appointmentId, Long itemId) {
        return itemRepository.findById(itemId)
                .filter(i -> i.getAppointment().getId().equals(appointmentId))
                .orElseThrow(() -> new ResourceNotFoundException("Kalem", "id", itemId));
    }

    private void requireAdmin() {
        if (!currentUser.isAdmin()) {
            throw new AccessDeniedException("Bu işlem için yönetici yetkisi gerekir.");
        }
    }

    private static BigDecimal total(List<AppointmentItem> items, ItemStatus status) {
        return items.stream().filter(i -> i.getStatus() == status).map(AppointmentItem::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static AppointmentItemsResponse.Item toItem(AppointmentItem i) {
        return new AppointmentItemsResponse.Item(i.getId(), i.getKind(), i.getDescription(), i.getAmount(), i.getStatus(),
                i.getCreatedAt(), i.getDecidedAt());
    }
}
