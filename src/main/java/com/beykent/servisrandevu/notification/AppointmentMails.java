package com.beykent.servisrandevu.notification;

import com.beykent.servisrandevu.config.SiteProperties;
import com.beykent.servisrandevu.entity.Customer;
import com.beykent.servisrandevu.entity.ServiceAppointment;
import com.beykent.servisrandevu.entity.Vehicle;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Randevu e-postalarinin metni (duz metin, Turkce). Islem icinde, iliskiler yuklu iken cagrilir; sonuc
 * {@link MailEvent} olarak yayinlanir ve islem tamamlaninca gonderilir.
 */
@Component
public class AppointmentMails {

    private static final Locale TR = Locale.forLanguageTag("tr-TR");
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMMM yyyy EEEE, HH:mm", TR);

    private final SiteProperties site;

    public AppointmentMails(SiteProperties site) {
        this.site = site;
    }

    public MailEvent approved(ServiceAppointment a) {
        StringBuilder b = intro(a, "randevunuz onaylandı.");
        if (a.getMechanic() != null) {
            b.append("Usta: ").append(a.getMechanic().getFirstName()).append(' ').append(a.getMechanic().getLastName()).append('\n');
        }
        if (a.getEstimatedCost() != null) {
            b.append("Tahmini ücret: ").append(money(a.getEstimatedCost())).append('\n');
        }
        return mail(a, "Randevunuz onaylandı", b);
    }

    public MailEvent reminder(ServiceAppointment a) {
        return mail(a, "Randevu hatırlatması", intro(a, "randevunuz yaklaşıyor."));
    }

    public MailEvent completed(ServiceAppointment a) {
        StringBuilder b = intro(a, "aracınızın servis işi tamamlandı, aracınız hazır.");
        if (a.getEstimatedCost() != null) {
            b.append("Ücret: ").append(money(a.getEstimatedCost())).append('\n');
        }
        return mail(a, "Aracınız hazır", b);
    }

    private StringBuilder intro(ServiceAppointment a, String what) {
        Customer c = a.getVehicle().getCustomer();
        Vehicle v = a.getVehicle();
        return new StringBuilder()
                .append("Merhaba ").append(c.getFirstName()).append(",\n\n")
                .append(v.getPlate()).append(" plakalı aracınız için ").append(what).append("\n\n")
                .append("Hizmet: ").append(a.getServiceType().label()).append('\n')
                .append("Tarih: ").append(WHEN.format(a.getAppointmentDate())).append('\n');
    }

    private MailEvent mail(ServiceAppointment a, String subject, StringBuilder b) {
        if (a.getAdminNote() != null) {
            b.append("Servis notu: ").append(a.getAdminNote()).append('\n');
        }
        b.append('\n').append(site.name());
        if (!site.address().isBlank()) {
            b.append('\n').append(site.address());
        }
        if (!site.phone().isBlank()) {
            b.append('\n').append(site.phone());
        }
        b.append("\n\nBu e-posta randevunuzla ilgili bilgilendirme amacıyla otomatik gönderilmiştir.");
        return new MailEvent(a.getVehicle().getCustomer().getEmail(), site.name() + ": " + subject, b.toString());
    }

    private static String money(BigDecimal v) {
        NumberFormat f = NumberFormat.getNumberInstance(TR);
        f.setMaximumFractionDigits(2);
        return f.format(v) + " ₺";
    }
}
