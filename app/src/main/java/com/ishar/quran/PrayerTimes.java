package com.ishar.quran;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Offline prayer-time calculation, Kemenag RI method:
 * Subuh at sun -20 degrees, Isya at -18 degrees, Asar Syafi'i (shadow factor 1),
 * ihtiyat +2 minutes (Terbit -2), Imsak = Subuh - 10 minutes.
 * Pure Java (standard solar-position algorithm) so it is unit-testable.
 */
final class PrayerTimes {
    static final String[] NAMES = {"Imsak", "Subuh", "Terbit", "Zuhur", "Asar", "Magrib", "Isya"};
    static final int IMSAK = 0, SUBUH = 1, TERBIT = 2, ZUHUR = 3, ASAR = 4, MAGRIB = 5, ISYA = 6;

    private PrayerTimes() { }

    /**
     * Minutes since local midnight for [Imsak, Subuh, Terbit, Zuhur, Asar, Magrib, Isya].
     * correctionMinutes is the user's manual correction, applied to every time.
     */
    static int[] compute(int year, int month, int day, double latitude, double longitude,
                         double tzOffsetHours, int correctionMinutes) {
        double jd = julian(year, month, day) - longitude / (15.0 * 24.0);
        double dhuhr = midDay(jd);
        double sunrise = sunAngleTime(jd, 0.833, latitude, false);
        double sunset = sunAngleTime(jd, 0.833, latitude, true);
        double fajr = sunAngleTime(jd, 20.0, latitude, false);
        double isha = sunAngleTime(jd, 18.0, latitude, true);
        double asr = asrTime(jd, 1.0, latitude);

        double[] hours = new double[7];
        hours[SUBUH] = fajr;
        hours[TERBIT] = sunrise;
        hours[ZUHUR] = dhuhr;
        hours[ASAR] = asr;
        hours[MAGRIB] = sunset;
        hours[ISYA] = isha;
        for (int i = 0; i < hours.length; i++) {
            hours[i] += tzOffsetHours - longitude / 15.0;
        }
        int[] minutes = new int[7];
        for (int i = 1; i < 7; i++) {
            int ihtiyat = i == TERBIT ? -2 : 2;
            minutes[i] = (int) Math.ceil(hours[i] * 60.0) + ihtiyat + correctionMinutes;
        }
        minutes[IMSAK] = minutes[SUBUH] - 10;
        return minutes;
    }

    static int[] compute(Calendar date, double latitude, double longitude, int correctionMinutes) {
        TimeZone tz = date.getTimeZone();
        double offset = tz.getOffset(date.getTimeInMillis()) / 3600000.0;
        return compute(date.get(Calendar.YEAR), date.get(Calendar.MONTH) + 1,
                date.get(Calendar.DAY_OF_MONTH), latitude, longitude, offset, correctionMinutes);
    }

    /** Qibla bearing in degrees clockwise from true north. */
    static double qiblaDegrees(double latitude, double longitude) {
        double kaabaLat = Math.toRadians(21.4225);
        double kaabaLon = Math.toRadians(39.8262);
        double lat = Math.toRadians(latitude);
        double dLon = kaabaLon - Math.toRadians(longitude);
        double y = Math.sin(dLon);
        double x = Math.cos(lat) * Math.tan(kaabaLat) - Math.sin(lat) * Math.cos(dLon);
        double bearing = Math.toDegrees(Math.atan2(y, x));
        return (bearing + 360.0) % 360.0;
    }

    static String format(int minutes) {
        int m = ((minutes % 1440) + 1440) % 1440;
        return String.format(Locale.ROOT, "%02d:%02d", m / 60, m % 60);
    }

    // --- Solar position (standard low-precision algorithm, PrayTimes formulation) ---

    private static double julian(int year, int month, int day) {
        if (month <= 2) {
            year -= 1;
            month += 12;
        }
        double a = Math.floor(year / 100.0);
        double b = 2 - a + Math.floor(a / 4.0);
        return Math.floor(365.25 * (year + 4716)) + Math.floor(30.6001 * (month + 1)) + day + b - 1524.5;
    }

    /** Returns {declination degrees, equation of time hours}. */
    private static double[] sunPosition(double jd) {
        double d = jd - 2451545.0;
        double g = fixAngle(357.529 + 0.98560028 * d);
        double q = fixAngle(280.459 + 0.98564736 * d);
        double l = fixAngle(q + 1.915 * sin(g) + 0.020 * sin(2 * g));
        double e = 23.439 - 0.00000036 * d;
        double ra = Math.toDegrees(Math.atan2(cos(e) * sin(l), cos(l))) / 15.0;
        ra = fixHour(ra);
        double decl = Math.toDegrees(Math.asin(sin(e) * sin(l)));
        double eqt = q / 15.0 - ra;
        return new double[]{decl, eqt};
    }

    private static double midDay(double jd) {
        return fixHour(12.0 - sunPosition(jd)[1]);
    }

    private static double sunAngleTime(double jd, double angle, double latitude, boolean afternoon) {
        double[] pos = sunPosition(jd);
        double decl = pos[0];
        double noon = midDay(jd);
        double cosH = (-sin(angle) - sin(decl) * sin(latitude)) / (cos(decl) * cos(latitude));
        cosH = Math.max(-1.0, Math.min(1.0, cosH));
        double h = Math.toDegrees(Math.acos(cosH)) / 15.0;
        return afternoon ? noon + h : noon - h;
    }

    private static double asrTime(double jd, double shadowFactor, double latitude) {
        double decl = sunPosition(jd)[0];
        double angle = -Math.toDegrees(Math.atan(1.0 / (shadowFactor + Math.tan(
                Math.toRadians(Math.abs(latitude - decl))))));
        return sunAngleTime(jd, angle, latitude, true);
    }

    private static double sin(double degrees) { return Math.sin(Math.toRadians(degrees)); }
    private static double cos(double degrees) { return Math.cos(Math.toRadians(degrees)); }

    private static double fixAngle(double a) {
        a = a - 360.0 * Math.floor(a / 360.0);
        return a < 0 ? a + 360.0 : a;
    }

    private static double fixHour(double h) {
        h = h - 24.0 * Math.floor(h / 24.0);
        return h < 0 ? h + 24.0 : h;
    }
}
