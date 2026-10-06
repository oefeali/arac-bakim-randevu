package com.beykent.servisrandevu.service;

import com.beykent.servisrandevu.config.DemoProperties;
import com.beykent.servisrandevu.enums.AppointmentStatus;
import com.beykent.servisrandevu.exception.BusinessRuleException;
import com.beykent.servisrandevu.exception.DemoRestrictionException;
import com.beykent.servisrandevu.repository.ServiceAppointmentRepository;
import com.beykent.servisrandevu.repository.VehicleRepository;
import com.beykent.servisrandevu.security.CurrentUser;
import org.springframework.stereotype.Component;

/**
 * Misafir (demo) hesaplarina uygulanan sinirlar. Normal musteri/yonetici hesaplarinda hicbir kontrol calismaz.
 *
 * <ul>
 *     <li><b>Kapali islemler:</b> dosya yukleme (rastgele kisilerin sunucuya dosya koymasi), parola degistirme
 *         ve hesap silme (misafirin parolasi yoktur; hesap zaten sure dolunca silinir).</li>
 *     <li><b>Kotalar:</b> arac sayisi ve ayni anda aktif randevu sayisi; bir ziyaretci tum saatleri doldurup
 *         digerlerinin demosunu bozamasin.</li>
 * </ul>
 * Kural arayuzde de gizlenir, ama asil yaptirim buradadir (sunucu tarafi).
 */
@Component
public class GuestPolicy {

    private final CurrentUser currentUser;
    private final DemoProperties props;
    private final VehicleRepository vehicleRepository;
    private final ServiceAppointmentRepository appointmentRepository;

    public GuestPolicy(CurrentUser currentUser, DemoProperties props,
                       VehicleRepository vehicleRepository, ServiceAppointmentRepository appointmentRepository) {
        this.currentUser = currentUser;
        this.props = props;
        this.vehicleRepository = vehicleRepository;
        this.appointmentRepository = appointmentRepository;
    }

    /** Misafir ise {@link DemoRestrictionException} (403) firlatir. */
    public void forbidForGuest(String action) {
        if (currentUser.isGuest()) {
            throw new DemoRestrictionException("Demo (misafir) hesabında " + action + " kapalıdır. "
                    + "Tüm özellikler için ücretsiz bir hesap oluşturabilirsiniz.");
        }
    }

    /** Misafir arac kotasini astiysa {@link BusinessRuleException} (409) firlatir. */
    public void checkVehicleQuota(Long customerId) {
        if (currentUser.isGuest() && vehicleRepository.countByCustomerId(customerId) >= props.guestMaxVehicles()) {
            throw new BusinessRuleException(
                    "Demo hesabında en fazla %d araç eklenebilir.".formatted(props.guestMaxVehicles()));
        }
    }

    /** Misafir aktif randevu kotasini astiysa {@link BusinessRuleException} (409) firlatir. */
    public void checkAppointmentQuota(Long customerId) {
        if (currentUser.isGuest() && appointmentRepository.countByVehicleCustomerIdAndStatusIn(
                customerId, AppointmentStatus.ACTIVE) >= props.guestMaxActiveAppointments()) {
            throw new BusinessRuleException(
                    "Demo hesabında en fazla %d aktif randevu tutulabilir. Birini iptal edip yeniden deneyin."
                            .formatted(props.guestMaxActiveAppointments()));
        }
    }
}
