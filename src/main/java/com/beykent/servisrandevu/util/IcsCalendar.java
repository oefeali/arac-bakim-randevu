package com.beykent.servisrandevu.util;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/**
 * Tek etkinlikli iCalendar (RFC 5545) dosyasi uretir: "Takvime ekle".
 *
 * <p>Randevu saatleri isletmenin duvar saatidir; dosyaya {@code TZID=Europe/Istanbul} ile yerel saat yazilir ve RFC'nin
 * istedigi {@code VTIMEZONE} eklenir (Turkiye 2016'dan beri yaz saati uygulamaz: sabit +03:00). Satir sonlari CRLF,
 * metinler kacislanir (kullanici metni yeni alan/satir acamaz), satirlar 75 oktette katlanir.
 */
public final class IcsCalendar {

    private static final String CRLF = "\r\n";
    private static final String TZID = "Europe/Istanbul";
    private static final DateTimeFormatter LOCAL = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");
    private static final DateTimeFormatter UTC = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);

    private IcsCalendar() {
    }

    /**
     * @param uid         kalici benzersiz kimlik (ayni randevu tekrar eklenirse takvim gunceller)
     * @param stamp       dosyanin uretildigi an (DTSTAMP)
     * @param start       yerel baslangic (Europe/Istanbul)
     * @param minutes     sure (dakika)
     * @param description null olabilir
     * @param location    null/bos ise yazilmaz
     * @param confirmed   true: CONFIRMED, false: TENTATIVE (onay bekleyen)
     */
    public record Event(String uid, Instant stamp, LocalDateTime start, int minutes, String summary,
                        String description, String location, boolean confirmed) {
    }

    public static String event(Event e) {
        StringBuilder sb = new StringBuilder();
        line(sb, "BEGIN:VCALENDAR");
        line(sb, "VERSION:2.0");
        line(sb, "PRODID:-//AutoServis//Randevu//TR");
        line(sb, "CALSCALE:GREGORIAN");
        line(sb, "METHOD:PUBLISH");
        line(sb, "BEGIN:VTIMEZONE");
        line(sb, "TZID:" + TZID);
        line(sb, "BEGIN:STANDARD");
        line(sb, "DTSTART:19700101T000000");
        line(sb, "TZOFFSETFROM:+0300");
        line(sb, "TZOFFSETTO:+0300");
        line(sb, "TZNAME:+03");
        line(sb, "END:STANDARD");
        line(sb, "END:VTIMEZONE");
        line(sb, "BEGIN:VEVENT");
        line(sb, "UID:" + e.uid());
        line(sb, "DTSTAMP:" + UTC.format(e.stamp()));
        line(sb, "DTSTART;TZID=" + TZID + ":" + LOCAL.format(e.start()));
        line(sb, "DTEND;TZID=" + TZID + ":" + LOCAL.format(e.start().plusMinutes(e.minutes())));
        line(sb, "SUMMARY:" + text(e.summary()));
        if (e.description() != null && !e.description().isBlank()) {
            line(sb, "DESCRIPTION:" + text(e.description()));
        }
        if (e.location() != null && !e.location().isBlank()) {
            line(sb, "LOCATION:" + text(e.location()));
        }
        line(sb, "STATUS:" + (e.confirmed() ? "CONFIRMED" : "TENTATIVE"));
        line(sb, "BEGIN:VALARM");
        line(sb, "TRIGGER:-PT2H");
        line(sb, "ACTION:DISPLAY");
        line(sb, "DESCRIPTION:" + text(e.summary()));
        line(sb, "END:VALARM");
        line(sb, "END:VEVENT");
        line(sb, "END:VCALENDAR");
        return sb.toString();
    }

    /** RFC 5545 3.3.11 TEXT kacisi; CRLF/CR/LF tek "\n" kacisina indirgenir. */
    static String text(String s) {
        return s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,")
                .replace("\r\n", "\n").replace("\r", "\n").replace("\n", "\\n");
    }

    /** Satiri 75 oktette katlar (devam satiri bir bosluk ile baslar); cok baytli karakter bolunmez. */
    private static void line(StringBuilder sb, String content) {
        int bytes = 0;
        for (int i = 0; i < content.length(); ) {
            int cp = content.codePointAt(i);
            int len = new String(Character.toChars(cp)).getBytes(StandardCharsets.UTF_8).length;
            if (bytes + len > 75) {
                sb.append(CRLF).append(' ');
                bytes = 1;
            }
            sb.appendCodePoint(cp);
            bytes += len;
            i += Character.charCount(cp);
        }
        sb.append(CRLF);
    }
}
