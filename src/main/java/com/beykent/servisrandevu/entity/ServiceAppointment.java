package com.beykent.servisrandevu.entity;

import com.beykent.servisrandevu.enums.AppointmentStatus;
import com.beykent.servisrandevu.enums.ServiceType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Formula;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Servis randevusu varligi (sistemin merkezi varligi).
 *
 * <p>Iliskiler:
 * <ul>
 *     <li>{@link Vehicle} (N-1, zorunlu) - randevunun hangi araca ait oldugu</li>
 *     <li>{@link Mechanic} (N-1, opsiyonel) - atanan usta</li>
 * </ul>
 *
 * <p>{@code serviceType} ve {@code status} enum'lari {@code STRING} olarak
 * saklanir; bu sayede DB'deki degerler okunabilir ve enum sirasindan bagimsizdir.
 */
@Entity
@Table(name = "service_appointments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ServiceAppointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "appointment_date", nullable = false)
    private LocalDateTime appointmentDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "service_type", nullable = false, length = 30)
    private ServiceType serviceType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AppointmentStatus status;

    @Column(length = 500)
    private String description;

    /** Tahmini ucret. Para birimi icin ondalik hassasiyet onemli oldugundan BigDecimal. */
    @Column(name = "estimated_cost", precision = 10, scale = 2)
    private BigDecimal estimatedCost;

    /** Yoneticinin musteriye gorunen notu (or. "Parca siparis edildi"). */
    @Column(name = "admin_note", length = 500)
    private String adminNote;

    /** 24 saat kala hatirlatma e-postasinin uretildigi an; doluysa ikinci kez gonderilmez. */
    @Column(name = "reminder_sent_at")
    private LocalDateTime reminderSentAt;

    /** Kayit zamani (eski kayitlarda null olabilir). */
    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    /** Atanan usta opsiyoneldir (randevu olusturulurken bos birakilabilir). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mechanic_id")
    private Mechanic mechanic;

    /** Is kalemleri; randevu silinince (musteri/arac silme zinciri dahil) kalemleri de silinir. */
    @OneToMany(mappedBy = "appointment", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<AppointmentItem> items = new ArrayList<>();

    /** Nihai ucret: onayli kalemlerin toplami (kalem yoksa null). Randevu sorgusunda alt sorguyla gelir: listede N+1 yok. */
    @Formula("(select sum(i.amount) from appointment_items i where i.appointment_id = id and i.status = 'ONAYLANDI')")
    private BigDecimal finalCost;

    /** Musteri onayi bekleyen ek is sayisi. */
    @Formula("(select count(i.id) from appointment_items i where i.appointment_id = id and i.status = 'ONAY_BEKLIYOR')")
    private Integer pendingItemCount;
}
