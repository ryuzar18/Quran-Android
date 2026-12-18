package com.ishar.quran;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure-Java helpers for search (no Android dependencies, so they are easy to test). */
final class SearchText {
    private static final Pattern VERSE_REFERENCE = Pattern.compile("^(\\d+)\\s*(?::|\\s)\\s*(\\d+)$");
    private static final Pattern DIGITS_ONLY = Pattern.compile("\\d+");
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern NOT_LETTER_OR_DIGIT = Pattern.compile("[^\\p{L}\\p{N}]+");

    private SearchText() { }

    /**
     * Lower-cases, removes diacritics (including Arabic harakat), and strips spaces, hyphens, and
     * apostrophes so that "al fatihah", "Al-Fātiḥah", and "alfatihah" all compare equal.
     */
    static String fold(String value) {
        if (value == null) return "";
        String decomposed = Normalizer.normalize(value, Normalizer.Form.NFD);
        String withoutMarks = MARKS.matcher(decomposed).replaceAll("");
        return NOT_LETTER_OR_DIGIT.matcher(withoutMarks.toLowerCase(Locale.ROOT)).replaceAll("");
    }

    /** Folds each field separately and joins them with spaces so matches never straddle two fields. */
    static String foldFields(String... fields) {
        StringBuilder builder = new StringBuilder();
        for (String field : fields) builder.append(fold(field)).append(' ');
        return builder.toString();
    }

    /** Matches a non-empty query in one translation using the app's existing folding rules. */
    static boolean translationMatches(String translation, String query) {
        String foldedQuery = fold(query);
        return !foldedQuery.isEmpty() && fold(translation).contains(foldedQuery);
    }

    /** "2:255" or "2 255" returns {2, 255}; anything else (including a lone number) returns null. */
    static int[] parseVerseReference(String query) {
        if (query == null) return null;
        Matcher matcher = VERSE_REFERENCE.matcher(query.trim());
        if (!matcher.matches()) return null;
        try {
            return new int[]{Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2))};
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /** A lone number is an exact Surah/Juz number; values too large for an int never match anything. */
    static Integer parseSingleNumber(String query) {
        if (query == null) return null;
        String trimmed = query.trim();
        if (!DIGITS_ONLY.matcher(trimmed).matches()) return null;
        try {
            return Integer.valueOf(trimmed);
        } catch (NumberFormatException ignored) {
            return Integer.MAX_VALUE;
        }
    }
}
