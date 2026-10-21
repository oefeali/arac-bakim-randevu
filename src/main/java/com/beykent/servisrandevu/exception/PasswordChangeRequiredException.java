package com.beykent.servisrandevu.exception;

/** Gecici parolayla giris yapan kullanici parolasini degistirmeden diger islemleri yapamaz (403). */
public class PasswordChangeRequiredException extends RuntimeException {

    public PasswordChangeRequiredException() {
        super("Hesabınıza geçici parola ile giriş yaptınız. Devam etmek için önce parolanızı değiştirin.");
    }
}
