package com.ishar.quran;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/** Local preferences keep last-read progress separate from manual ayah bookmarks. */
final class ReadingPreferences {
    static final int MAX_AUDIO_BOOST_DB = 20;
    private static final String PREFS = "quran_reader_preferences";
    private final SharedPreferences preferences;
    private Set<String> bookmarkCache;

    ReadingPreferences(Context context) {
        preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    int lastIndex() {
        return preferences.getInt("last_index", 0);
    }

    void saveLastIndex(int index) {
        preferences.edit().putInt("last_index", Math.max(0, index)).apply();
    }

    Set<String> bookmarks() {
        if (bookmarkCache == null) {
            bookmarkCache = new HashSet<>(preferences.getStringSet("bookmarks", new HashSet<>()));
        }
        return new HashSet<>(bookmarkCache);
    }

    boolean hasBookmark(int surah, int ayah) {
        if (bookmarkCache == null) bookmarks();
        return bookmarkCache.contains(bookmarkKey(surah, ayah));
    }

    boolean toggleBookmark(int surah, int ayah) {
        Set<String> saved = bookmarks();
        String key = bookmarkKey(surah, ayah);
        boolean isSaved;
        if (saved.contains(key)) {
            saved.remove(key);
            isSaved = false;
        } else {
            saved.add(key);
            isSaved = true;
        }
        bookmarkCache = new HashSet<>(saved);
        preferences.edit().putStringSet("bookmarks", saved).apply();
        return isSaved;
    }

    void removeBookmark(int surah, int ayah) {
        Set<String> saved = bookmarks();
        saved.remove(bookmarkKey(surah, ayah));
        bookmarkCache = new HashSet<>(saved);
        preferences.edit().putStringSet("bookmarks", saved).apply();
    }

    static String bookmarkKey(int surah, int ayah) {
        return surah + ":" + ayah;
    }

    static int[] parseBookmarkKey(String key) {
        String[] parts = key.split(":", 2);
        if (parts.length != 2) return null;
        try {
            return new int[]{Integer.parseInt(parts[0]), Integer.parseInt(parts[1])};
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    int fontArabic() { return preferences.getInt("font_arabic", 32); }
    int fontLatin() { return preferences.getInt("font_latin", 19); }
    int fontTranslation() { return preferences.getInt("font_translation", 17); }
    void setFontArabic(int value) { preferences.edit().putInt("font_arabic", value).apply(); }
    void setFontLatin(int value) { preferences.edit().putInt("font_latin", value).apply(); }
    void setFontTranslation(int value) { preferences.edit().putInt("font_translation", value).apply(); }

    int tvFontArabic() { return preferences.getInt("tv_font_arabic", 18); }
    int tvFontLatin() { return preferences.getInt("tv_font_latin", 14); }
    int tvFontTranslation() { return preferences.getInt("tv_font_translation", 12); }
    void setTvFontArabic(int value) { preferences.edit().putInt("tv_font_arabic", value).apply(); }
    void setTvFontLatin(int value) { preferences.edit().putInt("tv_font_latin", value).apply(); }
    void setTvFontTranslation(int value) {
        preferences.edit().putInt("tv_font_translation", value).apply();
    }

    /** 2.0.3: "Tampilkan terjemahan" lives in Pengaturan; default ON (key kept from 2.0.2). */
    boolean translationVisible() { return preferences.getBoolean("show_translation", true); }
    void setTranslationVisible(boolean value) {
        preferences.edit().putBoolean("show_translation", value).apply();
    }
    boolean showTranslation() { return translationVisible(); }
    void setShowTranslation(boolean value) { setTranslationVisible(value); }

    /** 2.0.3: reader nav row mode (ReadingNav.MODE_SURAH / MODE_JUZ), survives Pengaturan. */
    int readingNavMode() {
        return ReadingNav.sanitizeMode(preferences.getInt("reading_nav_mode", ReadingNav.MODE_SURAH));
    }
    void setReadingNavMode(int mode) {
        preferences.edit().putInt("reading_nav_mode", ReadingNav.sanitizeMode(mode)).apply();
    }

    boolean showTvTranslation() {
        return preferences.getBoolean("show_tv_translation", false);
    }

    void setShowTvTranslation(boolean value) {
        preferences.edit().putBoolean("show_tv_translation", value).apply();
    }

    int audioBoostDb() {
        return Math.max(0, Math.min(MAX_AUDIO_BOOST_DB, preferences.getInt("audio_boost_db", 0)));
    }

    void setAudioBoostDb(int value) {
        preferences.edit().putInt("audio_boost_db", Math.max(0, Math.min(MAX_AUDIO_BOOST_DB, value))).apply();
    }

    boolean keepScreenOn() { return preferences.getBoolean("keep_screen_on", true); }
    void setKeepScreenOn(boolean v) { preferences.edit().putBoolean("keep_screen_on", v).apply(); }

    boolean tvAutoSize() { return preferences.getBoolean("tv_auto_size", true); }
    void setTvAutoSize(boolean v) { preferences.edit().putBoolean("tv_auto_size", v).apply(); }

    /** 0 lambat, 1 sedang, 2 cepat. */
    int autoScrollSpeed() { return Math.max(0, Math.min(2, preferences.getInt("auto_scroll_speed", 1))); }
    void setAutoScrollSpeed(int v) {
        preferences.edit().putInt("auto_scroll_speed", Math.max(0, Math.min(2, v))).apply();
    }

    float audioSpeed() { return preferences.getFloat("audio_speed", 1.0f); }
    void setAudioSpeed(float value) {
        float clamped = Math.max(0.5f, Math.min(2.0f, value));
        float snapped = Math.round(clamped * 20f) / 20f;
        preferences.edit().putFloat("audio_speed", snapped).apply();
    }

    // --- 2.0.0: appearance, prayer schedule, adhan reminders (same prefs file) ---

    /** 0 otomatis (ikuti HP), 1 siang, 2 malam. */
    int themeMode() { return Math.max(0, Math.min(2, preferences.getInt("theme_mode", 0))); }
    void setThemeMode(int v) { preferences.edit().putInt("theme_mode", Math.max(0, Math.min(2, v))).apply(); }

    boolean hasPrayerLocation() { return preferences.contains("prayer_lat"); }
    double prayerLat() { return Double.longBitsToDouble(preferences.getLong("prayer_lat", 0)); }
    double prayerLon() { return Double.longBitsToDouble(preferences.getLong("prayer_lon", 0)); }
    String prayerPlace() { return preferences.getString("prayer_place", ""); }
    boolean prayerManual() { return preferences.getBoolean("prayer_manual", false); }

    void setPrayerLocation(double lat, double lon, String place, boolean manual) {
        preferences.edit()
                .putLong("prayer_lat", Double.doubleToLongBits(lat))
                .putLong("prayer_lon", Double.doubleToLongBits(lon))
                .putString("prayer_place", place == null ? "" : place)
                .putBoolean("prayer_manual", manual)
                .apply();
    }

    int prayerCorrection() {
        return Math.max(-30, Math.min(30, preferences.getInt("prayer_correction", 0)));
    }
    void setPrayerCorrection(int v) {
        preferences.edit().putInt("prayer_correction", Math.max(-30, Math.min(30, v))).apply();
    }

    boolean adhanEnabled(int prayerIndex) {
        return preferences.getBoolean("adhan_" + prayerIndex, false);
    }
    void setAdhanEnabled(int prayerIndex, boolean v) {
        preferences.edit().putBoolean("adhan_" + prayerIndex, v).apply();
    }

    // --- 2.0.2: active reciter + collapsible qadha explanations ---

    /** Active reciter edition id, e.g. "ar.alafasy" (default). */
    String reciter() {
        return Reciters.sanitize(preferences.getString("reciter_edition", Reciters.DEFAULT_EDITION));
    }
    void setReciter(String edition) {
        preferences.edit().putString("reciter_edition", Reciters.sanitize(edition)).apply();
    }

    boolean qadhaSalatExpanded() {
        return preferences.getBoolean("qadha_salat_expanded", false);
    }
    void setQadhaSalatExpanded(boolean v) {
        preferences.edit().putBoolean("qadha_salat_expanded", v).apply();
    }

    boolean qadhaPuasaExpanded() {
        return preferences.getBoolean("qadha_puasa_expanded", false);
    }
    void setQadhaPuasaExpanded(boolean v) {
        preferences.edit().putBoolean("qadha_puasa_expanded", v).apply();
    }
}
