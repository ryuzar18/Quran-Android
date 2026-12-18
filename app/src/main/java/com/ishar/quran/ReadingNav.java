package com.ishar.quran;

/** Pure navigation-edge helpers for the reader Surah/Juz bar (unit-tested). */
final class ReadingNav {
    /** Reader navigation row shows Surah neighbours (entered via Surah/bookmark). */
    static final int MODE_SURAH = 0;
    /** Reader navigation row shows Juz neighbours (entered via Juz). */
    static final int MODE_JUZ = 1;

    private ReadingNav() { }

    /** Unknown values fall back to Surah mode. */
    static int sanitizeMode(int mode) {
        return mode == MODE_JUZ ? MODE_JUZ : MODE_SURAH;
    }

    /**
     * Surah 1 already contains the Bismillah as its ayah 1, and Surah 9 has none,
     * so only Surahs 2-114 except 9 get the separate Bismillah (header + audio).
     */
    static boolean usesBismillah(int surah) {
        return surah >= 2 && surah <= 114 && surah != 9;
    }

    /**
     * True when playback must first play the Bismillah clip: it starts at ayah 1
     * of a Surah that uses one, and is not an automatic continuation from the
     * previous Surah.
     */
    static boolean shouldPlayBismillah(int surah, int ayah, boolean autoContinued) {
        return ayah == 1 && !autoContinued && usesBismillah(surah);
    }

    /** Previous Surah number, or -1 at Surah 1. */
    static int prevSurah(int surah) {
        return surah > 1 ? surah - 1 : -1;
    }

    /** Next Surah number, or -1 at Surah 114. */
    static int nextSurah(int surah) {
        return surah < 114 ? surah + 1 : -1;
    }

    /** Previous Juz number, or -1 at Juz 1. */
    static int prevJuz(int juz) {
        return juz > 1 ? juz - 1 : -1;
    }

    /** Next Juz number, or -1 at Juz 30. */
    static int nextJuz(int juz) {
        return juz < 30 ? juz + 1 : -1;
    }

    /** True when every ayah of the active reciter is downloaded (hides the button). */
    static boolean isAllDownloaded(int done, int total) {
        return total > 0 && done >= total;
    }
}
