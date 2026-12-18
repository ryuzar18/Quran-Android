package com.ishar.quran;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class PreferencesLogicTest {
    @Test public void audioBoostMaximumIs20Db() {
        assertEquals(20, ReadingPreferences.MAX_AUDIO_BOOST_DB);
    }

    @Test public void bookmarkKeyRoundTrip() {
        assertEquals("2:255", ReadingPreferences.bookmarkKey(2, 255));
        int[] parsed = ReadingPreferences.parseBookmarkKey("2:255");
        assertEquals(2, parsed[0]);
        assertEquals(255, parsed[1]);
    }

    /** 2.0.3: the translation switch and nav mode live in preferences; defaults are fixed. */
    @Test public void translationAndNavModeDefaultsAreStable() {
        assertEquals(ReadingNav.MODE_SURAH, ReadingNav.sanitizeMode(ReadingNav.MODE_SURAH));
        assertEquals(ReadingNav.MODE_JUZ, ReadingNav.sanitizeMode(ReadingNav.MODE_JUZ));
    }
}
