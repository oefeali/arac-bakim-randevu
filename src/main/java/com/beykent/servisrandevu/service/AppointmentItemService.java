package com.beykent.servisrandevu.service;

import com.beykent.servisrandevu.dto.request.AppointmentItemRequest;
import com.beykent.servisrandevu.dto.response.AppointmentItemsResponse;

/**
 * Randevu is kalemleri ve musterinin ek is onayi. Sahiplik randevuyla aynidir (baskasinin randevusu 404);
 * kalemi yalnizca yonetici ekler/siler, ek isi yalnizca randevunun sahibi musteri kararlar; sonuclanmis randevuda kalem degismez (409).
 */
public interface AppointmentItemService {

    AppointmentItemsResponse list(Long appointmentId);

    AppointmentItemsResponse.Item add(Long appointmentId, AppointmentItemRequest request);

    void delete(Long appointmentId, Long itemId);

    AppointmentItemsResponse.Item decide(Long appointmentId, Long itemId, boolean approved);
}
