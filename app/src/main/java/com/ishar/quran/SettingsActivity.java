package com.ishar.quran;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.icu.util.IslamicCalendar;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.StatFs;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.audiofx.LoudnessEnhancer;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.Choreographer;
import android.view.Display;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.view.ViewCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.slider.LabelFormatter;
import com.google.android.material.slider.Slider;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * 2.0.3: Pengaturan berdiri sendiri. The reader Activity stays alive underneath
 * (reading position, audio and playback are not touched); Back simply closes this
 * Activity. Kelola Audio is a sub-page of this Activity.
 */
public final class SettingsActivity extends Activity {
    private enum TvFontField { ARABIC, LATIN, TRANSLATION }
    private enum Page { LOADING, MAIN, MANAGE }

    private interface IntSaver { void save(int value); }

    private static final class TvFontControl {
        TvFontField field;
        String name;
        int minimum;
        int maximum;
        IntSaver saver;
        TextView label;
        MaterialButton smaller;
        MaterialButton larger;
    }

    private QuranData data;
    private ReadingPreferences preferences;
    private AudioDownloads downloads;
    private Page page = Page.LOADING;
    /** Built once and reused when coming back from Kelola Audio (no rebuild). */
    private LinearLayout settingsPage;
    private final List<TvFontControl> tvFontControls = new ArrayList<>();
    private TextView tvFitStatus;
    private TextView offlineLabel;
    private MaterialButton settingsDownloadButton;
    private MaterialButton settingsDownloadAllButton;
    private TextView manageTotals;
    private TextView manageProgress;
    private MaterialButton manageCancelButton;
    private int[] manageCounts;
    private long[] manageSizes;
    private int downloadAllDone;
    private int downloadAllTotal;
    private int downloadAllSurah;
    private int downloadProgressSurah = -1;
    private int downloadProgressDone;
    private int downloadProgressTotal;

    // Audio-size cache: computed once on a worker thread, invalidated only after a
    // download/delete finishes (never scanned on the UI thread at tap time).
    private boolean statsValid;
    private boolean statsLoading;
    private final List<Runnable> statWaiters = new ArrayList<>();
    private int[] edDone = new int[Reciters.EDITIONS.length];
    private long[] edBytes = new long[Reciters.EDITIONS.length];
    private int[] statCounts = new int[114];
    private long[] statSizes = new long[114];
    private int statActiveDone;
    private long statTotalBytes;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        preferences = new ReadingPreferences(this);
        applyTheme();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        downloads = new AudioDownloads(this);
        downloads.setEdition(preferences.reciter());
        QuranData shared = QuranActivity.sharedData();
        if (shared != null) {
            data = shared;
            showSettings();
        } else {
            showLoading();
            final Context appContext = getApplicationContext();
            new Thread(() -> {
                QuranData loaded = null;
                try {
                    loaded = QuranData.load(appContext);
                } catch (IOException ignored) {
                    // Closed below on the UI thread.
                }
                final QuranData result = loaded;
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (result == null) {
                        finish();
                    } else {
                        data = result;
                        showSettings();
                    }
                });
            }, "settings-data-loader").start();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        QuranActivity reader = QuranActivity.live();
        if (reader != null) reader.onSettingsForegrounded();
    }

    @Override
    protected void onStop() {
        // Leaving the app from Pengaturan keeps the old rule: reader audio stops when
        // the app goes to the background. Back to the reader is not a "stop".
        if (!isFinishing() && !isChangingConfigurations()) {
            QuranActivity reader = QuranActivity.live();
            if (reader != null) reader.onSettingsBackgrounded();
        }
        super.onStop();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        applyTheme();
        if (data == null) return;
        rebuildSettings();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (page == Page.MANAGE) {
            downloads.setEdition(preferences.reciter());
            showSettings();
        } else {
            super.onBackPressed();
        }
    }

    private boolean computeNight() {
        int mode = preferences.themeMode();
        if (mode == 1) return false;
        if (mode == 2) return true;
        int uiMode = getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return uiMode == Configuration.UI_MODE_NIGHT_YES;
    }

    private void applyTheme() {
        Ui.apply(computeNight());
        Window window = getWindow();
        window.setStatusBarColor(Ui.BG);
        window.setNavigationBarColor(Ui.BG);
        View decor = window.getDecorView();
        int flags = decor.getSystemUiVisibility();
        if (Ui.night) {
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        } else {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        decor.setSystemUiVisibility(flags);
    }

    private void showLoading() {
        LinearLayout page = newPage();
        page.setGravity(Gravity.CENTER);
        ProgressBar spinner = new ProgressBar(this);
        spinner.setIndeterminate(true);
        spinner.setIndeterminateTintList(ColorStateList.valueOf(Ui.ACCENT));
        page.addView(spinner, new LinearLayout.LayoutParams(dp(40), dp(40)));
        setContentView(page);
    }

    // --- page switching (built once, then reused) ---------------------------------------------

    /** Show the cached settings page; only dynamic parts are refreshed. */
    private void showSettings() {
        if (settingsPage == null) settingsPage = buildSettingsPage();
        page = Page.MAIN;
        setContentView(settingsPage);
        syncSettingsDownloadButton();
        loadStats(this::applyMainStats);
        refreshTvFontControls();
    }

    /** Theme or reciter changed: the cached page is stale, build it again. */
    private void rebuildSettings() {
        settingsPage = null;
        if (page == Page.MANAGE) showManage();
        else showSettings();
    }

    private void showManage() {
        page = Page.MANAGE;
        LinearLayout root = newPage();
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        MaterialButton back = iconButton(R.drawable.ic_arrow_back, "Kembali ke pengaturan",
                () -> { downloads.setEdition(preferences.reciter()); showSettings(); });
        header.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView heading = Ui.text(this, "Kelola audio", 22, Ui.TEXT, true);
        heading.setGravity(Gravity.CENTER);
        ViewCompat.setAccessibilityHeading(heading, true);
        header.addView(heading, new LinearLayout.LayoutParams(0, dp(52), 1f));
        View spacer = new View(this);
        header.addView(spacer, new LinearLayout.LayoutParams(dp(48), dp(48)));
        root.addView(header, Ui.matchWrap());

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        final LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, dp(2), 0, dp(20));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        TextView wait = Ui.text(this, "Menghitung ukuran audio…", 14, Ui.MUTED, false);
        content.addView(wait, matchWrapWithTop(12));
        setContentView(root);
        manageTotals = null;
        manageProgress = null;
        manageCancelButton = null;
        loadStats(() -> {
            if (page != Page.MANAGE || isFinishing() || isDestroyed()) return;
            content.removeAllViews();
            fillManage(content);
        });
    }

    // --- cached audio statistics (worker thread) ---------------------------------------------

    private void invalidateStats() {
        statsValid = false;
    }

    private void loadStats(Runnable ready) {
        if (statsValid) {
            ready.run();
            return;
        }
        statWaiters.add(ready);
        if (statsLoading) return;
        statsLoading = true;
        final String active = preferences.reciter();
        final QuranData snapshot = data;
        new Thread(() -> {
            downloads.cleanPartFiles();
            int[] done = new int[Reciters.EDITIONS.length];
            long[] bytes = new long[Reciters.EDITIONS.length];
            for (int i = 0; i < Reciters.EDITIONS.length; i++) {
                done[i] = downloads.totalDownloadedCount(snapshot.surahs, Reciters.EDITIONS[i]);
                bytes[i] = downloads.totalBytes(Reciters.EDITIONS[i]);
            }
            int[] counts = new int[snapshot.surahs.size()];
            long[] sizes = new long[snapshot.surahs.size()];
            for (QuranData.Surah surah : snapshot.surahs) {
                counts[surah.number - 1] = downloads.downloadedCount(surah, active);
                sizes[surah.number - 1] = downloads.surahBytes(surah, active);
            }
            final long total = downloads.totalBytes();
            runOnUiThread(() -> {
                statsLoading = false;
                if (isFinishing() || isDestroyed()) return;
                edDone = done;
                edBytes = bytes;
                statCounts = counts;
                statSizes = sizes;
                statActiveDone = done[Math.max(0, Reciters.indexOfEdition(active))];
                statTotalBytes = total;
                statsValid = true;
                List<Runnable> waiters = new ArrayList<>(statWaiters);
                statWaiters.clear();
                for (Runnable waiter : waiters) waiter.run();
            });
        }, "audio-stats").start();
    }

    private void applyMainStats() {
        if (offlineLabel != null) {
            offlineLabel.setText("Audio offline tersimpan: " + formatBytes(statTotalBytes)
                    + ". Unduh per Surah dari daftar Surah, atau semua sekaligus.");
        }
        syncSettingsDownloadAll();
    }

    private void deleteAllDownloads() {
        final Context appContext = this;
        new Thread(() -> {
            downloads.deleteAll();
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                invalidateStats();
                loadStats(this::applyMainStats);
                syncSettingsDownloadButton();
                Toast.makeText(appContext, "Semua unduhan audio dihapus.", Toast.LENGTH_SHORT).show();
            });
        }, "audio-delete").start();
    }

    private void refreshDownloadUi(int surahNumber) {
        syncSettingsDownloadButton();
        syncSettingsDownloadAll();
        syncManageUi();
    }

    private void syncSettingsDownloadAll() {
        if (settingsDownloadAllButton == null || data == null) return;
        boolean complete = statsValid && ReadingNav.isAllDownloaded(statActiveDone, data.ayahs.size());
        settingsDownloadAllButton.setVisibility(complete ? View.GONE : View.VISIBLE);
    }

    private void syncSettingsDownloadButton() {
        if (settingsDownloadButton == null || data == null) return;
        QuranData.Surah surah = data.surah(currentAyah().surahNumber);
        if (downloads.isDownloading(surah.number)) {
            settingsDownloadButton.setText("Mengunduh " + downloadProgressDone + "/" + downloadProgressTotal);
        } else if (downloads.isComplete(surah)) {
            settingsDownloadButton.setText("Audio " + surah.latinName + " offline ✓");
        } else {
            settingsDownloadButton.setText("Unduh audio " + surah.latinName);
        }
        settingsDownloadButton.setContentDescription(downloadDescription(surah,
                downloads.downloadedCount(surah)));
    }

    private String downloadDescription(QuranData.Surah surah, int done) {
        if (downloads.isDownloading(surah.number)) {
            return "Mengunduh audio Surah " + surah.latinName + ", " + downloadProgressDone
                    + " dari " + downloadProgressTotal + " ayat. Ketuk untuk membatalkan";
        }
        if (done >= surah.verseCount) {
            return "Audio Surah " + surah.latinName + " sudah terunduh untuk offline. "
                    + "Ketuk untuk menghapus unduhan";
        }
        return (done > 0 ? "Lanjutkan unduhan audio Surah " : "Unduh audio Surah ")
                + surah.latinName + " untuk diputar offline"
                + (done > 0 ? ", sudah " + done + " dari " + surah.verseCount + " ayat" : "");
    }

    /** The reader saves its position on every move, so this is the active ayah. */
    private QuranData.Ayah currentAyah() {
        int index = Math.max(0, Math.min(preferences.lastIndex(), data.ayahs.size() - 1));
        return data.ayahs.get(index);
    }

    // --- bridge to the (still alive) reader Activity ------------------------------------------

    private void refreshExternalDisplay() {
        QuranActivity reader = QuranActivity.live();
        if (reader != null) reader.refreshExternalDisplay();
    }

    private void requestJump() {
        QuranActivity reader = QuranActivity.live();
        if (reader != null) reader.requestAfterSettings(QuranActivity.AFTER_JUMP);
        finish();
    }

    private void requestAutoScroll() {
        QuranActivity reader = QuranActivity.live();
        if (reader != null) reader.requestAfterSettings(QuranActivity.AFTER_AUTOSCROLL);
        finish();
    }

    private void requestSalah() {
        QuranActivity reader = QuranActivity.live();
        if (reader != null) reader.requestAfterSettings(QuranActivity.AFTER_SALAH);
        finish();
    }

    private void setAudioSpeedPref(float speed) {
        QuranActivity reader = QuranActivity.live();
        if (reader != null) reader.setAudioSpeed(speed);
        else preferences.setAudioSpeed(speed);
    }

    private void setAudioBoostPref(int decibels) {
        QuranActivity reader = QuranActivity.live();
        if (reader != null) reader.setAudioBoostDb(decibels);
        else preferences.setAudioBoostDb(decibels);
    }

    private String sleepDescription() {
        QuranActivity reader = QuranActivity.live();
        return reader != null ? reader.sleepTimerDescription()
                : "Timer tidur audio, mati. Ketuk untuk memilih 15, 30, 45, atau 60 menit";
    }

    private void showSleepTimerDialog() {
        String[] labels = {"Mati", "15 menit", "30 menit", "45 menit", "60 menit"};
        int[] minutes = {0, 15, 30, 45, 60};
        dialog()
                .setTitle("Timer tidur audio")
                .setItems(labels, (dialog, which) -> {
                    QuranActivity reader = QuranActivity.live();
                    if (reader != null) reader.setSleepTimer(minutes[which]);
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
    }

    // --- extracted UI (unchanged logic from 2.0.2) --------------------------------------------

    private LinearLayout buildSettingsPage() {
        page = Page.MAIN;
        tvFontControls.clear();
        LinearLayout root = newPage();
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        MaterialButton back = iconButton(R.drawable.ic_arrow_back, "Kembali",
                this::finish);
        header.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView heading = Ui.text(this, "Pengaturan", 22, Ui.TEXT, true);
        heading.setGravity(Gravity.CENTER);
        ViewCompat.setAccessibilityHeading(heading, true);
        header.addView(heading, new LinearLayout.LayoutParams(0, dp(52), 1f));
        View spacer = new View(this);
        header.addView(spacer, new LinearLayout.LayoutParams(dp(48), dp(48)));
        root.addView(header, Ui.matchWrap());

        ScrollView settingsScroll = new ScrollView(this);
        settingsScroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, dp(2), 0, dp(16));
        settingsScroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // --- Appearance ----------------------------------------------------------------------
        LinearLayout appearance = settingsCard(content, "Tampilan", null);
        LinearLayout themeRow = new LinearLayout(this);
        themeRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] themeNames = {"Otomatis", "Siang", "Malam"};
        List<MaterialButton> themeButtons = new ArrayList<>();
        for (int i = 0; i < themeNames.length; i++) {
            final int mode = i;
            MaterialButton themeButton = button(themeNames[i], () -> {
                preferences.setThemeMode(mode);
                applyTheme();
                rebuildSettings();
            });
            themeButton.setCheckable(true);
            styleToggleButton(themeButton);
            themeButton.setChecked(preferences.themeMode() == i);
            themeButton.setContentDescription("Mode tampilan " + themeNames[i]
                    + (preferences.themeMode() == i ? ", dipilih" : ""));
            themeButtons.add(themeButton);
            themeRow.addView(themeButton, toolParams());
        }
        appearance.addView(themeRow, matchWrapWithTop(8));

        // --- Phone reading -------------------------------------------------------------------
        tvFitStatus = null;
        LinearLayout reading = settingsCard(content, "Bacaan di ponsel",
                "Ukuran huruf ponsel disimpan terpisah dari tampilan TV.");
        QuranData.Ayah sample = data.ayahs.get(Math.max(0, data.indexOf(1, 2)));
        LinearLayout preview = new LinearLayout(this);
        preview.setOrientation(LinearLayout.VERTICAL);
        preview.setPadding(dp(14), dp(10), dp(14), dp(12));
        preview.setBackground(Ui.shape(this, Ui.SURFACE, 8, 1, Ui.OUTLINE));
        preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        TextView previewLabel = Ui.text(this, "Pratinjau · Al-Fatihah ayat 2", 12, Ui.ACCENT, true);
        preview.addView(previewLabel, Ui.matchWrap());
        TextView previewArabic = Ui.text(this, sample.arabic, preferences.fontArabic(), Ui.TEXT, false);
        previewArabic.setTypeface(Ui.amiri(this));
        previewArabic.setGravity(Gravity.CENTER);
        previewArabic.setTextDirection(View.TEXT_DIRECTION_RTL);
        previewArabic.setLineSpacing(dp(8), 1.05f);
        previewArabic.setPadding(0, dp(10), 0, dp(6));
        preview.addView(previewArabic, Ui.matchWrap());
        TextView previewLatin = Ui.text(this, sample.transliteration, preferences.fontLatin(), Ui.TEXT, false);
        previewLatin.setTypeface(Typeface.DEFAULT, Typeface.ITALIC);
        previewLatin.setGravity(Gravity.CENTER);
        preview.addView(previewLatin, Ui.matchWrap());
        TextView previewTranslation = Ui.text(this, sample.translation, preferences.fontTranslation(),
                Ui.MUTED, false);
        previewTranslation.setGravity(Gravity.CENTER);
        previewTranslation.setPadding(0, dp(6), 0, 0);
        previewTranslation.setVisibility(preferences.translationVisible() ? View.VISIBLE : View.GONE);
        preview.addView(previewTranslation, Ui.matchWrap());
        reading.addView(preview, matchWrapWithTop(12));

        addFontControl(reading, "Arab", preferences.fontArabic(), 22, 50, preferences::setFontArabic,
                previewArabic);
        addFontControl(reading, "Transliterasi", preferences.fontLatin(), 14, 30, preferences::setFontLatin,
                previewLatin);
        addFontControl(reading, "Terjemahan", preferences.fontTranslation(), 14, 30,
                preferences::setFontTranslation, previewTranslation);
        addSwitchRow(reading, "Tampilkan terjemahan", preferences.translationVisible(),
                (button, checked) -> {
                    preferences.setTranslationVisible(checked);
                    previewTranslation.setVisibility(checked ? View.VISIBLE : View.GONE);
                });
        addSwitchRow(reading, "Layar tetap menyala saat membaca", preferences.keepScreenOn(),
                (button, checked) -> {
                    preferences.setKeepScreenOn(checked);
                });
        TextView scrollSpeedHeading = Ui.text(this, "Kecepatan gulir otomatis", 15, Ui.TEXT, true);
        reading.addView(scrollSpeedHeading, matchWrapWithTop(14));
        LinearLayout scrollSpeedRow = new LinearLayout(this);
        scrollSpeedRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] speedNames = {"Lambat", "Sedang", "Cepat"};
        List<MaterialButton> speedButtons = new ArrayList<>();
        for (int i = 0; i < speedNames.length; i++) {
            final int speedIndex = i;
            MaterialButton speedButton = button(speedNames[i], () -> {
                preferences.setAutoScrollSpeed(speedIndex);
                for (int j = 0; j < speedButtons.size(); j++) {
                    speedButtons.get(j).setChecked(j == speedIndex);
                    speedButtons.get(j).setContentDescription("Kecepatan gulir otomatis "
                            + speedNames[j] + (j == speedIndex ? ", dipilih" : ""));
                }
            });
            speedButton.setCheckable(true);
            styleToggleButton(speedButton);
            speedButton.setChecked(preferences.autoScrollSpeed() == i);
            speedButton.setContentDescription("Kecepatan gulir otomatis " + speedNames[i]
                    + (preferences.autoScrollSpeed() == i ? ", dipilih" : ""));
            speedButtons.add(speedButton);
            scrollSpeedRow.addView(speedButton, toolParams());
        }
        reading.addView(scrollSpeedRow, matchWrapWithTop(8));
        MaterialButton jumpButton = button("Lompat ke ayat", this::requestJump);
        jumpButton.setContentDescription("Lompat ke ayat dalam Surah aktif");
        reading.addView(jumpButton, matchWrapWithTop(12));
        addSwitchRow(reading, "Gulir otomatis saat membaca", false, (button, checked) -> {
            if (checked) requestAutoScroll();
        });

        // --- TV ------------------------------------------------------------------------------
        LinearLayout tv = settingsCard(content, "Tampilan TV · ayat aktif di tengah",
                "Ayat aktif di tengah layar TV, ayat lain terlihat di atas dan bawah. "
                        + "Ukuran otomatis membuat teks sebesar mungkin; mengubah ukuran manual "
                        + "di bawah mematikan mode otomatis.");
        addSwitchRow(tv, "Tampilkan terjemahan di TV", preferences.showTvTranslation(),
                (button, checked) -> {
                    preferences.setShowTvTranslation(checked);
                    refreshExternalDisplay();
                });
        addSwitchRow(tv, "Ukuran TV otomatis sebesar mungkin", preferences.tvAutoSize(),
                (button, checked) -> {
                    preferences.setTvAutoSize(checked);
                    refreshExternalDisplay();
                });
        tvFitStatus = Ui.text(this, "", 13, Ui.MUTED, false);
        tvFitStatus.setGravity(Gravity.CENTER);
        tv.addView(tvFitStatus, matchWrapWithTop(8));
        addTvFontControl(tv, TvFontField.ARABIC, "Arab", 14, 96,
                preferences::setTvFontArabic);
        addTvFontControl(tv, TvFontField.LATIN, "Transliterasi", 12, 72,
                preferences::setTvFontLatin);
        addTvFontControl(tv, TvFontField.TRANSLATION, "Terjemahan", 12, 72,
                preferences::setTvFontTranslation);
        refreshTvFontControls();

        // --- Audio ---------------------------------------------------------------------------
        LinearLayout audio = settingsCard(content, "Audio · Qari", null);
        TextView reciterLabel = Ui.text(this,
                "Qari aktif: " + Reciters.displayName(preferences.reciter()), 15, Ui.TEXT, true);
        audio.addView(reciterLabel, matchWrapWithTop(8));
        MaterialButton reciterButton = button("Pilih qari", () -> {
            dialog().setTitle("Pilih qari")
                    .setItems(Reciters.NAMES, (d, which) -> {
                        String chosen = Reciters.EDITIONS[which];
                        preferences.setReciter(chosen);
                        downloads.setEdition(chosen);
                        invalidateStats();
                        rebuildSettings();
                        Toast.makeText(this, "Qari: " + Reciters.NAMES[which] + ".",
                                Toast.LENGTH_SHORT).show();
                    })
                    .setNegativeButton("Batal", null)
                    .show();
        });
        reciterButton.setContentDescription("Pilih qari, saat ini "
                + Reciters.displayName(preferences.reciter()));
        audio.addView(reciterButton, matchWrapWithTop(8));
        TextView speedLabel = Ui.text(this, speedText(preferences.audioSpeed()), 20, Ui.TEXT, true);
        speedLabel.setGravity(Gravity.CENTER);
        speedLabel.setContentDescription("Kecepatan audio " + speedText(preferences.audioSpeed()));
        Slider speed = new Slider(this);
        speed.setValueFrom(0.5f);
        speed.setValueTo(2.0f);
        speed.setStepSize(0.05f);
        speed.setValue(preferences.audioSpeed());
        speed.setLabelBehavior(LabelFormatter.LABEL_GONE);
        speed.setContentDescription("Kecepatan audio. Rentang 0,50 sampai 2,00 kali, perubahan 0,05 kali.");
        MaterialButton slower = iconButton(R.drawable.ic_remove, "Kurangi kecepatan audio 0,05 kali", () -> {
            setAudioSpeedPref(preferences.audioSpeed() - 0.05f);
            speed.setValue(preferences.audioSpeed());
            speedLabel.setText(speedText(preferences.audioSpeed()));
        });
        MaterialButton faster = iconButton(R.drawable.ic_add, "Tambah kecepatan audio 0,05 kali", () -> {
            setAudioSpeedPref(preferences.audioSpeed() + 0.05f);
            speed.setValue(preferences.audioSpeed());
            speedLabel.setText(speedText(preferences.audioSpeed()));
        });
        LinearLayout speedRow = new LinearLayout(this);
        speedRow.setOrientation(LinearLayout.HORIZONTAL);
        speedRow.setGravity(Gravity.CENTER_VERTICAL);
        speedRow.addView(slower, new LinearLayout.LayoutParams(dp(48), dp(48)));
        speedRow.addView(speedLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        speedRow.addView(faster, new LinearLayout.LayoutParams(dp(48), dp(48)));
        audio.addView(speedRow, matchWrapWithTop(8));
        audio.addView(speed, matchWrapWithTop(2));
        speed.addOnChangeListener((slider, value, fromUser) -> {
            if (!fromUser) return;
            setAudioSpeedPref(value);
            speedLabel.setText(speedText(preferences.audioSpeed()));
            slider.setContentDescription("Kecepatan audio " + speedText(preferences.audioSpeed()));
        });
        TextView boostHeading = Ui.text(this, "Penguatan volume qari", 15, Ui.TEXT, true);
        audio.addView(boostHeading, matchWrapWithTop(14));
        TextView boostLabel = Ui.text(this, audioBoostText(preferences.audioBoostDb()), 18, Ui.TEXT, true);
        boostLabel.setGravity(Gravity.CENTER);
        MaterialButton[] boostButtons = new MaterialButton[2];
        boostButtons[0] = iconButton(R.drawable.ic_remove, "Kurangi penguatan audio qari 1 dB", () -> {
            setAudioBoostPref(preferences.audioBoostDb() - 1);
            updateAudioBoostControls(boostLabel, boostButtons[0], boostButtons[1]);
        });
        boostButtons[1] = iconButton(R.drawable.ic_add, "Tambah penguatan audio qari 1 dB", () -> {
            setAudioBoostPref(preferences.audioBoostDb() + 1);
            updateAudioBoostControls(boostLabel, boostButtons[0], boostButtons[1]);
        });
        LinearLayout boostRow = new LinearLayout(this);
        boostRow.setOrientation(LinearLayout.HORIZONTAL);
        boostRow.setGravity(Gravity.CENTER_VERTICAL);
        boostRow.addView(boostButtons[0], new LinearLayout.LayoutParams(dp(48), dp(48)));
        boostRow.addView(boostLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        boostRow.addView(boostButtons[1], new LinearLayout.LayoutParams(dp(48), dp(48)));
        audio.addView(boostRow, matchWrapWithTop(4));
        updateAudioBoostControls(boostLabel, boostButtons[0], boostButtons[1]);
        TextView boostNote = Ui.text(this,
                "0 dB = normal. Penguatan hanya untuk audio qari di aplikasi ini, bukan volume media ponsel. "
                        + "Dukungan efek audio bergantung pada perangkat.", 13, Ui.MUTED, false);
        audio.addView(boostNote, matchWrapWithTop(4));
        TextView audioNote = Ui.text(this,
                "Awal 1,00×. Kecepatan disimpan di perangkat. Audio per ayat dialirkan lewat "
                        + "internet, atau diputar dari unduhan offline bila Surah sudah diunduh "
                        + "untuk qari aktif (" + Reciters.displayName(preferences.reciter()) + ").",
                13, Ui.MUTED, false);
        audio.addView(audioNote, matchWrapWithTop(6));
        MaterialButton sleepButton = button("Timer tidur audio", this::showSleepTimerDialog);
        sleepButton.setContentDescription(sleepDescription());
        audio.addView(sleepButton, matchWrapWithTop(10));
        settingsDownloadButton = button("Unduh audio Surah aktif",
                () -> onDownloadButton(data.surah(currentAyah().surahNumber)));
        audio.addView(settingsDownloadButton, matchWrapWithTop(12));
        syncSettingsDownloadButton();
        settingsDownloadAllButton = button("Unduh Semua Audio", this::onDownloadAllButton);
        settingsDownloadAllButton.setContentDescription("Unduh semua audio 114 Surah untuk offline");
        audio.addView(settingsDownloadAllButton, matchWrapWithTop(8));
        syncSettingsDownloadAll();
        MaterialButton manageAudio = button("Kelola audio offline", this::showManage);
        manageAudio.setContentDescription("Kelola audio offline per qari dan per Surah");
        audio.addView(manageAudio, matchWrapWithTop(8));
        offlineLabel = Ui.text(this,
                "Audio offline tersimpan: menghitung…", 13, Ui.MUTED, false);
        audio.addView(offlineLabel, matchWrapWithTop(12));
        MaterialButton deleteDownloads = button("Hapus semua unduhan audio", () -> {
            dialog()
                    .setTitle("Hapus semua unduhan?")
                    .setMessage("Semua audio offline (" + formatBytes(statTotalBytes)
                            + ") akan dihapus.")
                    .setPositiveButton("Hapus semua", (dialog, which) -> deleteAllDownloads())
                    .setNegativeButton("Batal", null)
                    .show();
        });
        deleteDownloads.setContentDescription("Hapus semua unduhan audio offline");
        audio.addView(deleteDownloads, matchWrapWithTop(8));

        // --- Prayer --------------------------------------------------------------------------
        LinearLayout prayer = settingsCard(content, "Jadwal sholat",
                "Dihitung offline di perangkat dengan metode Kemenag. "
                        + "Koreksi menit menggeser semua waktu jadwal.");
        TextView correctionLabel = Ui.text(this,
                correctionText(preferences.prayerCorrection()), 16, Ui.TEXT, true);
        correctionLabel.setGravity(Gravity.CENTER);
        MaterialButton[] correctionButtons = new MaterialButton[2];
        correctionButtons[0] = iconButton(R.drawable.ic_remove, "Kurangi koreksi jadwal 1 menit", () -> {
            preferences.setPrayerCorrection(preferences.prayerCorrection() - 1);
            correctionLabel.setText(correctionText(preferences.prayerCorrection()));
            Adhan.scheduleAll(this);
        });
        correctionButtons[1] = iconButton(R.drawable.ic_add, "Tambah koreksi jadwal 1 menit", () -> {
            preferences.setPrayerCorrection(preferences.prayerCorrection() + 1);
            correctionLabel.setText(correctionText(preferences.prayerCorrection()));
            Adhan.scheduleAll(this);
        });
        LinearLayout correctionRow = new LinearLayout(this);
        correctionRow.setOrientation(LinearLayout.HORIZONTAL);
        correctionRow.setGravity(Gravity.CENTER_VERTICAL);
        correctionRow.addView(correctionButtons[0], new LinearLayout.LayoutParams(dp(48), dp(48)));
        correctionRow.addView(correctionLabel, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        correctionRow.addView(correctionButtons[1], new LinearLayout.LayoutParams(dp(48), dp(48)));
        prayer.addView(correctionRow, matchWrapWithTop(8));
        addAdhanSwitches(prayer);
        MaterialButton openSalah = button("Buka halaman Salah", this::requestSalah);
        prayer.addView(openSalah, matchWrapWithTop(10));

        // --- About ---------------------------------------------------------------------------
        LinearLayout about = settingsCard(content, "Tentang data", null);
        MaterialButton sources = button("Sumber & lisensi", this::showSources);
        about.addView(sources, matchWrapWithTop(10));

        root.addView(settingsScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private void fillManage(LinearLayout manageContent) {
        manageTotals = Ui.text(this, "", 14, Ui.TEXT, true);
        manageContent.addView(manageTotals, matchWrapWithTop(8));
        TextView partNote = Ui.text(this,
                "Berkas .part sisa unduhan terputus dibersihkan saat halaman ini dibuka.",
                12, Ui.MUTED, false);
        manageContent.addView(partNote, matchWrapWithTop(2));
        manageProgress = Ui.text(this, "", 13, Ui.MUTED, false);
        manageContent.addView(manageProgress, matchWrapWithTop(6));
        manageCancelButton = button("Batalkan unduhan", () -> {
            downloads.cancel();
            Toast.makeText(this, "Unduhan dibatalkan.", Toast.LENGTH_SHORT).show();
        });
        manageContent.addView(manageCancelButton, matchWrapWithTop(8));

        TextView reciterHeading = Ui.text(this, "Per qari", 17, Ui.ACCENT, true);
        ViewCompat.setAccessibilityHeading(reciterHeading, true);
        manageContent.addView(reciterHeading, matchWrapWithTop(16));
        for (int i = 0; i < Reciters.EDITIONS.length; i++) {
            final String edition = Reciters.EDITIONS[i];
            final String reciterName = Reciters.NAMES[i];
            int done = edDone[i];
            long bytes = edBytes[i];
            boolean complete = ReadingNav.isAllDownloaded(done, data.ayahs.size());
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, dp(10), 0, dp(10));
            TextView name = Ui.text(this, reciterName, 15, Ui.TEXT, true);
            row.addView(name, Ui.matchWrap());
            TextView status = Ui.text(this, done == 0
                    ? "Belum ada unduhan · streaming"
                    : "Offline: " + done + " / " + data.ayahs.size() + " ayat · " + formatBytes(bytes)
                            + (complete ? " · lengkap" : " · streaming sisanya"),
                    13, Ui.MUTED, false);
            status.setPadding(0, dp(2), 0, 0);
            row.addView(status, Ui.matchWrap());
            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            if (!complete) {
                MaterialButton downloadAll = button("Unduh semua", () -> startManageDownloadAll(edition));
                downloadAll.setContentDescription("Unduh semua audio qari " + reciterName);
                actions.addView(downloadAll, toolParams());
            }
            if (done > 0) {
                MaterialButton delete = button("Hapus semua", () -> {
                    dialog()
                            .setTitle("Hapus unduhan " + reciterName + "?")
                            .setMessage("Audio offline qari " + reciterName + " ("
                                    + formatBytes(bytes) + ") akan dihapus. "
                                    + "Unduhan qari lain tidak ikut terhapus.")
                            .setPositiveButton("Hapus", (d, which) -> {
                                downloads.deleteEdition(edition);
                                invalidateStats(); showManage();
                                Toast.makeText(this, "Unduhan " + reciterName + " dihapus.",
                                        Toast.LENGTH_SHORT).show();
                            })
                            .setNegativeButton("Batal", null)
                            .show();
                });
                delete.setContentDescription("Hapus semua unduhan audio qari " + reciterName);
                actions.addView(delete, toolParams());
            }
            if (actions.getChildCount() > 0) row.addView(actions, matchWrapWithTop(8));
            manageContent.addView(row, Ui.matchWrap());
            manageContent.addView(Ui.hairline(this), Ui.hairlineParams(this, 0));
        }

        TextView surahHeading = Ui.text(this,
                "Per Surah · qari aktif: " + Reciters.displayName(preferences.reciter()),
                17, Ui.ACCENT, true);
        ViewCompat.setAccessibilityHeading(surahHeading, true);
        manageContent.addView(surahHeading, matchWrapWithTop(16));
        TextView surahNote = Ui.text(this,
                "Unduh dan hapus Surah memakai qari aktif. Ganti qari di Pengaturan.",
                12, Ui.MUTED, false);
        manageContent.addView(surahNote, matchWrapWithTop(2));

        manageCounts = new int[data.surahs.size()];
        manageSizes = new long[data.surahs.size()];
        String activeEdition = preferences.reciter();
        for (QuranData.Surah surah : data.surahs) {
            manageCounts[surah.number - 1] = statCounts[surah.number - 1];
            manageSizes[surah.number - 1] = statSizes[surah.number - 1];
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(8), 0, dp(8));
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            TextView title = Ui.text(this, surah.number + " · " + surah.latinName, 15, Ui.TEXT, true);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            texts.addView(title, Ui.matchWrap());
            int done = manageCounts[surah.number - 1];
            TextView status = Ui.text(this, done >= surah.verseCount
                    ? "Offline · Lengkap · " + formatBytes(manageSizes[surah.number - 1])
                    : done > 0
                            ? "Offline " + done + "/" + surah.verseCount + " ayat · "
                                    + formatBytes(manageSizes[surah.number - 1])
                                    + " · streaming sisanya"
                            : "Belum diunduh · streaming",
                    12, Ui.MUTED, false);
            status.setPadding(0, dp(2), 0, 0);
            texts.addView(status, Ui.matchWrap());
            row.addView(texts, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            MaterialButton download = iconButton(
                    done >= surah.verseCount ? R.drawable.ic_check : R.drawable.ic_download,
                    downloadDescription(surah, done), () -> onDownloadButton(surah));
            row.addView(download, new LinearLayout.LayoutParams(dp(48), dp(48)));
            if (done > 0) {
                MaterialButton delete = iconButton(R.drawable.ic_delete,
                        "Hapus audio offline Surah " + surah.latinName, () -> {
                            dialog()
                                    .setTitle("Hapus unduhan?")
                                    .setMessage("Hapus audio offline Surah " + surah.latinName
                                            + " (" + Reciters.displayName(activeEdition) + ")?")
                                    .setPositiveButton("Hapus", (d, which) -> {
                                        downloads.deleteSurah(surah, activeEdition);
                                        invalidateStats(); showManage();
                                    })
                                    .setNegativeButton("Batal", null)
                                    .show();
                        });
                row.addView(delete, new LinearLayout.LayoutParams(dp(48), dp(48)));
            }
            manageContent.addView(row, Ui.matchWrap());
            manageContent.addView(Ui.hairline(this), Ui.hairlineParams(this, 0));
        }

        syncManageUi();
    }


    /** Totals + progress + cancel button on the Manage screen (no rebuild). */
    @SuppressLint("SetTextI18n")
    private void syncManageUi() {
        if (manageTotals == null || data == null) return;
        long freeBytes = new StatFs(getFilesDir().getAbsolutePath()).getAvailableBytes();
        manageTotals.setText("Total audio offline: " + formatBytes(statTotalBytes)
                + " · Ruang kosong: " + formatBytes(freeBytes));
        if (manageProgress != null) {
            if (downloads.isDownloadingAll()) {
                int percent = downloadAllTotal > 0 ? downloadAllDone * 100 / downloadAllTotal : 0;
                manageProgress.setText("Mengunduh Surah " + downloadAllSurah + " · "
                        + downloadAllDone + "/" + downloadAllTotal + " ayat · " + percent + "%");
            } else if (downloadProgressSurah > 0) {
                manageProgress.setText("Mengunduh Surah " + downloadProgressSurah + " · "
                        + downloadProgressDone + "/" + downloadProgressTotal + " ayat");
            } else {
                manageProgress.setText("");
            }
        }
        if (manageCancelButton != null) {
            manageCancelButton.setVisibility(downloads.isBusy() ? View.VISIBLE : View.GONE);
        }
    }

    /** "Unduh semua" for one reciter from the Manage screen; never changes the active reciter. */
    private void startManageDownloadAll(String edition) {
        if (downloads.isBusy()) {
            Toast.makeText(this, "Unduhan lain sedang berjalan.", Toast.LENGTH_SHORT).show();
            return;
        }
        downloadAllDone = edDone[Math.max(0, Reciters.indexOfEdition(edition))];
        downloadAllTotal = data.ayahs.size();
        downloadAllSurah = 1;
        syncManageUi();
        downloads.downloadAll(data.surahs, edition, new AudioDownloads.AllListener() {
            @Override public void onProgress(int surahNumber, int done, int total) {
                runOnUiThread(() -> {
                    downloadAllSurah = surahNumber;
                    downloadAllDone = done;
                    downloadAllTotal = total;
                    syncManageUi();
                });
            }

            @Override public void onFinished(boolean success, boolean cancelled) {
                runOnUiThread(() -> {
                    syncManageUi();
                    invalidateStats();
                    if (page == Page.MANAGE) showManage();
                    Toast.makeText(SettingsActivity.this, cancelled
                            ? "Unduhan dibatalkan, yang sudah utuh tetap tersimpan."
                            : success ? "Semua audio " + Reciters.displayName(edition) + " siap offline."
                            : "Unduhan gagal, periksa internet lalu coba lagi.",
                            Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void onDownloadButton(QuranData.Surah surah) {
        if (downloads.isDownloading(surah.number)) {
            downloads.cancel();
            Toast.makeText(this, "Unduhan dibatalkan.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (downloads.isBusy()) {
            Toast.makeText(this, "Unduhan lain sedang berjalan.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (downloads.isComplete(surah)) {
            dialog()
                    .setTitle("Hapus unduhan?")
                    .setMessage("Hapus audio offline Surah " + surah.latinName + "?")
                    .setPositiveButton("Hapus", (dialog, which) -> {
                        downloads.deleteSurah(surah);
                        refreshDownloadUi(surah.number);
                    })
                    .setNegativeButton("Batal", null)
                    .show();
            return;
        }
        downloadProgressSurah = surah.number;
        downloadProgressDone = downloads.downloadedCount(surah);
        downloadProgressTotal = surah.verseCount;
        refreshDownloadUi(surah.number);
        downloads.download(surah, new AudioDownloads.Listener() {
            @Override public void onProgress(int surahNumber, int done, int total) {
                runOnUiThread(() -> {
                    downloadProgressDone = done;
                    downloadProgressTotal = total;
                    refreshDownloadUi(surahNumber);
                });
            }

            @Override public void onFinished(int surahNumber, boolean success, boolean cancelled) {
                runOnUiThread(() -> {
                    downloadProgressSurah = -1;
                    refreshDownloadUi(surahNumber);
                    invalidateStats();
                    if (page == Page.MANAGE) showManage();
                    else loadStats(SettingsActivity.this::applyMainStats);
                    String name = data.surah(surahNumber).latinName;
                    Toast.makeText(SettingsActivity.this, cancelled
                            ? "Unduhan " + name + " dibatalkan, yang sudah utuh tetap tersimpan."
                            : success ? "Audio " + name + " siap offline."
                            : "Unduhan " + name + " gagal, periksa internet lalu coba lagi.",
                            Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void onDownloadAllButton() {
        if (downloads.isDownloadingAll()) {
            downloads.cancel();
            Toast.makeText(this, "Unduhan dibatalkan.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (downloads.isBusy()) {
            Toast.makeText(this, "Unduhan lain sedang berjalan.", Toast.LENGTH_SHORT).show();
            return;
        }
        long freeBytes = new StatFs(getFilesDir().getAbsolutePath()).getAvailableBytes();
        String free = formatBytes(freeBytes);
        dialog()
                .setTitle("Unduh semua audio?")
                .setMessage("Seluruh 114 Surah (6.236 ayat) qari "
                        + Reciters.displayName(preferences.reciter())
                        + " sekitar 1–1,5 GB. "
                        + "Sebaiknya memakai Wi-Fi. Ruang kosong saat ini: " + free + ". "
                        + "Yang sudah terunduh akan dilewati, dan unduhan bisa dibatalkan.")
                .setPositiveButton("Unduh", (d, which) -> startDownloadAll())
                .setNegativeButton("Batal", null)
                .show();
    }

    private void startDownloadAll() {
        downloadAllDone = statActiveDone;
        downloadAllTotal = data.ayahs.size();
        downloadAllSurah = 1;
        syncSettingsDownloadAll();
        downloads.downloadAll(data.surahs, new AudioDownloads.AllListener() {
            @Override public void onProgress(int surahNumber, int done, int total) {
                runOnUiThread(() -> {
                    downloadAllSurah = surahNumber;
                    downloadAllDone = done;
                    downloadAllTotal = total;
                    syncManageUi();
                });
            }

            @Override public void onFinished(boolean success, boolean cancelled) {
                runOnUiThread(() -> {
                    invalidateStats();
                    if (page == Page.MANAGE) showManage();
                    else loadStats(SettingsActivity.this::applyMainStats);
                    Toast.makeText(SettingsActivity.this, cancelled
                            ? "Unduhan semua audio dibatalkan, yang sudah utuh tetap tersimpan."
                            : success ? "Semua audio siap offline."
                            : "Unduhan gagal, periksa internet lalu coba lagi.",
                            Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private LinearLayout newPage() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16), dp(12), dp(16), dp(12));
        page.setBackgroundColor(Ui.BG);
        page.setFocusableInTouchMode(true);
        page.setOnApplyWindowInsetsListener((view, insets) -> {
            int left;
            int top;
            int right;
            int bottom;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                left = bars.left;
                top = bars.top;
                right = bars.right;
                bottom = bars.bottom;
            } else {
                left = insets.getSystemWindowInsetLeft();
                top = insets.getSystemWindowInsetTop();
                right = insets.getSystemWindowInsetRight();
                bottom = insets.getSystemWindowInsetBottom();
            }
            view.setPadding(dp(16) + left, dp(12) + top, dp(16) + right, dp(12) + bottom);
            return insets;
        });
        return page;
    }

    /**
     * Compact button: ~40 dp visual height inside a 48 dp touch target
     * (4 dp invisible insets top/bottom), slim padding, small corner.
     */
    private MaterialButton button(String label, Runnable action) {
        MaterialButton view = new MaterialButton(this);
        view.setText(label);
        view.setTextSize(14);
        view.setTextColor(Ui.TEXT);
        view.setAllCaps(false);
        view.setMinHeight(dp(48));
        view.setMinimumHeight(dp(48));
        view.setInsetTop(dp(4));
        view.setInsetBottom(dp(4));
        view.setPadding(dp(12), dp(4), dp(12), dp(4));
        view.setCornerRadius(dp(8));
        view.setBackgroundTintList(ColorStateList.valueOf(Ui.SURFACE));
        view.setStrokeColor(ColorStateList.valueOf(Ui.OUTLINE));
        view.setStrokeWidth(Math.max(1, dp(1)));
        view.setRippleColor(ColorStateList.valueOf(Ui.ACCENT_SOFT));
        Ui.pressable(view);
        view.setOnClickListener(v -> { if (action != null) action.run(); });
        return view;
    }

    private void styleToggleButton(MaterialButton button) {
        int[][] states = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{}
        };
        button.setBackgroundTintList(new ColorStateList(states,
                new int[]{Ui.ACCENT_SOFT, Ui.SURFACE}));
        button.setTextColor(new ColorStateList(states, new int[]{Ui.ACCENT, Ui.TEXT}));
        button.setStrokeColor(new ColorStateList(states, new int[]{Ui.ACCENT, Ui.OUTLINE}));
    }

    private static ColorStateList iconStates(int enabledColor) {
        return new ColorStateList(new int[][]{
                new int[]{-android.R.attr.state_enabled},
                new int[]{}
        }, new int[]{Ui.DISABLED, enabledColor});
    }

    /** Round 48x48 dp icon button (22 dp icon) with an accessibility label and tooltip. */
    private MaterialButton iconButton(int iconResource, String description, Runnable action) {
        MaterialButton view = button("", action);
        view.setMinimumWidth(dp(48));
        view.setMinimumHeight(dp(48));
        view.setPadding(0, 0, 0, 0);
        view.setCornerRadius(dp(20));
        view.setInsetTop(dp(4));
        view.setInsetBottom(dp(4));
        view.setBackgroundTintList(ColorStateList.valueOf(Color.TRANSPARENT));
        view.setStrokeWidth(0);
        view.setIcon(AppCompatResources.getDrawable(this, iconResource));
        view.setIconTint(iconStates(Ui.TEXT));
        view.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        view.setIconSize(dp(20));
        view.setIconPadding(0);
        view.setContentDescription(description);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) view.setTooltipText(description);
        return view;
    }

    private LinearLayout settingsCard(LinearLayout parent, String title, String description) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(4), dp(16), dp(4), dp(8));
        TextView heading = Ui.text(this, title, 17, Ui.ACCENT, true);
        ViewCompat.setAccessibilityHeading(heading, true);
        card.addView(heading, Ui.matchWrap());
        if (description != null) {
            TextView detail = Ui.text(this, description, 13, Ui.MUTED, false);
            detail.setPadding(0, dp(4), 0, 0);
            card.addView(detail, Ui.matchWrap());
        }
        parent.addView(card, Ui.matchWrap());
        parent.addView(Ui.hairline(this), Ui.hairlineParams(this, 0));
        return card;
    }

    private void addSwitchRow(LinearLayout card, String label, boolean checked,
                              CompoundButton.OnCheckedChangeListener listener) {
        MaterialSwitch toggle = new MaterialSwitch(this);
        toggle.setText(label);
        toggle.setTextSize(15);
        toggle.setTextColor(Ui.TEXT);
        toggle.setMinHeight(dp(52));
        toggle.setChecked(checked);
        toggle.setThumbTintList(new ColorStateList(new int[][]{
                new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{Ui.ON_ACCENT, Ui.MUTED}));
        toggle.setTrackTintList(new ColorStateList(new int[][]{
                new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{Ui.ACCENT, Ui.SURFACE_HIGH}));
        toggle.setOnCheckedChangeListener(listener);
        card.addView(toggle, matchWrapWithTop(10));
    }

    private void addFontControl(LinearLayout card, String name, int current, int min, int max,
                                IntSaver saver, TextView previewTarget) {
        int[] size = {Math.max(min, Math.min(max, current))};
        TextView label = Ui.text(this, getString(R.string.font_size_label, name, size[0]),
                15, Ui.TEXT, true);
        label.setGravity(Gravity.CENTER);
        MaterialButton[] buttons = new MaterialButton[2];
        MaterialButton smaller = iconButton(R.drawable.ic_remove,
                "Kurangi ukuran huruf " + name + " ke " + Math.max(min, size[0] - 1) + " sp",
                () -> updateFontControl(name, size, min, max, -1, saver, previewTarget,
                        label, buttons[0], buttons[1]));
        MaterialButton larger = iconButton(R.drawable.ic_add,
                "Tambah ukuran huruf " + name + " ke " + Math.min(max, size[0] + 1) + " sp",
                () -> updateFontControl(name, size, min, max, 1, saver, previewTarget,
                        label, buttons[0], buttons[1]));
        buttons[0] = smaller;
        buttons[1] = larger;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(smaller, new LinearLayout.LayoutParams(dp(48), dp(48)));
        row.addView(label, new LinearLayout.LayoutParams(0, dp(48), 1f));
        row.addView(larger, new LinearLayout.LayoutParams(dp(48), dp(48)));
        card.addView(row, matchWrapWithTop(8));
        updateFontControl(name, size, min, max, 0, saver, previewTarget, label, smaller, larger);
    }

    private void updateFontControl(String name, int[] size, int min, int max, int step,
                                   IntSaver saver, TextView previewTarget, TextView label,
                                   MaterialButton smaller, MaterialButton larger) {
        size[0] = Math.max(min, Math.min(max, size[0] + step));
        if (step != 0) {
            saver.save(size[0]);
            previewTarget.setTextSize(size[0]);
        }
        label.setText(getString(R.string.font_size_label, name, size[0]));
        smaller.setEnabled(size[0] > min);
        smaller.setContentDescription(size[0] > min
                ? "Kurangi ukuran huruf " + name + " ke " + (size[0] - 1) + " sp"
                : "Ukuran huruf " + name + " minimum, " + min + " sp");
        larger.setEnabled(size[0] < max);
        larger.setContentDescription(size[0] < max
                ? "Tambah ukuran huruf " + name + " ke " + (size[0] + 1) + " sp"
                : "Ukuran huruf " + name + " maksimum, " + max + " sp");
        if (step != 0) refreshExternalDisplay();
    }

    private void addTvFontControl(LinearLayout card, TvFontField field, String name,
                                  int minimum, int maximum, IntSaver saver) {
        TvFontControl control = new TvFontControl();
        control.field = field;
        control.name = name;
        control.minimum = minimum;
        control.maximum = maximum;
        control.saver = saver;
        control.label = Ui.text(this, "", 15, Ui.TEXT, true);
        control.label.setGravity(Gravity.CENTER);
        control.smaller = iconButton(R.drawable.ic_remove, "Kurangi ukuran huruf " + name,
                () -> changeTvFontSize(control, -1));
        control.larger = iconButton(R.drawable.ic_add, "Tambah ukuran huruf " + name,
                () -> changeTvFontSize(control, 1));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(control.smaller, new LinearLayout.LayoutParams(dp(48), dp(48)));
        row.addView(control.label, new LinearLayout.LayoutParams(0, dp(48), 1f));
        row.addView(control.larger, new LinearLayout.LayoutParams(dp(48), dp(48)));
        card.addView(row, matchWrapWithTop(6));
        tvFontControls.add(control);
    }

    private int tvFontSize(TvFontField field) {
        switch (field) {
            case ARABIC: return preferences.tvFontArabic();
            case LATIN: return preferences.tvFontLatin();
            case TRANSLATION: return preferences.tvFontTranslation();
            default: throw new IllegalStateException("Jenis huruf TV tidak dikenal.");
        }
    }

    private Context externalPresentationContext() {
        DisplayManager manager = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
        if (manager == null) return null;
        for (Display display : manager.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)) {
            if (display != null && display.isValid()) return createDisplayContext(display);
        }
        return null;
    }

    private boolean tvFontCandidateFits(Context displayContext, TvFontField field, int candidate) {
        int arabic = preferences.tvFontArabic();
        int latin = preferences.tvFontLatin();
        int translation = preferences.tvFontTranslation();
        if (field == TvFontField.ARABIC) arabic = candidate;
        else if (field == TvFontField.LATIN) latin = candidate;
        else translation = candidate;
        return TvReadingContent.fitsLongestAyah(displayContext, data, arabic, latin, translation);
    }

    private void refreshTvFontControls() {
        Context displayContext = externalPresentationContext();
        boolean currentFits = displayContext != null && TvReadingContent.fitsLongestAyah(
                displayContext, data, preferences.tvFontArabic(), preferences.tvFontLatin(),
                preferences.tvFontTranslation());
        if (tvFitStatus != null) {
            if (displayContext == null) {
                tvFitStatus.setText(R.string.tv_fit_no_display);
                tvFitStatus.setTextColor(Ui.MUTED);
            } else if (currentFits) {
                tvFitStatus.setText(R.string.tv_fit_ok);
                tvFitStatus.setTextColor(Ui.MUTED);
            } else {
                tvFitStatus.setText(R.string.tv_fit_needs_adjustment);
                tvFitStatus.setTextColor(Ui.ACCENT);
            }
        }

        for (TvFontControl control : tvFontControls) {
            int current = tvFontSize(control.field);
            control.label.setText(getString(R.string.font_size_label, control.name, current));
            boolean canDecrease = current > control.minimum;
            control.smaller.setEnabled(canDecrease);
            control.smaller.setContentDescription(canDecrease
                    ? "Kurangi ukuran huruf TV " + control.name + " ke " + (current - 1) + " sp"
                    : "Ukuran huruf TV " + control.name + " minimum, " + control.minimum + " sp");

            boolean canIncrease = displayContext != null && current < control.maximum
                    && tvFontCandidateFits(displayContext, control.field, current + 1);
            control.larger.setEnabled(canIncrease);
            if (canIncrease) {
                control.larger.setContentDescription("Tambah ukuran huruf TV " + control.name
                        + " ke " + (current + 1) + " sp; diuji dengan ayat 2:282");
            } else if (displayContext == null) {
                control.larger.setContentDescription("Hubungkan TV untuk menguji kenaikan ukuran huruf "
                        + control.name);
            } else if (current >= control.maximum) {
                control.larger.setContentDescription("Ukuran huruf TV " + control.name
                        + " mencapai batas teknis " + control.maximum + " sp");
            } else {
                control.larger.setContentDescription("Ukuran huruf TV " + control.name
                        + " dibatasi agar ayat terpanjang 2:282 muat satu layar");
            }
        }
    }

    private void changeTvFontSize(TvFontControl control, int step) {
        int current = tvFontSize(control.field);
        int next = current + step;
        if (step < 0 && next < control.minimum) return;
        if (step > 0) {
            Context displayContext = externalPresentationContext();
            if (next > control.maximum || displayContext == null
                    || !tvFontCandidateFits(displayContext, control.field, next)) {
                refreshTvFontControls();
                return;
            }
        }
        control.saver.save(next);
        preferences.setTvAutoSize(false);
        refreshTvFontControls();
        refreshExternalDisplay();
    }

    private void showSources() {
        String message = "Teks Arab dan terjemahan Indonesia: snapshot Kemenag dari risan/quran-json, commit "
                + "6523a9ad3b73bb7e8cb3a9cdf0ea774b8bab3123. Metadata Surah/Juz dan URL audio: "
                + "gadingnst/quran-api, commit 65055c76806c6303e4d7eb946d07dca4ecf77873; bukan sumber teks ayat.\n\n"
                + "Metadata quran-json menyebut teks Mushaf Kemenag berdasar PMA 44/2016 Pasal 8(1). Lisensi "
                + "terpisah untuk terjemahan tidak dijelaskan di metadata; lihat THIRD_PARTY_NOTICES.md sebelum "
                + "distribusi publik.\n\n"
                + "Transliterasi Indonesia id-skb: quran-json, CC BY-SA 4.0. Dibuat otomatis, belum ditelaah "
                + "pembaca berkualifikasi, dan bukan transliterasi resmi Kemenag.\n\n"
                + "Audio qari aktif dialirkan per ayat melalui internet, dan dapat "
                + "diunduh per Surah ke penyimpanan internal untuk offline atas pilihan pengguna; "
                + "audio tidak dibundel di APK. Font Arab Amiri Quran: SIL Open Font License 1.1.\n\n"
                + "Lihat THIRD_PARTY_NOTICES.md untuk versi snapshot, sumber, dan keterangan lengkap. Proyek ini belum "
                + "memperoleh tashih resmi.";
        dialog()
                .setTitle("Sumber data & lisensi")
                .setMessage(message)
                .setPositiveButton("Tutup", null)
                .show();
    }

    private static String correctionText(int minutes) {
        if (minutes == 0) return "Koreksi 0 menit";
        return "Koreksi " + (minutes > 0 ? "+" : "") + minutes + " menit";
    }

    private void addAdhanSwitches(LinearLayout parent) {
        TextView heading = Ui.text(this, "Pengingat adzan", 15, Ui.TEXT, true);
        parent.addView(heading, matchWrapWithTop(14));
        for (int i = PrayerTimes.SUBUH; i <= PrayerTimes.ISYA; i++) {
            if (i == PrayerTimes.TERBIT) continue;
            final int prayerIndex = i;
            addSwitchRow(parent, "Ingatkan saat " + PrayerTimes.NAMES[i],
                    preferences.adhanEnabled(i), (button, checked) -> {
                        preferences.setAdhanEnabled(prayerIndex, checked);
                        if (checked) requestNotificationPermission();
                        Adhan.scheduleAll(this);
                    });
        }
    }

    private static String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.ROOT, "%.0f KB", bytes / 1024.0);
        return String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    private LinearLayout.LayoutParams toolParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(48), 1f);
        params.setMargins(dp(3), 0, dp(3), 0);
        return params;
    }

    private int dp(int value) {
        return Ui.dp(this, value);
    }

    private LinearLayout.LayoutParams matchWrapWithTop(int top) {
        return Ui.matchWrap(this, top);
    }

    private MaterialAlertDialogBuilder dialog() {
        return new MaterialAlertDialogBuilder(this,
                Ui.night ? R.style.DialogNight : R.style.DialogPaper);
    }

    private static String speedText(float speed) {
        return String.format(Locale.ROOT, "%.2f×", speed);
    }

    private static String audioBoostText(int decibels) {
        return decibels == 0 ? "0 dB" : "+" + decibels + " dB";
    }

    private void updateAudioBoostControls(TextView label, MaterialButton decrease, MaterialButton increase) {
        int decibels = preferences.audioBoostDb();
        label.setText(audioBoostText(decibels));
        label.setContentDescription("Penguatan audio qari " + decibels + " desibel");
        decrease.setEnabled(decibels > 0);
        increase.setEnabled(decibels < ReadingPreferences.MAX_AUDIO_BOOST_DB);
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 42);
        }
    }

    private void setContentView(LinearLayout page) {
        super.setContentView(page);
    }
}
