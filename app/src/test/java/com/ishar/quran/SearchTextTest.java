package com.ishar.quran;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SearchTextTest {
    @Test public void foldIgnoresCaseSpacesHyphensAndDiacritics() {
        assertEquals("alfatihah", SearchText.fold("Al-Fātiḥah"));
        assertEquals("alfatihah", SearchText.fold("al fatihah"));
        assertEquals("almaidah", SearchText.fold("Al-Mā'idah"));
        assertEquals(SearchText.fold("الفاتحة"), SearchText.fold("الْفَاتِحَة"));
    }

    @Test public void verseReferenceNeedsSurahAndAyah() {
        assertArrayEquals(new int[]{2, 255}, SearchText.parseVerseReference("2:255"));
        assertArrayEquals(new int[]{2, 255}, SearchText.parseVerseReference(" 2 255 "));
        assertNull(SearchText.parseVerseReference("255"));
        assertNull(SearchText.parseVerseReference("2:"));
        assertNull(SearchText.parseVerseReference("99999999999:1"));
    }

    @Test public void singleNumberIsExactMatch() {
        assertEquals(Integer.valueOf(12), SearchText.parseSingleNumber("12"));
        assertNull(SearchText.parseSingleNumber("al"));
        assertEquals(Integer.valueOf(Integer.MAX_VALUE), SearchText.parseSingleNumber("99999999999"));
    }

    @Test public void foldedFieldsDoNotStraddle() {
        String fields = SearchText.foldFields("Al-Baqarah", "Sapi Betina");
        assertTrue(fields.contains("albaqarah"));
        assertFalse(fields.contains("ahsapi"));
    }

    @Test public void translationKeywordMatchesWithExistingNormalization() {
        String translation = "Cukuplah Allah menjadi Penolong bagi kami.";
        assertTrue(SearchText.translationMatches(translation, "penolong bagi kami"));
        assertTrue(SearchText.translationMatches(translation, "PENOLONG-bagi"));
        assertFalse(SearchText.translationMatches(translation, "rahmat"));
        assertFalse(SearchText.translationMatches(translation, "   "));
    }
}
