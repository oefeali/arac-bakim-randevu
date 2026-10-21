package com.beykent.servisrandevu.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.function.Supplier;

/**
 * E-postanin TEK cikis noktasi.
 *
 * <ul>
 *     <li>{@code spring.mail.host} (MAIL_HOST) bossa hicbir sey gonderilmez; ileti loga yazilir (alici maskeli).</li>
 *     <li>{@code .invalid} uzantili adreslere (demo misafirleri: {@code @misafir.invalid}) asla gonderilmez.</li>
 *     <li>SMTP hatasi yutulur ve loglanir: bildirim hicbir zaman randevu/parola akisini bozmaz.</li>
 * </ul>
 */
@Component
public class MailNotifier {

    private static final Logger log = LoggerFactory.getLogger(MailNotifier.class);

    private final Supplier<JavaMailSender> sender;
    private final String host;
    private final String from;

    @Autowired
    public MailNotifier(ObjectProvider<JavaMailSender> sender,
                        @Value("${spring.mail.host:}") String host,
                        @Value("${app.mail.from:}") String from) {
        this((Supplier<JavaMailSender>) sender::getIfAvailable, host, from);
    }

    MailNotifier(Supplier<JavaMailSender> sender, String host, String from) {
        this.sender = sender;
        this.host = host == null ? "" : host.trim();
        this.from = from == null ? "" : from.trim();
    }

    /** SMTP ayarli mi (ayarli degilse iletiler yalnizca loglanir). */
    public boolean enabled() {
        return !host.isEmpty();
    }

    /** @return ileti SMTP'ye teslim edildiyse true (loglandi, atlandi veya hata olduysa false) */
    public boolean send(MailEvent mail) {
        String to = mail.to() == null ? "" : mail.to().trim();
        if (to.isEmpty() || to.toLowerCase(Locale.ROOT).endsWith(".invalid")) {
            log.debug("E-posta atlandi (gecersiz veya misafir adresi): {}", mail.subject());
            return false;
        }
        JavaMailSender s = enabled() ? sender.get() : null;
        if (s == null) {
            log.info("E-posta (SMTP ayarli degil, GONDERILMEDI) -> {} | {}\n{}", mask(to), mail.subject(), mail.body());
            return false;
        }
        try {
            SimpleMailMessage m = new SimpleMailMessage();
            if (!from.isEmpty()) {
                m.setFrom(from);
            }
            m.setTo(to);
            m.setSubject(mail.subject());
            m.setText(mail.body());
            s.send(m);
            log.info("E-posta gonderildi -> {} | {}", mask(to), mail.subject());
            return true;
        } catch (RuntimeException e) {
            log.warn("E-posta gonderilemedi -> {} | {} ({})", mask(to), mail.subject(), e.getClass().getSimpleName());
            return false;
        }
    }

    /** Log icin: "ahmet@example.com" -> "a***@example.com". */
    static String mask(String email) {
        int at = email.indexOf('@');
        return at < 1 ? "***" : email.charAt(0) + "***" + email.substring(at);
    }
}
