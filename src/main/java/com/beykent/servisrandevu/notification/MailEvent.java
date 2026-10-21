package com.beykent.servisrandevu.notification;

/**
 * Gonderilecek e-posta. Icerik islem (transaction) icinde, veri yuklu iken uretilir; dinleyici yalnizca gonderir.
 *
 * @param to      alici (null, bos veya {@code .invalid} ise gonderilmez)
 * @param subject konu
 * @param body    duz metin govde
 */
public record MailEvent(String to, String subject, String body) {
}
