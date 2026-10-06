package com.beykent.servisrandevu.mapper;

import com.beykent.servisrandevu.dto.request.CustomerRequest;
import com.beykent.servisrandevu.dto.response.CustomerResponse;
import com.beykent.servisrandevu.entity.Customer;
import org.springframework.stereotype.Component;

/**
 * Customer <-> DTO donusturucusu.
 *
 * <p>Tasarim notu: MapStruct yerine manuel mapper secildi. Boylece donusum mantigi
 * tam kontrol altinda, ek annotation-processor yapilandirmasi olmadan ve okunabilir kalir.
 */
@Component
public class CustomerMapper {

    /** Request -> yeni Entity (id ve iliskiler haric). */
    public Customer toEntity(CustomerRequest request) {
        return Customer.builder()
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .phone(request.getPhone())
                .email(normalizeEmail(request.getEmail()))
                .address(request.getAddress())
                .build();
    }

    /** Var olan entity'yi request ile gunceller (id ve araclar korunur). */
    public void updateEntity(Customer entity, CustomerRequest request) {
        entity.setFirstName(request.getFirstName());
        entity.setLastName(request.getLastName());
        entity.setPhone(request.getPhone());
        entity.setEmail(normalizeEmail(request.getEmail()));
        entity.setAddress(request.getAddress());
    }

    /**
     * Entity -> Response. Arac sayisi disaridan verilir: liste sorgularinda tum musteriler icin
     * tek bir toplu sorguyla hesaplanir (her musteri icin ayri sorgu / N+1 olmaz).
     */
    public CustomerResponse toResponse(Customer entity, long vehicleCount) {
        return CustomerResponse.builder()
                .id(entity.getId())
                .firstName(entity.getFirstName())
                .lastName(entity.getLastName())
                .phone(entity.getPhone())
                .email(entity.getEmail())
                .address(entity.getAddress())
                .vehicleCount(vehicleCount)
                .build();
    }

    /** Bos e-postayi null'a, dolu e-postayi kucuk harfe cevirir. */
    static String normalizeEmail(String email) {
        return email == null || email.isBlank() ? null : email.trim().toLowerCase(java.util.Locale.ROOT);
    }
}