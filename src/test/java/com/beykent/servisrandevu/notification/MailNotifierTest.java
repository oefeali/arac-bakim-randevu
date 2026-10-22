package com.beykent.servisrandevu.notification;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** E-postanin tek cikis noktasi: SMTP yoksa yalnizca log, misafire asla, hata asla disari sizmaz. */
class MailNotifierTest {

    private final JavaMailSender sender = mock(JavaMailSender.class);

    private MailNotifier notifier(String host) {
        return new MailNotifier(() -> sender, host, "servis@example.com");
    }

    @Test
    @DisplayName("SMTP ayarli degilse gonderilmez (yalnizca loglanir)")
    void logsOnlyWithoutHost() {
        assertThat(notifier("").send(new MailEvent("ali@example.com", "Konu", "Govde"))).isFalse();
        verify(sender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    @DisplayName("SMTP ayarliysa alici, konu, govde ve gonderen dogru doldurulur")
    void sendsWithHost() {
        assertThat(notifier("smtp.example.com").send(new MailEvent("ali@example.com", "Konu", "Govde"))).isTrue();
        ArgumentCaptor<SimpleMailMessage> m = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(sender).send(m.capture());
        assertThat(m.getValue().getTo()).containsExactly("ali@example.com");
        assertThat(m.getValue().getSubject()).isEqualTo("Konu");
        assertThat(m.getValue().getText()).isEqualTo("Govde");
        assertThat(m.getValue().getFrom()).isEqualTo("servis@example.com");
    }

    @Test
    @DisplayName("misafir (.invalid) ve bos adreslere asla gonderilmez")
    void neverSendsToGuestOrBlank() {
        MailNotifier n = notifier("smtp.example.com");
        assertThat(n.send(new MailEvent("misafir-ab12@misafir.invalid", "Konu", "Govde"))).isFalse();
        assertThat(n.send(new MailEvent("X@MISAFIR.INVALID", "Konu", "Govde"))).isFalse();
        assertThat(n.send(new MailEvent(null, "Konu", "Govde"))).isFalse();
        assertThat(n.send(new MailEvent(" ", "Konu", "Govde"))).isFalse();
        verify(sender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    @DisplayName("SMTP hatasi yutulur: cagiran akis bozulmaz")
    void swallowsSmtpFailure() {
        doThrow(new MailSendException("baglanti reddedildi")).when(sender).send(any(SimpleMailMessage.class));
        assertThatCode(() -> assertThat(notifier("smtp.example.com")
                .send(new MailEvent("ali@example.com", "Konu", "Govde"))).isFalse()).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("log icin adres maskelenir")
    void masksAddress() {
        assertThat(MailNotifier.mask("ahmet.yilmaz@example.com")).isEqualTo("a***@example.com");
        assertThat(MailNotifier.mask("x")).isEqualTo("***");
    }
}
