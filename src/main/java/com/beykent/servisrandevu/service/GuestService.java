package com.beykent.servisrandevu.service;

import com.beykent.servisrandevu.dto.response.AuthResponse;

/**
 * Herkese acik demo icin "Misafir olarak dene" girisi.
 *
 * <p>Her ziyaretci icin <b>ayri</b>, gecici bir MUSTERI hesabi (yonetici degil) ve birkac ornek arac/randevu uretilir;
 * boylece ziyaretciler birbirinin verisini goremez. Hesaplar {@code app.demo.guest-ttl-hours} sonra silinir.
 */
public interface GuestService {

    /**
     * Yeni bir misafir hesabi acar ve oturum jetonunu dondurur.
     *
     * @param clientKey istemciyi ayirt eden anahtar (IP): saatlik oturum sayisini sinirlamak icin
     * @throws com.beykent.servisrandevu.exception.ResourceNotFoundException misafir girisi kapaliysa (404)
     * @throws com.beykent.servisrandevu.exception.TooManyRequestsException  IP siniri veya genel doluluk asildiysa (429)
     */
    AuthResponse startSession(String clientKey);

    /** Omru dolan misafir hesaplarini tum verileriyle siler; silinen hesap sayisini dondurur. */
    int purgeExpired();

    /**
     * Demoda servis tarafini "oynar": misafirlerin {@code app.demo.guest-auto-approve-seconds} once acilmis, saati henuz
     * gelmemis bekleyen taleplerini onaylar (bos usta, hizmete gore tahmini ucret, "Demo" ibareli not). Gercek musterilere
     * asla dokunmaz; misafirin yetkisini degistirmez.
     *
     * @return onaylanan talep sayisi
     */
    int autoApprovePending();
}
