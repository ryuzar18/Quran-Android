package com.ishar.quran;

/**
 * The six audio reciters, verified against the live alquran.cloud edition list
 * (api.alquran.cloud/v1/edition?format=audio, checked 2026-12-12) and the
 * Islamic Network CDN (cdn.islamic.network/quran/audio/{bitrate}/{edition}/).
 *
 * Correction: the task draft listed "ar.sudais" for Abdul Rahman Al-Sudais,
 * but that identifier does not exist — the API returns 404 for it and the CDN
 * 403s it. The real edition is "ar.abdurrahmaansudais" (versebyverse).
 * Bitrates are per edition because not every edition is published at 128 kbps:
 * Alafasy/Husary/Minshawi/Muaiqly serve 128, Abdul Basit and Sudais only 64/192.
 */
final class Reciters {
    static final String DEFAULT_EDITION = "ar.alafasy";

    static final String[] EDITIONS = {
            "ar.alafasy",
            "ar.abdulbasitmurattal",
            "ar.husary",
            "ar.minshawi",
            "ar.abdurrahmaansudais",
            "ar.mahermuaiqly",
    };

    static final String[] NAMES = {
            "Mishary Rashid Alafasy",
            "Abdul Basit Murattal",
            "Mahmoud Khalil Al-Husary",
            "Mohamed Siddiq Al-Minshawi",
            "Abdul Rahman Al-Sudais",
            "Maher Al-Muaiqly",
    };

    private static final char[] ARABIC_INDIC_DIGITS = {
            '\u0660', '\u0661', '\u0662', '\u0663', '\u0664',
            '\u0665', '\u0666', '\u0667', '\u0668', '\u0669',
    };

    private Reciters() { }

    static boolean isKnown(String edition) {
        if (edition == null) return false;
        for (String known : EDITIONS) if (known.equals(edition)) return true;
        return false;
    }

    /** Index of an edition in EDITIONS, or -1 when unknown. */
    static int indexOfEdition(String edition) {
        for (int i = 0; i < EDITIONS.length; i++) if (EDITIONS[i].equals(edition)) return i;
        return -1;
    }

    /** Unknown or null editions fall back to the default reciter. */
    static String sanitize(String edition) {
        return isKnown(edition) ? edition : DEFAULT_EDITION;
    }

    static String displayName(String edition) {
        for (int i = 0; i < EDITIONS.length; i++) {
            if (EDITIONS[i].equals(edition)) return NAMES[i];
        }
        return NAMES[0];
    }

    /** CDN bitrate actually published for this edition (verified 2026-12-12). */
    static int bitrateKbps(String edition) {
        if ("ar.abdulbasitmurattal".equals(edition)
                || "ar.abdurrahmaansudais".equals(edition)) return 192;
        return 128;
    }

    static String audioUrl(String edition, int globalNumber) {
        String safe = sanitize(edition);
        return "https://cdn.islamic.network/quran/audio/" + bitrateKbps(safe)
                + "/" + safe + "/" + globalNumber + ".mp3";
    }

    /**
     * The Bismillah clip is global ayah 1 of the same reciter: the per-ayah files
     * do not contain it, but ayah 1 of Al-Fatihah is the Bismillah itself.
     */
    static String bismillahUrl(String edition) {
        return audioUrl(edition, 1);
    }

    /** 286 -> "٢٨٦" using Eastern Arabic-Indic digits. */
    static String arabicIndic(int number) {
        String latin = String.valueOf(number);
        StringBuilder out = new StringBuilder(latin.length());
        for (int i = 0; i < latin.length(); i++) {
            char c = latin.charAt(i);
            out.append(c >= '0' && c <= '9' ? ARABIC_INDIC_DIGITS[c - '0'] : c);
        }
        return out.toString();
    }

    /**
     * Mushaf-style ayah number mark, e.g. 1 -> "﴿١﴾" (U+FD3E + digits + U+FD3F).
     * Appended to the Arabic text; the badge in the card header stays as-is.
     */
    static String ayahNumberMark(int number) {
        return "\uFD3E" + arabicIndic(number) + "\uFD3F";
    }
}
