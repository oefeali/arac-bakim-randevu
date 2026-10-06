package com.beykent.servisrandevu.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Randevu ZAMANLAMASINI serilestiren tek satirlik kilit tablosu.
 *
 * <p>"Once say, sonra ekle" (kapasite / arac / usta cakismasi) kontrolleri tek basina yaris durumuna aciktir:
 * ayni anda gelen iki istek ayni bos yeri gorup ikisi de ekler. Randevu zamanini degistiren islemler bu satiri
 * {@code SELECT ... FOR UPDATE} ile kilitler; kontrol + ekleme boylece tek tek, veritabani duzeyinde
 * (coklu sunucuda da gecerli) siralanir. Satir ({@code id = 1}) uygulama acilirken olusturulur.
 */
@Entity
@Table(name = "booking_lock")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class BookingLock {

    public static final long SINGLETON_ID = 1L;

    @Id
    private Long id;
}