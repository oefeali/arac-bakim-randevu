package com.beykent.servisrandevu.util;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Plaka normalizasyonu: "34mb200", "34-MB-200", " 34  MB 200 " hepsi "34 MB 200" olur.
 * Boylece ayni arac farkli yazimlarla ikinci kez kaydedilemez (benzersizlik kontrolu anlamli olur).
 *
 * <p>Turk plaka bicimi (il kodu + 1-3 harf + 1-4 rakam) tanininca standart bicime getirilir;
 * taninmayan bicimler yalnizca bosluklari duzeltilip buyuk harfe cevrilir.
 */
public final class PlateUtil {

    private static final Pattern TR_PLATE = Pattern.compile("^(\\d{2})([A-Z]{1,3})(\\d{2,4})$");

    private PlateUtil() {
    }

    public static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        String compact = upper.replaceAll("[\\s\\-_.]+", "");
        Matcher m = TR_PLATE.matcher(compact);
        if (m.matches()) {
            return m.group(1) + " " + m.group(2) + " " + m.group(3);
        }
        return upper.replaceAll("\\s+", " ");
    }
}