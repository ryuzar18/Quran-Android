package com.ishar.quran;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;

import java.util.Calendar;

/** Adhan reminder alarms + notification. Degrades gracefully without exact-alarm permission. */
final class Adhan {
    static final String CHANNEL_ID = "pengingat_adzan";
    private static final String ACTION = "com.ishar.quran.ADHAN";
    private static final String EXTRA_PRAYER = "prayer";

    private Adhan() { }

    static void scheduleAll(Context context) {
        ReadingPreferences prefs = new ReadingPreferences(context);
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarms == null) return;
        for (int i = PrayerTimes.SUBUH; i <= PrayerTimes.ISYA; i++) {
            if (i == PrayerTimes.TERBIT) continue;
            PendingIntent pending = pendingIntent(context, i);
            alarms.cancel(pending);
            if (!prefs.adhanEnabled(i) || !prefs.hasPrayerLocation()) continue;
            long trigger = nextTrigger(prefs, i);
            if (trigger <= System.currentTimeMillis()) continue;
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                        && !alarms.canScheduleExactAlarms()) {
                    alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending);
                } else {
                    alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending);
                }
            } catch (SecurityException ignored) {
                try {
                    alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending);
                } catch (RuntimeException ignoredToo) {
                    // Reminder simply will not fire; never crash for it.
                }
            }
        }
    }

    private static long nextTrigger(ReadingPreferences prefs, int prayerIndex) {
        Calendar now = Calendar.getInstance();
        for (int addDays = 0; addDays <= 1; addDays++) {
            Calendar day = (Calendar) now.clone();
            day.add(Calendar.DAY_OF_MONTH, addDays);
            int[] times = PrayerTimes.compute(day, prefs.prayerLat(), prefs.prayerLon(),
                    prefs.prayerCorrection());
            Calendar trigger = (Calendar) day.clone();
            trigger.set(Calendar.HOUR_OF_DAY, 0);
            trigger.set(Calendar.MINUTE, 0);
            trigger.set(Calendar.SECOND, 0);
            trigger.set(Calendar.MILLISECOND, 0);
            trigger.add(Calendar.MINUTE, times[prayerIndex]);
            if (trigger.getTimeInMillis() > now.getTimeInMillis()) {
                return trigger.getTimeInMillis();
            }
        }
        return -1;
    }

    private static PendingIntent pendingIntent(Context context, int prayerIndex) {
        Intent intent = new Intent(context, AdhanReceiver.class)
                .setAction(ACTION)
                .putExtra(EXTRA_PRAYER, prayerIndex);
        return PendingIntent.getBroadcast(context, 100 + prayerIndex, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static final class AdhanReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            int prayer = intent.getIntExtra(EXTRA_PRAYER, PrayerTimes.SUBUH);
            String name = PrayerTimes.NAMES[Math.max(0, Math.min(prayer, 6))];
            NotificationManager manager =
                    (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    manager.createNotificationChannel(new NotificationChannel(CHANNEL_ID,
                            "Pengingat adzan", NotificationManager.IMPORTANCE_HIGH));
                }
                Intent open = new Intent(context, QuranActivity.class)
                        .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                PendingIntent content = PendingIntent.getActivity(context, 200, open,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                try {
                    manager.notify(300 + prayer, new NotificationCompat.Builder(context, CHANNEL_ID)
                            .setSmallIcon(R.drawable.ic_salah)
                            .setContentTitle("Waktu " + name)
                            .setContentText("Sudah masuk waktu sholat " + name + ".")
                            .setContentIntent(content)
                            .setAutoCancel(true)
                            .setPriority(NotificationCompat.PRIORITY_HIGH)
                            .build());
                } catch (SecurityException ignored) {
                    // Notification permission denied; scheduling below still runs.
                }
            }
            scheduleAll(context);
        }
    }

    static final class BootReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            scheduleAll(context);
        }
    }
}
