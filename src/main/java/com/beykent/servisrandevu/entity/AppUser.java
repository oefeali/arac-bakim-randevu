package com.beykent.servisrandevu.entity;

import com.beykent.servisrandevu.enums.Role;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Sisteme giris yapan kullanici hesabi.
 *
 * <p>Bir {@link Role#CUSTOMER} hesabi tam olarak bir {@link Customer} profiline baglidir;
 * {@link Role#ADMIN} hesabinin musteri profili yoktur. Parola asla acik saklanmaz
 * (BCrypt ozeti). Tablo adi {@code users}'dir cunku {@code user} bircok veritabaninda ayrilmis kelimedir.
 */
@Entity
@Table(
        name = "users",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_user_email", columnNames = "email"),
                @UniqueConstraint(name = "uk_user_customer", columnNames = "customer_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Giris adi. Kucuk harfe cevrilerek saklanir (buyuk/kucuk harf duyarsiz benzersizlik). */
    @Column(nullable = false, length = 100)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    /** Devre disi birakilan hesap giris yapamaz ve mevcut jetonlari gecersiz olur. */
    @Column(nullable = false)
    private boolean enabled;

    /**
     * Herkese acik demoda "Misafir olarak dene" ile olusan gecici hesap. Yalnizca MUSTERI yetkisindedir,
     * parolasi rastgeledir (kimse bilmez) ve {@code createdAt + app.demo.guest-ttl-hours} sonra tum verisiyle silinir.
     * Mevcut veritabanlari yukseltilirken sutun {@code false} varsayilanla eklenir.
     */
    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean guest;

    /**
     * Yonetici gecici parola verdi: kullanici parolasini degistirene kadar yalnizca profil okuma ve parola degistirme
     * yapabilir ({@code PasswordChangeRequiredInterceptor}). Mevcut veritabanlarinda {@code false} varsayilanla eklenir.
     */
    @Column(name = "must_change_password", nullable = false, columnDefinition = "boolean default false")
    private boolean mustChangePassword;

    /** Parola sifirlama jetonunun SHA-256 ozeti (hex). Jetonun kendisi asla saklanmaz; kullanilinca silinir. */
    @Column(name = "reset_token_hash", length = 64)
    private String resetTokenHash;

    @Column(name = "reset_token_expires_at")
    private LocalDateTime resetTokenExpiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /** Yalnizca CUSTOMER rolunde dolu. */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id")
    private Customer customer;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
