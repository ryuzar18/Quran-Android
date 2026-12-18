package com.ishar.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 2.0.3: reader navigation modes, edge cases and the Bismillah rule. */
public class ReadingNavTest {
    @Test public void surahEdges() {
        assertEquals(-1, ReadingNav.prevSurah(1));
        assertEquals(2, ReadingNav.nextSurah(1));
        assertEquals(113, ReadingNav.prevSurah(114));
        assertEquals(-1, ReadingNav.nextSurah(114));
        assertEquals(35, ReadingNav.prevSurah(36));
        assertEquals(37, ReadingNav.nextSurah(36));
    }

    @Test public void juzEdges() {
        assertEquals(-1, ReadingNav.prevJuz(1));
        assertEquals(2, ReadingNav.nextJuz(1));
        assertEquals(29, ReadingNav.prevJuz(30));
        assertEquals(-1, ReadingNav.nextJuz(30));
        assertEquals(21, ReadingNav.prevJuz(22));
        assertEquals(23, ReadingNav.nextJuz(22));
    }

    @Test public void navModeSanitized() {
        assertEquals(ReadingNav.MODE_SURAH, ReadingNav.sanitizeMode(ReadingNav.MODE_SURAH));
        assertEquals(ReadingNav.MODE_JUZ, ReadingNav.sanitizeMode(ReadingNav.MODE_JUZ));
        assertEquals(ReadingNav.MODE_SURAH, ReadingNav.sanitizeMode(7));
        assertEquals(ReadingNav.MODE_SURAH, ReadingNav.sanitizeMode(-1));
    }

    @Test public void bismillahOnlyForSurah2To114ExceptTaubah() {
        assertFalse(ReadingNav.usesBismillah(1));    // Bismillah is already ayat 1
        assertFalse(ReadingNav.usesBismillah(9));    // At-Taubah has none
        assertTrue(ReadingNav.usesBismillah(2));
        assertTrue(ReadingNav.usesBismillah(114));
        assertFalse(ReadingNav.usesBismillah(0));
        assertFalse(ReadingNav.usesBismillah(115));
        int count = 0;
        for (int s = 1; s <= 114; s++) if (ReadingNav.usesBismillah(s)) count++;
        assertEquals(112, count);
    }

    @Test public void bismillahOnlyWhenStartingAtAyat1NotAutoContinued() {
        assertTrue(ReadingNav.shouldPlayBismillah(2, 1, false));
        assertFalse(ReadingNav.shouldPlayBismillah(2, 2, false));      // mid-Surah
        assertFalse(ReadingNav.shouldPlayBismillah(3, 1, true));       // auto-continue from Surah 2
        assertFalse(ReadingNav.shouldPlayBismillah(1, 1, false));      // Al-Fatihah
        assertFalse(ReadingNav.shouldPlayBismillah(9, 1, false));      // At-Taubah
    }

    @Test public void bismillahClipIsGlobalAyah1OfSameReciter() {
        for (String edition : Reciters.EDITIONS) {
            assertEquals(Reciters.audioUrl(edition, 1), Reciters.bismillahUrl(edition));
        }
        assertEquals("https://cdn.islamic.network/quran/audio/128/ar.alafasy/1.mp3",
                Reciters.bismillahUrl("ar.alafasy"));
        assertEquals("https://cdn.islamic.network/quran/audio/192/ar.abdulbasitmurattal/1.mp3",
                Reciters.bismillahUrl("ar.abdulbasitmurattal"));
    }

    @Test public void editionIndex() {
        assertEquals(0, Reciters.indexOfEdition("ar.alafasy"));
        assertEquals(-1, Reciters.indexOfEdition("ar.sudais"));
    }
}
