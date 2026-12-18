package com.ishar.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Arrays;
import java.util.Collections;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class RecitersAudioTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    // --- Item 6: nomor ayat Arab-Indic -------------------------------------------------------

    @Test public void arabicIndicDigits() {
        assertEquals("\u0661", Reciters.arabicIndic(1));
        assertEquals("\u0667", Reciters.arabicIndic(7));
        assertEquals("\u0661\u0660", Reciters.arabicIndic(10));
        assertEquals("\u0661\u0661\u0664", Reciters.arabicIndic(114));
        assertEquals("\u0662\u0668\u0666", Reciters.arabicIndic(286));
    }

    @Test public void ayahNumberMarkUsesOrnateParentheses() {
        assertEquals("\uFD3E\u0661\uFD3F", Reciters.ayahNumberMark(1));
        assertEquals("\uFD3E\u0662\u0668\u0666\uFD3F", Reciters.ayahNumberMark(286));
    }

    // --- Item 9: enam qari -------------------------------------------------------------------

    @Test public void sixRecitersListed() {
        assertEquals(6, Reciters.EDITIONS.length);
        assertEquals(6, Reciters.NAMES.length);
        assertEquals("ar.alafasy", Reciters.DEFAULT_EDITION);
        assertEquals("Mishary Rashid Alafasy", Reciters.displayName("ar.alafasy"));
        assertEquals("Abdul Rahman Al-Sudais",
                Reciters.displayName("ar.abdurrahmaansudais"));
        assertEquals("Maher Al-Muaiqly", Reciters.displayName("ar.mahermuaiqly"));
    }

    @Test public void audioUrlsUseVerifiedBitratePerEdition() {
        assertEquals("https://cdn.islamic.network/quran/audio/128/ar.alafasy/1.mp3",
                Reciters.audioUrl("ar.alafasy", 1));
        assertEquals("https://cdn.islamic.network/quran/audio/128/ar.husary/6236.mp3",
                Reciters.audioUrl("ar.husary", 6236));
        assertEquals("https://cdn.islamic.network/quran/audio/128/ar.minshawi/100.mp3",
                Reciters.audioUrl("ar.minshawi", 100));
        assertEquals("https://cdn.islamic.network/quran/audio/128/ar.mahermuaiqly/100.mp3",
                Reciters.audioUrl("ar.mahermuaiqly", 100));
        // Abdul Basit and Sudais are NOT published at 128 kbps; they serve 192.
        assertEquals("https://cdn.islamic.network/quran/audio/192/ar.abdulbasitmurattal/1.mp3",
                Reciters.audioUrl("ar.abdulbasitmurattal", 1));
        assertEquals("https://cdn.islamic.network/quran/audio/192/ar.abdurrahmaansudais/1.mp3",
                Reciters.audioUrl("ar.abdurrahmaansudais", 1));
    }

    @Test public void sudaisIdentifierIsCorrected() {
        // "ar.sudais" is absent from the live edition list (the API answers a
        // silent fallback for it, not 404); the CDN 403s it at every bitrate.
        // The real edition is "ar.abdurrahmaansudais".
        assertFalse(Reciters.isKnown("ar.sudais"));
        assertTrue(Reciters.isKnown("ar.abdurrahmaansudais"));
        assertEquals("ar.alafasy", Reciters.sanitize("ar.sudais"));
        assertEquals("ar.alafasy", Reciters.sanitize(null));
        assertEquals("ar.husary", Reciters.sanitize("ar.husary"));
    }

    // --- Item 5: navigasi Surah/Juz ujung ----------------------------------------------------

    @Test public void surahAndJuzEdges() {
        assertEquals(-1, ReadingNav.prevSurah(1));
        assertEquals(2, ReadingNav.nextSurah(1));
        assertEquals(113, ReadingNav.prevSurah(114));
        assertEquals(-1, ReadingNav.nextSurah(114));
        assertEquals(-1, ReadingNav.prevJuz(1));
        assertEquals(2, ReadingNav.nextJuz(1));
        assertEquals(29, ReadingNav.prevJuz(30));
        assertEquals(-1, ReadingNav.nextJuz(30));
        assertEquals(57, ReadingNav.nextSurah(56));
    }

    // --- Item 2: status unduh-semua ----------------------------------------------------------

    @Test public void allDownloadedOnlyWhenEveryAyahDone() {
        assertTrue(ReadingNav.isAllDownloaded(6236, 6236));
        assertFalse(ReadingNav.isAllDownloaded(6235, 6236));
        assertFalse(ReadingNav.isAllDownloaded(0, 6236));
        assertFalse(ReadingNav.isAllDownloaded(0, 0));
    }

    // --- Item 3: kontras hairline malam ------------------------------------------------------

    @Test public void nightHairlineContrastAtLeastTwoToOne() {
        // Before (2.0.1): #4A4232 against every night surface was below 2:1.
        assertTrue(Contrast.ratio("4A4232", "1A1712") < 2.0);
        assertTrue(Contrast.ratio("4A4232", "12100C") < 2.0);
        // After (2.0.2): #6B5F45 clears 2:1 on all three night surfaces.
        assertTrue(Contrast.ratio("6B5F45", "1A1712") >= 2.0);
        assertTrue(Contrast.ratio("6B5F45", "12100C") >= 2.0);
        assertTrue(Contrast.ratio("6B5F45", "221E17") >= 2.0);
    }

    @Test public void mainTextPairsPassInBothSchemes() {
        assertTrue(Contrast.ratio("1C1A15", "F7F1E3") >= 4.5);
        assertTrue(Contrast.ratio("5C5648", "F7F1E3") >= 4.5);
        assertTrue(Contrast.ratio("14532D", "F7F1E3") >= 4.5);
        assertTrue(Contrast.ratio("F2EAD8", "12100C") >= 4.5);
        assertTrue(Contrast.ratio("C4B89E", "12100C") >= 4.5);
        assertTrue(Contrast.ratio("8FCB9B", "12100C") >= 4.5);
        assertTrue(Contrast.ratio("F7F1E3", "14532D") >= 4.5);
        assertTrue(Contrast.ratio("0E1A11", "8FCB9B") >= 4.5);
    }

    // --- Item 9: migrasi path Alafasy --------------------------------------------------------

    private QuranData.Surah oneAyahSurah() {
        QuranData.Ayah ayah = new QuranData.Ayah(1, 1, 1, 1, 0, 0, "", "", "", "");
        return new QuranData.Surah(1, "", "Al-Fatihah", "", 1, "",
                Collections.singletonList(ayah));
    }

    private void writeUsable(File file) throws Exception {
        file.getParentFile().mkdirs();
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(new byte[2048]);
        }
    }

    @Test public void legacyAlafasyPathCountsAsAlafasy() throws Exception {
        File filesDir = tmp.newFolder("files");
        QuranData.Surah surah = oneAyahSurah();
        QuranData.Ayah ayah = surah.ayahs.get(0);
        // Legacy 1.1.0-2.0.1 file: files/audio/<surah>/<global>.mp3, no edition folder.
        File legacy = new File(new File(new File(filesDir, "audio"), "1"), "1.mp3");
        writeUsable(legacy);
        assertEquals(legacy.getAbsolutePath(),
                AudioDownloads.fileFor(new File(filesDir, "audio"), "ar.alafasy", ayah)
                        .getAbsolutePath());
        assertEquals(1, AudioDownloads.downloadedCount(
                new File(filesDir, "audio"), "ar.alafasy", surah));
        // Same file is NOT counted for another reciter.
        assertEquals(0, AudioDownloads.downloadedCount(
                new File(filesDir, "audio"), "ar.husary", surah));
    }

    @Test public void otherEditionsUseOwnFolderAndDeleteKeepsOthers() throws Exception {
        File filesDir = tmp.newFolder("files");
        File audioRoot = new File(filesDir, "audio");
        QuranData.Surah surah = oneAyahSurah();
        QuranData.Ayah ayah = surah.ayahs.get(0);
        File legacy = new File(new File(audioRoot, "1"), "1.mp3");
        writeUsable(legacy);
        File husary = AudioDownloads.fileFor(audioRoot, "ar.husary", ayah);
        assertEquals(new File(new File(new File(audioRoot, "ar.husary"), "1"), "1.mp3")
                .getAbsolutePath(), husary.getAbsolutePath());
        writeUsable(husary);
        AudioDownloads store = new AudioDownloads(filesDir);
        // Deleting Husary must not touch the legacy Alafasy file.
        store.deleteEdition("ar.husary");
        assertTrue(legacy.isFile());
        assertEquals(1, AudioDownloads.downloadedCount(audioRoot, "ar.alafasy", surah));
        // Deleting Alafasy removes only its numeric folders, not sibling editions.
        File maher = AudioDownloads.fileFor(audioRoot, "ar.mahermuaiqly", ayah);
        writeUsable(maher);
        store.deleteEdition("ar.alafasy");
        assertFalse(legacy.exists());
        assertTrue(maher.isFile());
    }

    @Test public void partFilesAreCleaned() throws Exception {
        File filesDir = tmp.newFolder("files");
        File audioRoot = new File(filesDir, "audio");
        File part = new File(new File(new File(audioRoot, "ar.husary"), "1"), "1.mp3.part");
        part.getParentFile().mkdirs();
        try (FileOutputStream out = new FileOutputStream(part)) {
            out.write(new byte[10]);
        }
        assertTrue(part.isFile());
        AudioDownloads.cleanPartFiles(audioRoot);
        assertFalse(part.exists());
    }

    @Test public void totalBytesPerEditionSeparatesAlafasyLegacy() throws Exception {
        File filesDir = tmp.newFolder("files");
        File audioRoot = new File(filesDir, "audio");
        QuranData.Surah surah = oneAyahSurah();
        QuranData.Ayah ayah = surah.ayahs.get(0);
        writeUsable(new File(new File(audioRoot, "1"), "1.mp3"));
        writeUsable(AudioDownloads.fileFor(audioRoot, "ar.husary", ayah));
        AudioDownloads store = new AudioDownloads(filesDir);
        assertEquals(2048, store.totalBytes("ar.alafasy"));
        assertEquals(2048, store.totalBytes("ar.husary"));
        assertEquals(4096, store.totalBytes());
        assertEquals(2048, store.surahBytes(surah, "ar.husary"));
    }
}
