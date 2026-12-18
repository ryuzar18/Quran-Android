package com.ishar.quran;

import android.content.Context;
import android.content.SharedPreferences;

/** Persistent qadha counters: prayer debts per prayer and fasting debt in days. */
final class QadhaStore {
    static final String[] PRAYERS = {"Subuh", "Zuhur", "Asar", "Magrib", "Isya"};
    static final int MAX = 100000;

    private final SharedPreferences preferences;

    QadhaStore(Context context) {
        preferences = context.getSharedPreferences("quran_reader_preferences", Context.MODE_PRIVATE);
    }

    static int clamp(int value) {
        return Math.max(0, Math.min(MAX, value));
    }

    static int decrement(int value) {
        return clamp(value - 1);
    }

    int prayerDebt(int prayerIndex) {
        return clamp(preferences.getInt("qadha_salat_" + prayerIndex, 0));
    }

    void setPrayerDebt(int prayerIndex, int value) {
        preferences.edit().putInt("qadha_salat_" + prayerIndex, clamp(value)).apply();
    }

    int totalPrayerDebt() {
        int total = 0;
        for (int i = 0; i < PRAYERS.length; i++) total += prayerDebt(i);
        return total;
    }

    int fastingDebt() {
        return clamp(preferences.getInt("qadha_puasa", 0));
    }

    void setFastingDebt(int value) {
        preferences.edit().putInt("qadha_puasa", clamp(value)).apply();
    }
}
