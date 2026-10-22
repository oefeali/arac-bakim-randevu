package com.beykent.servisrandevu.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/** RFC 5545 bicimi: CRLF, metin kacisi, 75 oktet satir katlama, TZID + VTIMEZONE. */
class IcsCalendarTest {

    private static String build(String summary, String description, String location) {
        return IcsCalendar.event(new IcsCalendar.Event("appointment-7@autoservis", Instant.parse("2026-10-21T09:30:00Z"),
                LocalDateTime.of(2026, 10, 22, 10, 0), 120, summary, description, location, true));
    }

    @Test
    @DisplayName("takvim yerel saati Europe/Istanbul ile yazar ve VTIMEZONE icerir")
    void writesLocalTimeWithTimezone() {
        String ics = build("Bakım", null, null);
        assertThat(ics).startsWith("BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:");
        assertThat(ics).contains("DTSTART;TZID=Europe/Istanbul:20261022T100000\r\n");
        assertThat(ics).contains("DTEND;TZID=Europe/Istanbul:20261022T120000\r\n");
        assertThat(ics).contains("BEGIN:VTIMEZONE\r\nTZID:Europe/Istanbul\r\n");
        assertThat(ics).contains("DTSTAMP:20261021T093000Z\r\n");
        assertThat(ics).contains("UID:appointment-7@autoservis\r\n");
        assertThat(ics).contains("STATUS:CONFIRMED\r\n");
        assertThat(ics).contains("BEGIN:VALARM\r\nTRIGGER:-PT2H\r\n");
        assertThat(ics).endsWith("END:VEVENT\r\nEND:VCALENDAR\r\n");
        assertThat(ics.replace("\r\n", "")).doesNotContain("\n").doesNotContain("\r");
    }

    @Test
    @DisplayName("metindeki ters egik cizgi, noktali virgul, virgul ve satir sonu kacislanir (alan enjeksiyonu yok)")
    void escapesText() {
        String ics = build("A;B,C\\D", "satir1\nSTATUS:CANCELLED\r\nsatir3", null);
        assertThat(ics).contains("SUMMARY:A\\;B\\,C\\\\D\r\n");
        assertThat(ics).contains("DESCRIPTION:satir1\\nSTATUS:CANCELLED\\nsatir3\r\n");
        assertThat(ics).doesNotContain("\r\nSTATUS:CANCELLED");
        assertThat(ics).doesNotContain("LOCATION");
    }

    @Test
    @DisplayName("75 oktetten uzun satirlar katlanir; cok baytli Turkce harf bolunmez")
    void foldsLongLinesByOctets() {
        String longText = "ğ".repeat(100); // her biri 2 bayt
        String ics = build("x", longText, null);
        for (String line : ics.split("\r\n")) {
            assertThat(line.getBytes(StandardCharsets.UTF_8).length).isLessThanOrEqualTo(75);
        }
        String unfolded = ics.replace("\r\n ", "");
        assertThat(unfolded).contains("DESCRIPTION:" + longText + "\r\n");
    }
}
