package com.beykent.servisrandevu.repository;

import com.beykent.servisrandevu.entity.AppUser;
import com.beykent.servisrandevu.enums.Role;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Kullanici hesaplari veritabani erisim katmani.
 */
@Repository
public interface AppUserRepository extends JpaRepository<AppUser, Long>, JpaSpecificationExecutor<AppUser> {

    boolean existsByEmail(String email);

    boolean existsByRole(Role role);

    long countByRoleAndEnabledTrue(Role role);

    /** Kimlik dogrulamada her istekte kullanilir; musteri iliskisi tek sorguda gelir. */
    @Query("select u from AppUser u left join fetch u.customer where u.id = :id")
    Optional<AppUser> findWithCustomerById(@Param("id") Long id);

    @Query("select u from AppUser u left join fetch u.customer where u.email = :email")
    Optional<AppUser> findWithCustomerByEmail(@Param("email") String email);

    /** Su an var olan misafir hesabi sayisi (ust sinir denetimi). */
    long countByGuestTrue();

    /** Omru dolan misafir hesaplari (musteri profiliyle birlikte), en eskiden baslayarak. */
    @Query("select u from AppUser u left join fetch u.customer where u.guest = true and u.createdAt < :cutoff order by u.createdAt")
    List<AppUser> findExpiredGuests(@Param("cutoff") LocalDateTime cutoff, Pageable pageable);

    Optional<AppUser> findByCustomerId(Long customerId);

    /** Parola sifirlama jetonunun ozetiyle hesap (ozet benzersiz rastgele degerden uretilir). */
    Optional<AppUser> findByResetTokenHash(String resetTokenHash);

    void deleteByCustomerId(Long customerId);

    @Override
    @EntityGraph(attributePaths = "customer")
    Page<AppUser> findAll(Specification<AppUser> spec, Pageable pageable);
}
