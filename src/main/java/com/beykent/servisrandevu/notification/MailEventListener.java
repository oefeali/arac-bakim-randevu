package com.beykent.servisrandevu.notification;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * E-postalari islem basariyla tamamlandiktan SONRA ve ayri bir is parcaciginda gonderir: geri alinan islem e-posta
 * gondermez, yavas SMTP HTTP yanitini bekletmez. Islem disinda yayinlanan olay yok sayilir (bilerek: her olay bir
 * veri degisikligine baglidir).
 */
@Component
public class MailEventListener {

    private final MailNotifier notifier;

    public MailEventListener(MailNotifier notifier) {
        this.notifier = notifier;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onMail(MailEvent mail) {
        notifier.send(mail);
    }
}
