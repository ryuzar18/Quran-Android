package com.ishar.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PrayerQadhaTest {
    /**
     * Makassar, 11 Dec 2026, Kemenag RI schedule (mirror of Kemenag data):
     * Imsak 04:11, Subuh 04:21, Terbit 05:40, Zuhur 11:59, Asar 15:25,
     * Magrib 18:11, Isya 19:26. Tolerance 2 minutes per the task target.
     */
    @Test public void makassarMatchesKemenagWithinTwoMinutes() {
        int[] times = PrayerTimes.compute(2026, 12, 11, -5.1477, 119.4327, 8.0, 0);
        int[] expected = {4 * 60 + 11, 4 * 60 + 21, 5 * 60 + 40, 11 * 60 + 59,
                15 * 60 + 25, 18 * 60 + 11, 19 * 60 + 26};
        for (int i = 0; i < expected.length; i++) {
            assertTrue(PrayerTimes.NAMES[i] + " selisih " + (times[i] - expected[i]),
                    Math.abs(times[i] - expected[i]) <= 2);
        }
        assertEquals(times[PrayerTimes.SUBUH] - 10, times[PrayerTimes.IMSAK]);
    }

    @Test public void correctionShiftsAllTimes() {
        int[] base = PrayerTimes.compute(2026, 12, 11, -5.1477, 119.4327, 8.0, 0);
        int[] shifted = PrayerTimes.compute(2026, 12, 11, -5.1477, 119.4327, 8.0, 3);
        for (int i = 0; i < base.length; i++) assertEquals(base[i] + 3, shifted[i]);
    }

    @Test public void qiblaMakassarPointsNorthWest() {
        double qibla = PrayerTimes.qiblaDegrees(-5.1477, 119.4327);
        assertTrue("kiblat " + qibla, qibla > 291 && qibla < 294);
    }

    @Test public void qadhaClampAndDecrement() {
        assertEquals(0, QadhaStore.clamp(-5));
        assertEquals(QadhaStore.MAX, QadhaStore.clamp(QadhaStore.MAX + 5));
        assertEquals(0, QadhaStore.decrement(0));
        assertEquals(4, QadhaStore.decrement(5));
    }
}
