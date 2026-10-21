package com.beykent.servisrandevu.mapper;

import com.beykent.servisrandevu.dto.response.UserResponse;
import com.beykent.servisrandevu.entity.AppUser;
import com.beykent.servisrandevu.entity.Customer;

/**
 * Kullanici hesabi -> {@link UserResponse}. Parola ozeti asla yanita konmaz.
 * Musteri alanlari yonetici hesabinda (musteri profili yok) null kalir.
 */
public final class UserMapper {

    private UserMapper() {
    }

    public static UserResponse toResponse(AppUser user) {
        Customer c = user.getCustomer();
        return UserResponse.builder()
                .id(user.getId())
                .email(user.getEmail())
                .role(user.getRole())
                .customerId(c != null ? c.getId() : null)
                .firstName(c != null ? c.getFirstName() : null)
                .lastName(c != null ? c.getLastName() : null)
                .phone(c != null ? c.getPhone() : null)
                .address(c != null ? c.getAddress() : null)
                .guest(user.isGuest())
                .mustChangePassword(user.isMustChangePassword())
                .build();
    }
}
