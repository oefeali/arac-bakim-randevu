package com.beykent.servisrandevu.notification;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

/**
 * E-posta yalnizca islem BASARIYLA tamamlaninca (AFTER_COMMIT) ve ayri is parcaciginda gonderilir; geri alinan islem
 * e-posta gondermez. Veri yazilmaz (yalnizca olay yayinlanir), bu yuzden test islemsiz calisabilir.
 */
@SpringBootTest
@ActiveProfiles("test")
class MailAfterCommitTest {

    @MockitoBean MailNotifier notifier;
    @Autowired ApplicationEventPublisher events;
    @Autowired TransactionTemplate tx;

    @Test
    @DisplayName("commit edilen islemin e-postasi gonderilir, geri alinaninki gonderilmez")
    void sendsOnlyAfterCommit() {
        tx.executeWithoutResult(s -> events.publishEvent(new MailEvent("commit@example.com", "K", "G")));
        tx.executeWithoutResult(s -> {
            events.publishEvent(new MailEvent("rollback@example.com", "K", "G"));
            s.setRollbackOnly();
        });

        verify(notifier, timeout(3000)).send(argThat(m -> "commit@example.com".equals(m.to())));
        verify(notifier, after(300).never()).send(argThat(m -> "rollback@example.com".equals(m.to())));
    }
}
