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

public final class QuranActivity extends Activity implements ExternalDisplayController.ContentProvider {
    private static final String PAYLOAD_STATE = "state";

    /** Parsed once per process; the snapshot is immutable so it is safe to share across recreations. */
    private static QuranData cachedData;

    private enum Screen { LOADING, SELECTOR, SEARCH, READING, SALAH }

    /** What the reader does after Pengaturan closes (set by SettingsActivity). */
    static final int AFTER_NONE = 0;
    static final int AFTER_JUMP = 1;
    static final int AFTER_AUTOSCROLL = 2;
    static final int AFTER_SALAH = 3;

    /** The reader stays alive under SettingsActivity; Pengaturan talks to it through this. */
    private static java.lang.ref.WeakReference<QuranActivity> liveReader;

    static QuranActivity live() {
        return liveReader == null ? null : liveReader.get();
    }

    static QuranData sharedData() {
        return cachedData;
    }

    private QuranData data;
    private ReadingPreferences preferences;
    private ExternalDisplayController externalDisplay;
    private Screen screen = Screen.LOADING;
    private boolean started;
    private int currentIndex;
    private int selectedTab;
    private String searchQuery = "";
    private EditText searchInput;
    private boolean translationVisible = true;
    private int readingNavMode = ReadingNav.MODE_SURAH;
    private boolean settingsOpen;
    private int pendingAfterSettings = AFTER_NONE;
    private boolean lastNight;
    private String fontSignatureBeforeSettings = "";
    // Cached pages (2.0.3): each screen is built once and re-shown; only dynamic parts refresh.
    private LinearLayout selectorPage;
    private FrameLayout resumeSlot;
    private LinearLayout readingPage;
    private LinearLayout navRow;
    private TextView navPrev;
    private TextView navCurrent;
    private TextView navNext;
    private TextView basmalaView;
    private boolean playingBismillah;
    private int allDoneCache = -1;
    private boolean allDoneLoading;
    private String salahKey;
    private int[] salahTimesCache;
    private int[][] salahWeekCache;
    private boolean tvTranslationVisible;
    private int selectedAyahIndex = -1;
    private LinearLayout root;
    private RecyclerView selectorList;
    private SelectorAdapter selectorAdapter;
    private QadhaStore qadha;
    private MaterialButton downloadAllButton;
    private TextView downloadAllStatus;
    private int downloadAllDone;
    private int downloadAllTotal;
    private int downloadAllSurah;
    private TextView salahCountdown;
    private TextView salahNextName;
    private Runnable salahTicker;
    private LocationListener locationListener;
    private AudioDownloads downloads;
    private int downloadProgressSurah = -1;
    private int downloadProgressDone;
    private int downloadProgressTotal;
    private MaterialButton readingDownloadButton;
    private MaterialButton autoScrollButton;
    private boolean autoScrolling;
    private long autoScrollLastFrame;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingScrollSync;
    private Runnable sleepTimerRunnable;
    private long sleepTimerDeadline;
    private final GradientDrawable[] cardBackgrounds = new GradientDrawable[3];
    private final GradientDrawable[] badgeBackgrounds = new GradientDrawable[3];
    private RecyclerView searchResults;
    private SearchResultAdapter searchResultAdapter;
    private TextView searchResultSummary;
    private TextView searchEmpty;
    private TextView audioStatus;
    private MaterialButton readingAudioButton;
    private MaterialButton previousButton;
    private MaterialButton nextButton;
    private TextView readingTitle;
    private TextView readingLocation;
    private LinearProgressIndicator readingProgress;
    private RecyclerView readingPassage;
    private LinearLayoutManager passageLayout;
    private AyahAdapter passageAdapter;
    private int phonePassageFirstIndex;
    private int phonePassageCount;
    private MediaPlayer mediaPlayer;
    private LoudnessEnhancer loudnessEnhancer;
    private int audioGeneration;
    private String audioMessage = "";
    private AudioManager audioManager;
    private AudioFocusRequest audioFocusRequest;
    private final AudioManager.OnAudioFocusChangeListener focusListener = change -> {
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            if (mediaPlayer != null) stopAudio(true);
        }
    };

    // ---------------------------------------------------------------------------------------------
    // Lifecycle
    // ---------------------------------------------------------------------------------------------

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        liveReader = new java.lang.ref.WeakReference<>(this);
        preferences = new ReadingPreferences(this);
        qadha = new QadhaStore(this);
        applyTheme();
        Window window = getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        downloads = new AudioDownloads(this);
        downloads.setEdition(preferences.reciter());
        audioMessage = audioIdleMessage();
        translationVisible = preferences.translationVisible();
        readingNavMode = preferences.readingNavMode();
        tvTranslationVisible = preferences.showTvTranslation();
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (cachedData != null) {
            onDataReady(cachedData);
        } else {
            startLoading();
        }
    }

    /** Parsing the 4 MB snapshot takes a noticeable moment, so it runs off the UI thread. */
    private void startLoading() {
        screen = Screen.LOADING;
        showLoading();
        final Context appContext = getApplicationContext();
        Thread loader = new Thread(() -> {
            QuranData loaded = null;
            try {
                loaded = QuranData.load(appContext);
            } catch (IOException ignored) {
                // Reported on the UI thread below.
            }
            final QuranData result = loaded;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (result == null) {
                    showLoadError();
                } else {
                    cachedData = result;
                    onDataReady(result);
                }
            });
        }, "quran-data-loader");
        loader.start();
    }

    private void onDataReady(QuranData loaded) {
        data = loaded;
        currentIndex = Math.max(0, Math.min(preferences.lastIndex(), data.ayahs.size() - 1));
        externalDisplay = new ExternalDisplayController(this, this);
        if (started) externalDisplay.start();
        renderSelector();
    }

    @Override
    protected void onStart() {
        super.onStart();
        started = true;
        if (externalDisplay != null) externalDisplay.start();
        if (settingsOpen && data != null) onReturnFromSettings();
    }

    @Override
    protected void onStop() {
        if (settingsOpen) {
            // Covered by SettingsActivity: reading position, audio and the TV page stay as
            // they are. SettingsActivity calls onSettingsBackgrounded() if the app is left.
            super.onStop();
            return;
        }
        started = false;
        stopSalahTicker();
        stopAutoScroll();
        if (externalDisplay != null) externalDisplay.stop();
        stopAudio(false);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (live() == this) liveReader = null;
        stopAutoScroll();
        cancelSleepTimer();
        stopAudio(false);
        if (externalDisplay != null) externalDisplay.stop();
        super.onDestroy();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        applyTheme();
        invalidatePages();
        if (data == null) return;
        rerender();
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
        lastNight = Ui.night;
        cardBackgrounds[0] = cardBackgrounds[1] = cardBackgrounds[2] = null;
        badgeBackgrounds[0] = badgeBackgrounds[1] = badgeBackgrounds[2] = null;
    }

    /** Idle audio line: names the active reciter and the offline/streaming rule. */
    private String audioIdleMessage() {
        return "Qari: " + Reciters.displayName(preferences.reciter())
                + " · Audio diputar dari unduhan offline bila ada, selain itu lewat internet.";
    }

    private void rerender() {
        if (screen == Screen.READING) renderReading();
        else if (screen == Screen.SEARCH) renderSearch();
        else if (screen == Screen.SALAH) renderSalah();
        else if (screen == Screen.SELECTOR) renderSelector();
    }

    /** Colours or font sizes changed: cached pages are stale and get built again. */
    private void invalidatePages() {
        selectorPage = null;
        resumeSlot = null;
        readingPage = null;
        readingPassage = null;
        passageLayout = null;
        passageAdapter = null;
        basmalaView = null;
    }

    private String fontSignature() {
        return preferences.fontArabic() + "/" + preferences.fontLatin() + "/"
                + preferences.fontTranslation();
    }

    // ---------------------------------------------------------------------------------------------
    // Pengaturan (separate Activity; this one stays alive underneath)
    // ---------------------------------------------------------------------------------------------

    private void openSettings() {
        settingsOpen = true;
        pendingAfterSettings = AFTER_NONE;
        fontSignatureBeforeSettings = fontSignature();
        startActivity(new Intent(this, SettingsActivity.class));
    }

    void requestAfterSettings(int action) {
        pendingAfterSettings = action;
    }

    /** Called by SettingsActivity when the app is left while Pengaturan is on top. */
    void onSettingsBackgrounded() {
        stopSalahTicker();
        stopAutoScroll();
        if (externalDisplay != null) externalDisplay.stop();
        stopAudio(false);
    }

    /** Called by SettingsActivity when it comes back to the foreground. */
    void onSettingsForegrounded() {
        if (externalDisplay != null) externalDisplay.start();
    }

    void refreshExternalDisplay() {
        if (externalDisplay != null) externalDisplay.refreshReadingContent();
    }

    private void onReturnFromSettings() {
        settingsOpen = false;
        boolean themeChanged = computeNight() != lastNight;
        applyTheme();
        if (themeChanged || !fontSignature().equals(fontSignatureBeforeSettings)) invalidatePages();
        boolean translationChanged = translationVisible != preferences.translationVisible();
        translationVisible = preferences.translationVisible();
        tvTranslationVisible = preferences.showTvTranslation();
        downloads.setEdition(preferences.reciter());
        allDoneCache = -1;
        if (mediaPlayer == null) audioMessage = audioIdleMessage();
        applyKeepScreenOn();
        final int after = pendingAfterSettings;
        pendingAfterSettings = AFTER_NONE;
        if (screen == Screen.READING) {
            if (readingPage == null) {
                renderReading();
            } else {
                if (translationChanged && passageAdapter != null) passageAdapter.notifyDataSetChanged();
                syncReadingControls();
            }
        } else if (screen == Screen.SELECTOR) {
            renderSelector();
        } else if (screen == Screen.SALAH) {
            renderSalah();
        }
        if (externalDisplay != null) externalDisplay.refreshReadingContent();
        if (after == AFTER_JUMP) showJumpToAyahDialog();
        else if (after == AFTER_AUTOSCROLL && screen == Screen.READING && !autoScrolling) toggleAutoScroll();
        else if (after == AFTER_SALAH) renderSalah();
    }

    private MaterialAlertDialogBuilder dialog() {
        return new MaterialAlertDialogBuilder(this,
                Ui.night ? R.style.DialogNight : R.style.DialogPaper);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (screen == Screen.SALAH) {
            stopSalahTicker();
            renderSelector();
        } else if (screen == Screen.READING) {
            renderSelector();
        } else if (screen == Screen.SEARCH) {
            closeSearch();
        } else {
            super.onBackPressed();
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Loading and error pages
    // ---------------------------------------------------------------------------------------------

    private void showLoading() {
        LinearLayout page = newPage();
        page.setGravity(Gravity.CENTER);
        ProgressBar spinner = new ProgressBar(this);
        spinner.setIndeterminate(true);
        spinner.setIndeterminateTintList(ColorStateList.valueOf(Ui.ACCENT));
        page.addView(spinner, new LinearLayout.LayoutParams(dp(40), dp(40)));
        TextView label = Ui.text(this, "Menyiapkan Al-Qur'an…", 16, Ui.MUTED, false);
        label.setGravity(Gravity.CENTER);
        label.setPadding(0, dp(16), 0, 0);
        page.addView(label, Ui.matchWrap());
        setContentView(page);
    }

    private void showLoadError() {
        LinearLayout page = newPage();
        page.setGravity(Gravity.CENTER);
        TextView title = Ui.text(this, "Data Quran lokal tidak dapat dibuka.", 20, Ui.TEXT, true);
        title.setGravity(Gravity.CENTER);
        ViewCompat.setAccessibilityHeading(title, true);
        page.addView(title, Ui.matchWrap());
        TextView detail = Ui.text(this,
                "Periksa berkas asset quran_data.json, lalu coba lagi atau buka aplikasi kembali.",
                15, Ui.MUTED, false);
        detail.setGravity(Gravity.CENTER);
        detail.setPadding(0, dp(8), 0, dp(20));
        page.addView(detail, Ui.matchWrap());
        MaterialButton retry = button("Coba lagi", this::startLoading);
        page.addView(retry, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(48)));
        setContentView(page);
    }

    // ---------------------------------------------------------------------------------------------
    // Home: Surah / Juz / bookmarks
    // ---------------------------------------------------------------------------------------------

    private void renderSelector() {
        screen = Screen.SELECTOR;
        stopAudio(false);
        searchInput = null;
        searchResults = null;
        searchResultAdapter = null;
        searchResultSummary = null;
        searchEmpty = null;
        stopAutoScroll();
        applyKeepScreenOn();
        if (selectorPage != null) {
            // Cached home page: show it at once, refresh only the dynamic parts.
            resumeSlot.removeAllViews();
            resumeSlot.addView(buildResumeCard());
            setContentView(selectorPage);
            syncDownloadAllRow();
            if (selectedTab == 2) rebuildSelectorRows();
            else if (selectorAdapter != null) selectorAdapter.notifyDataSetChanged();
            if (externalDisplay != null) externalDisplay.refreshReadingContent();
            return;
        }
        root = newPage();

        LinearLayout appBar = new LinearLayout(this);
        appBar.setGravity(Gravity.CENTER_VERTICAL);
        appBar.setOrientation(LinearLayout.HORIZONTAL);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_launcher_art);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        // Logo fixed: position and colour never change with the active menu.
        logo.setBackground(Ui.shape(this, Ui.SURFACE, 8, 1, Ui.OUTLINE));
        logo.setPadding(dp(3), dp(3), dp(3), dp(3));
        logo.setContentDescription(null);
        logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        appBar.addView(logo, new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.VERTICAL);
        brand.setGravity(Gravity.CENTER_VERTICAL);
        brand.setPadding(dp(12), 0, dp(8), 0);
        TextView title = Ui.text(this, "Al Quran Indonesia", 22, Ui.TEXT, true);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        ViewCompat.setAccessibilityHeading(title, true);
        brand.addView(title, Ui.matchWrap());
        appBar.addView(brand, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        MaterialButton salahButton = iconButton(R.drawable.ic_salah,
                "Buka jadwal sholat dan qadha", this::renderSalah);
        salahButton.setIconTint(iconStates(Ui.ACCENT));
        appBar.addView(salahButton, new LinearLayout.LayoutParams(dp(48), dp(48)));
        MaterialButton searchButton = iconButton(R.drawable.ic_search,
                "Cari Surah, Juz, ayat, terjemahan, atau penanda", this::openSearch);
        searchButton.setIconTint(iconStates(Ui.ACCENT));
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(dp(48), dp(48));
        searchParams.setMargins(dp(8), 0, 0, 0);
        appBar.addView(searchButton, searchParams);
        MaterialButton homeSettingsButton = iconButton(R.drawable.ic_settings,
                "Buka pengaturan", this::openSettings);
        homeSettingsButton.setIconTint(iconStates(Ui.ACCENT));
        LinearLayout.LayoutParams settingsParams = new LinearLayout.LayoutParams(dp(48), dp(48));
        settingsParams.setMargins(dp(8), 0, 0, 0);
        appBar.addView(homeSettingsButton, settingsParams);
        root.addView(appBar, Ui.matchWrap());

        resumeSlot = new FrameLayout(this);
        resumeSlot.addView(buildResumeCard());
        root.addView(resumeSlot, matchWrapWithTop(16));

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setGravity(Gravity.CENTER_VERTICAL);
        String[] labels = {"Surah", "Juz", "Penanda"};
        List<MaterialButton> tabButtons = new ArrayList<>();
        List<View> tabUnderlines = new ArrayList<>();
        for (int i = 0; i < labels.length; i++) {
            final int tabIndex = i;
            LinearLayout column = new LinearLayout(this);
            column.setOrientation(LinearLayout.VERTICAL);
            MaterialButton tabButton = button(labels[i], () -> {
                selectedTab = tabIndex;
                updateSelectorTabSelection(tabButtons, labels);
                for (int j = 0; j < tabUnderlines.size(); j++) {
                    tabUnderlines.get(j).setBackgroundColor(
                            j == selectedTab ? Ui.ACCENT : Ui.OUTLINE);
                }
                syncDownloadAllRow();
                rebuildSelectorRows();
            });
            tabButton.setCheckable(true);
            styleTabButton(tabButton);
            tabButton.setGravity(Gravity.CENTER);
            column.addView(tabButton, new LinearLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));
            View underline = new View(this);
            underline.setBackgroundColor(i == selectedTab ? Ui.ACCENT : Ui.OUTLINE);
            underline.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            column.addView(underline, new LinearLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT, dp(2)));
            tabUnderlines.add(underline);
            tabs.addView(column, new LinearLayout.LayoutParams(0,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tabButtons.add(tabButton);
        }
        root.addView(tabs, matchWrapWithTop(12));
        updateSelectorTabSelection(tabButtons, labels);

        LinearLayout downloadAllRow = new LinearLayout(this);
        downloadAllRow.setOrientation(LinearLayout.HORIZONTAL);
        downloadAllRow.setGravity(Gravity.CENTER_VERTICAL);
        downloadAllRow.setPadding(0, dp(4), 0, dp(4));
        downloadAllStatus = Ui.text(this, "", 13, Ui.MUTED, false);
        downloadAllRow.addView(downloadAllStatus, new LinearLayout.LayoutParams(0,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        downloadAllButton = button("Unduh Semua Audio", this::onDownloadAllButton);
        downloadAllRow.addView(downloadAllButton, new LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT, dp(48)));
        downloadAllRow.setTag("downloadAllRow");
        root.addView(downloadAllRow, Ui.matchWrap());
        syncDownloadAllRow();

        selectorList = new RecyclerView(this);
        selectorList.setLayoutManager(new LinearLayoutManager(this));
        selectorAdapter = new SelectorAdapter();
        selectorList.setAdapter(selectorAdapter);
        selectorList.setItemAnimator(null);
        selectorList.setItemViewCacheSize(8);
        selectorList.setVerticalScrollBarEnabled(false);
        root.addView(selectorList, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        selectorPage = root;
        setContentView(root);
        rebuildSelectorRows();
        if (externalDisplay != null) externalDisplay.refreshReadingContent();
    }

    private View buildResumeCard() {
        QuranData.Ayah last = currentAyah();
        QuranData.Surah lastSurah = data.surah(last.surahNumber);
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.HORIZONTAL);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        hero.setPadding(dp(16), dp(12), dp(12), dp(12));
        hero.setBackground(Ui.shape(this, Ui.SURFACE, 8, 1, Ui.OUTLINE));
        hero.setClickable(true);
        hero.setFocusable(true);
        hero.setOnClickListener(v -> openAt(currentIndex));
        hero.setContentDescription("Lanjutkan membaca dari " + lastSurah.latinName + ", ayat " + last.number);

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        TextView kicker = Ui.text(this, "Lanjutkan membaca", 12, Ui.ACCENT, true);
        info.addView(kicker, Ui.matchWrap());
        TextView name = Ui.text(this, lastSurah.latinName + " · Ayat " + last.number, 20, Ui.TEXT, true);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setPadding(0, dp(4), 0, 0);
        info.addView(name, Ui.matchWrap());
        TextView detail = Ui.text(this, "Surah " + last.surahNumber + " · Juz " + last.juzNumber
                + " · ayat " + last.number + " dari " + lastSurah.verseCount, 12, Ui.MUTED, false);
        detail.setPadding(0, dp(2), 0, 0);
        info.addView(detail, Ui.matchWrap());
        LinearProgressIndicator progress = progressBar(lastSurah.verseCount, last.number, 4);
        info.addView(progress, matchWrapWithTop(12));
        hero.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView play = new ImageView(this);
        play.setImageResource(R.drawable.ic_play_arrow);
        play.setColorFilter(Ui.ON_ACCENT);
        play.setBackground(Ui.oval(this, Ui.ACCENT, 0, 0));
        play.setPadding(dp(10), dp(10), dp(10), dp(10));
        play.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams playParams = new LinearLayout.LayoutParams(dp(40), dp(40));
        playParams.setMargins(dp(14), 0, 0, 0);
        hero.addView(play, playParams);
        return hero;
    }

    private void updateSelectorTabSelection(List<MaterialButton> buttons, String[] labels) {
        selectedTab = Math.max(0, Math.min(selectedTab, buttons.size() - 1));
        for (int i = 0; i < buttons.size(); i++) {
            MaterialButton tabButton = buttons.get(i);
            boolean selected = i == selectedTab;
            tabButton.setChecked(selected);
            tabButton.setContentDescription("Tampilkan daftar " + labels[i] + (selected ? ", dipilih" : ""));
        }
    }

    private LinearProgressIndicator progressBar(int max, int value, int thicknessDp) {
        LinearProgressIndicator bar = new LinearProgressIndicator(this);
        bar.setIndeterminate(false);
        bar.setMax(Math.max(1, max));
        bar.setTrackThickness(dp(thicknessDp));
        bar.setTrackCornerRadius(dp(thicknessDp));
        bar.setIndicatorColor(Ui.ACCENT);
        bar.setTrackColor(Ui.OUTLINE);
        bar.setProgressCompat(Math.max(0, Math.min(value, Math.max(1, max))), false);
        bar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return bar;
    }

    private void openSearch() {
        searchQuery = "";
        renderSearch();
        EditText currentSearch = searchInput;
        if (currentSearch != null) {
            currentSearch.post(() -> {
                currentSearch.requestFocus();
                InputMethodManager inputMethod = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                if (inputMethod != null) inputMethod.showSoftInput(currentSearch, InputMethodManager.SHOW_IMPLICIT);
            });
        }
    }

    private void closeSearch() {
        EditText currentSearch = searchInput;
        if (currentSearch != null) {
            InputMethodManager inputMethod = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (inputMethod != null) inputMethod.hideSoftInputFromWindow(currentSearch.getWindowToken(), 0);
        }
        searchQuery = "";
        renderSelector();
    }

    private void renderSearch() {
        screen = Screen.SEARCH;
        applyKeepScreenOn();
        root = newPage();

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.addView(iconButton(R.drawable.ic_arrow_back, "Kembali ke beranda", this::closeSearch),
                new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView title = Ui.text(this, "Pencarian", 20, Ui.TEXT, true);
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setPadding(dp(12), 0, 0, 0);
        ViewCompat.setAccessibilityHeading(title, true);
        header.addView(title, new LinearLayout.LayoutParams(0, dp(48), 1f));
        root.addView(header, Ui.matchWrap());

        TextView searchLabel = Ui.text(this, "Cari", 14, Ui.TEXT, true);
        ViewCompat.setAccessibilityHeading(searchLabel, true);
        root.addView(searchLabel, matchWrapWithTop(12));

        EditText search = new EditText(this);
        searchInput = search;
        search.setSingleLine(true);
        search.setTextSize(16);
        search.setTextColor(Ui.TEXT);
        search.setHintTextColor(Ui.MUTED);
        search.setHint("Kata kunci atau 2:255");
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        // Short Voice Access name; the visible "Cari" label above carries the meaning.
        search.setContentDescription("Search");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            search.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        }
        search.setBackground(Ui.shape(this, Ui.SURFACE, 8, 1, Ui.OUTLINE));
        search.setPadding(dp(20), dp(12), dp(20), dp(12));
        search.setMinimumHeight(dp(48));
        if (!searchQuery.isEmpty()) search.setText(searchQuery);
        root.addView(search, matchWrapWithTop(4));

        searchResultSummary = Ui.text(this, "", 13, Ui.MUTED, false);
        searchResultSummary.setPadding(dp(4), dp(10), dp(4), dp(4));
        root.addView(searchResultSummary, Ui.matchWrap());

        FrameLayout resultsContainer = new FrameLayout(this);
        searchEmpty = Ui.text(this, "", 15, Ui.MUTED, false);
        searchEmpty.setGravity(Gravity.CENTER);
        searchEmpty.setPadding(dp(20), dp(20), dp(20), dp(20));
        resultsContainer.addView(searchEmpty, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        searchResults = new RecyclerView(this);
        searchResults.setLayoutManager(new LinearLayoutManager(this));
        searchResults.setVerticalScrollBarEnabled(false);
        searchResultAdapter = new SearchResultAdapter();
        searchResults.setAdapter(searchResultAdapter);
        resultsContainer.addView(searchResults, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(resultsContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s.toString();
                rebuildSearchResults();
            }
            @Override public void afterTextChanged(Editable s) { }
        });
        setContentView(root);
        rebuildSearchResults();
    }

    @SuppressLint("SetTextI18n")
    private void rebuildSearchResults() {
        if (searchResultAdapter == null || data == null) return;
        String query = searchQuery.trim();
        String folded = SearchText.fold(query);
        List<SearchResult> results = new ArrayList<>();
        if (query.isEmpty() || folded.isEmpty()) {
            searchResultAdapter.replace(results);
            searchResults.setVisibility(View.GONE);
            searchEmpty.setVisibility(View.VISIBLE);
            searchEmpty.setText("Masukkan kata untuk mencari terjemahan, Surah, Juz, nomor ayat, atau penanda.");
            searchResultSummary.setText("");
            return;
        }

        int[] verseReference = SearchText.parseVerseReference(query);
        Integer exactNumber = SearchText.parseSingleNumber(query);
        if (verseReference != null) {
            int index = data.indexOf(verseReference[0], verseReference[1]);
            if (index >= 0) {
                QuranData.Ayah ayah = data.ayahs.get(index);
                QuranData.Surah surah = data.surah(ayah.surahNumber);
                results.add(new SearchResult(index, "Referensi ayat",
                        surah.latinName + " · Ayat " + ayah.number,
                        "Surah " + surah.number + " · Juz " + ayah.juzNumber));
            }
        } else {
            for (QuranData.Surah surah : data.surahs) {
                String searchable = SearchText.foldFields(surah.latinName, surah.meaning, surah.arabicName,
                        String.valueOf(surah.number), String.valueOf(surah.verseCount), surah.revelation);
                if (exactNumber != null ? surah.number != exactNumber : !searchable.contains(folded)) continue;
                int index = data.indexOf(surah.number, 1);
                if (index >= 0) results.add(new SearchResult(index, "Surah", surah.latinName,
                        "Surah " + surah.number + " · " + surah.verseCount + " ayat · " + surah.revelation));
            }

            for (QuranData.Juz juz : data.juz) {
                QuranData.Surah start = data.surah(juz.startSurah);
                String searchable = SearchText.foldFields("juz " + juz.number, start.latinName,
                        start.arabicName, String.valueOf(juz.startSurah), String.valueOf(juz.startAyah));
                if (exactNumber != null ? juz.number != exactNumber : !searchable.contains(folded)) continue;
                int index = data.indexOf(juz.startSurah, juz.startAyah);
                if (index >= 0) results.add(new SearchResult(index, "Juz", "Juz " + juz.number,
                        "Mulai " + start.latinName + " · Ayat " + juz.startAyah));
            }

            for (int index = 0; index < data.ayahs.size(); index++) {
                QuranData.Ayah ayah = data.ayahs.get(index);
                if (!SearchText.translationMatches(ayah.translation, query)) continue;
                QuranData.Surah surah = data.surah(ayah.surahNumber);
                results.add(new SearchResult(index, "Hasil terjemahan",
                        surah.latinName + " · Ayat " + ayah.number,
                        "Surah " + surah.number + " · Juz " + ayah.juzNumber));
            }
        }

        List<int[]> saved = new ArrayList<>();
        for (String key : preferences.bookmarks()) {
            int[] verse = ReadingPreferences.parseBookmarkKey(key);
            if (verse != null) {
                int index = data.indexOf(verse[0], verse[1]);
                if (index >= 0) saved.add(new int[]{index, verse[0], verse[1]});
            }
        }
        Collections.sort(saved, new Comparator<int[]>() {
            @Override public int compare(int[] left, int[] right) {
                return left[0] - right[0];
            }
        });
        for (int[] item : saved) {
            QuranData.Ayah ayah = data.ayahs.get(item[0]);
            QuranData.Surah surah = data.surah(ayah.surahNumber);
            String searchable = SearchText.foldFields(surah.latinName, surah.meaning, surah.arabicName,
                    String.valueOf(ayah.surahNumber), String.valueOf(ayah.number),
                    String.valueOf(ayah.juzNumber));
            if (!searchable.contains(folded)) continue;
            results.add(new SearchResult(item[0], "Penanda",
                    surah.latinName + " · Ayat " + ayah.number,
                    "Surah " + ayah.surahNumber + " · Juz " + ayah.juzNumber));
        }

        searchResultAdapter.replace(results);
        if (results.isEmpty()) {
            searchResultSummary.setText("0 hasil");
            searchResults.setVisibility(View.GONE);
            searchEmpty.setVisibility(View.VISIBLE);
            searchEmpty.setText("Tidak ada hasil untuk “" + query + "”.");
        } else {
            searchResultSummary.setText(results.size() + " hasil");
            searchEmpty.setVisibility(View.GONE);
            searchResults.setVisibility(View.VISIBLE);
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Sleep timer
    // ---------------------------------------------------------------------------------------------

    String sleepTimerDescription() {
        long remaining = sleepTimerDeadline - SystemClock.elapsedRealtime();
        if (sleepTimerRunnable == null || remaining <= 0) {
            return "Timer tidur audio, mati. Ketuk untuk memilih 15, 30, 45, atau 60 menit";
        }
        long minutes = Math.max(1, (remaining + 59999) / 60000);
        return "Timer tidur audio aktif, sekitar " + minutes + " menit lagi. Ketuk untuk mengubah";
    }

    void setSleepTimer(int minutes) {
        cancelSleepTimer();
        if (minutes <= 0) {
            Toast.makeText(this, "Timer tidur dimatikan.", Toast.LENGTH_SHORT).show();
        } else {
            sleepTimerDeadline = SystemClock.elapsedRealtime() + minutes * 60000L;
            sleepTimerRunnable = () -> {
                sleepTimerRunnable = null;
                sleepTimerDeadline = 0;
                stopAudio(true);
                Toast.makeText(this, "Timer tidur selesai, audio dihentikan.",
                        Toast.LENGTH_LONG).show();
            };
            mainHandler.postDelayed(sleepTimerRunnable, minutes * 60000L);
            Toast.makeText(this, "Audio berhenti dalam " + minutes + " menit.",
                    Toast.LENGTH_SHORT).show();
        }
    }

    private void cancelSleepTimer() {
        if (sleepTimerRunnable != null) mainHandler.removeCallbacks(sleepTimerRunnable);
        sleepTimerRunnable = null;
        sleepTimerDeadline = 0;
    }

    // ---------------------------------------------------------------------------------------------
    // Offline audio downloads
    // ---------------------------------------------------------------------------------------------

    private String downloadDescription(QuranData.Surah surah) {
        if (downloads.isDownloading(surah.number)) {
            return "Mengunduh audio Surah " + surah.latinName + ", " + downloadProgressDone
                    + " dari " + downloadProgressTotal + " ayat. Ketuk untuk membatalkan";
        }
        if (downloads.isComplete(surah)) {
            return "Audio Surah " + surah.latinName + " sudah terunduh untuk offline. "
                    + "Ketuk untuk menghapus unduhan";
        }
        int done = downloads.downloadedCount(surah);
        return (done > 0 ? "Lanjutkan unduhan audio Surah " : "Unduh audio Surah ")
                + surah.latinName + " untuk diputar offline"
                + (done > 0 ? ", sudah " + done + " dari " + surah.verseCount + " ayat" : "");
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
                        allDoneCache = -1;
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
                    allDoneCache = -1;
                    refreshDownloadUi(surahNumber);
                    String name = data.surah(surahNumber).latinName;
                    Toast.makeText(QuranActivity.this, cancelled
                            ? "Unduhan " + name + " dibatalkan, yang sudah utuh tetap tersimpan."
                            : success ? "Audio " + name + " siap offline."
                            : "Unduhan " + name + " gagal, periksa internet lalu coba lagi.",
                            Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void refreshDownloadUi(int surahNumber) {
        if (screen == Screen.SELECTOR && selectorAdapter != null && selectedTab == 0) {
            selectorAdapter.notifyItemChanged(surahNumber - 1);
        }
        syncReadingDownloadButton();
        syncDownloadAllRow();
    }

    /** Counted once on a worker thread; invalidated only after a download/delete finishes. */
    private int cachedAllDone() {
        if (allDoneCache >= 0) return allDoneCache;
        if (!allDoneLoading && data != null) {
            allDoneLoading = true;
            final String edition = preferences.reciter();
            final QuranData snapshot = data;
            new Thread(() -> {
                final int counted = downloads.totalDownloadedCount(snapshot.surahs, edition);
                runOnUiThread(() -> {
                    allDoneLoading = false;
                    if (isFinishing() || isDestroyed()) return;
                    if (edition.equals(preferences.reciter())) {
                        allDoneCache = counted;
                        syncDownloadAllRow();
                    } else {
                        cachedAllDone();
                    }
                });
            }, "audio-count").start();
        }
        return -1;
    }

    private void syncDownloadAllRow() {
        if (downloadAllButton == null || data == null) return;
        View row = (View) downloadAllButton.getParent();
        if (row != null) row.setVisibility(selectedTab == 0 ? View.VISIBLE : View.GONE);
        if (downloads.isDownloadingAll()) {
            int percent = downloadAllTotal > 0 ? downloadAllDone * 100 / downloadAllTotal : 0;
            downloadAllStatus.setText("Mengunduh Surah " + downloadAllSurah + " · "
                    + downloadAllDone + "/" + downloadAllTotal + " ayat · " + percent + "%");
            downloadAllButton.setText("Batalkan");
            downloadAllButton.setContentDescription("Batalkan unduhan semua audio, "
                    + percent + " persen selesai");
        } else {
            int done = cachedAllDone();
            if (done < 0) {
                downloadAllStatus.setText("Menghitung audio offline…");
                return;
            }
            boolean complete = ReadingNav.isAllDownloaded(done, data.ayahs.size());
            downloadAllStatus.setText(complete
                    ? "Semua audio sudah terunduh."
                    : "Audio offline: " + done + " dari " + data.ayahs.size() + " ayat.");
            downloadAllButton.setVisibility(complete ? View.GONE : View.VISIBLE);
            downloadAllButton.setText("Unduh Semua Audio");
            downloadAllButton.setContentDescription(
                    "Unduh semua audio 114 Surah untuk offline");
        }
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
        downloadAllDone = Math.max(0, allDoneCache);
        downloadAllTotal = data.ayahs.size();
        downloadAllSurah = 1;
        syncDownloadAllRow();
        downloads.downloadAll(data.surahs, new AudioDownloads.AllListener() {
            @Override public void onProgress(int surahNumber, int done, int total) {
                runOnUiThread(() -> {
                    downloadAllSurah = surahNumber;
                    downloadAllDone = done;
                    downloadAllTotal = total;
                    syncDownloadAllRow();
                    if (screen == Screen.SELECTOR && selectorAdapter != null && selectedTab == 0) {
                        selectorAdapter.notifyItemChanged(surahNumber - 1);
                    }
                });
            }

            @Override public void onFinished(boolean success, boolean cancelled) {
                runOnUiThread(() -> {
                    allDoneCache = -1;
                    syncDownloadAllRow();
                    if (screen == Screen.SELECTOR) rebuildSelectorRows();
                    Toast.makeText(QuranActivity.this, cancelled
                            ? "Unduhan semua audio dibatalkan, yang sudah utuh tetap tersimpan."
                            : success ? "Semua audio siap offline."
                            : "Unduhan gagal, periksa internet lalu coba lagi.",
                            Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void syncReadingDownloadButton() {
        if (data == null) return;
        QuranData.Surah surah = data.surah(currentAyah().surahNumber);
        for (MaterialButton target : new MaterialButton[]{readingDownloadButton}) {
            if (target == null) continue;
            if (downloads.isDownloading(surah.number)) {
                target.setText("Mengunduh " + downloadProgressDone + "/" + downloadProgressTotal);
            } else if (downloads.isComplete(surah)) {
                target.setText("Audio " + surah.latinName + " offline ✓");
            } else {
                target.setText("Unduh audio " + surah.latinName);
            }
            target.setContentDescription(downloadDescription(surah));
        }
    }

    private static String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.ROOT, "%.0f KB", bytes / 1024.0);
        return String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    // ---------------------------------------------------------------------------------------------
    // Home list (RecyclerView: only visible rows are built)
    // ---------------------------------------------------------------------------------------------

    private static final class SelectorRow {
        String badge;
        String title;
        String details;
        String arabicName;
        String openDescription;
        int index;
        boolean bookmark;
        int surahNumber; // >0 only on the Surah tab, for the download button
    }

    private void rebuildSelectorRows() {
        if (selectorAdapter == null || data == null) return;
        List<SelectorRow> rows = new ArrayList<>();
        if (selectedTab == 0) {
            for (QuranData.Surah surah : data.surahs) {
                SelectorRow row = new SelectorRow();
                row.badge = String.valueOf(surah.number);
                row.title = surah.latinName;
                row.details = surah.meaning + " · " + surah.verseCount + " ayat · " + surah.revelation;
                row.arabicName = surah.arabicName;
                row.openDescription = "Buka Surah " + surah.latinName + ", "
                        + surah.verseCount + " ayat";
                row.index = data.indexOf(surah.number, 1);
                row.surahNumber = surah.number;
                rows.add(row);
            }
        } else if (selectedTab == 1) {
            for (QuranData.Juz juz : data.juz) {
                QuranData.Surah start = data.surah(juz.startSurah);
                SelectorRow row = new SelectorRow();
                row.badge = String.valueOf(juz.number);
                row.title = "Juz " + juz.number;
                row.details = "Mulai " + start.latinName + " · Ayat " + juz.startAyah;
                row.arabicName = start.arabicName;
                row.openDescription = "Buka Juz " + juz.number + ", mulai " + start.latinName
                        + " ayat " + juz.startAyah;
                row.index = data.indexOf(juz.startSurah, juz.startAyah);
                rows.add(row);
            }
        } else {
            List<int[]> saved = new ArrayList<>();
            for (String key : preferences.bookmarks()) {
                int[] verse = ReadingPreferences.parseBookmarkKey(key);
                if (verse != null) {
                    int index = data.indexOf(verse[0], verse[1]);
                    if (index >= 0) saved.add(new int[]{index, verse[0], verse[1]});
                }
            }
            Collections.sort(saved, (left, right) -> left[0] - right[0]);
            for (int[] item : saved) {
                QuranData.Ayah ayah = data.ayahs.get(item[0]);
                QuranData.Surah surah = data.surah(ayah.surahNumber);
                SelectorRow row = new SelectorRow();
                row.badge = String.valueOf(ayah.number);
                row.title = surah.latinName + " · Ayat " + ayah.number;
                row.details = "Surah " + ayah.surahNumber + " · Juz " + ayah.juzNumber;
                row.arabicName = surah.arabicName;
                row.openDescription = "Buka penanda " + row.title;
                row.index = item[0];
                row.bookmark = true;
                rows.add(row);
            }
        }
        selectorAdapter.replace(rows, selectedTab == 2
                ? "Belum ada penanda. Tekan lama kartu ayat untuk membuka konfirmasi Simpan."
                : "Tidak ada hasil.");
    }

    private final class SelectorHolder extends RecyclerView.ViewHolder {
        final LinearLayout body;
        final TextView badge;
        final TextView title;
        final TextView details;
        final TextView arabic;
        final MaterialButton audio;
        final MaterialButton download;
        final MaterialButton remove;
        final TextView empty;

        SelectorHolder(LinearLayout root, LinearLayout body, TextView badge, TextView title,
                       TextView details, TextView arabic, MaterialButton audio,
                       MaterialButton download, MaterialButton remove, TextView empty) {
            super(root);
            this.body = body;
            this.badge = badge;
            this.title = title;
            this.details = details;
            this.arabic = arabic;
            this.audio = audio;
            this.download = download;
            this.remove = remove;
            this.empty = empty;
        }
    }

    private final class SelectorAdapter extends RecyclerView.Adapter<SelectorHolder> {
        private final List<SelectorRow> rows = new ArrayList<>();
        private String emptyMessage = "";

        void replace(List<SelectorRow> replacement, String empty) {
            rows.clear();
            rows.addAll(replacement);
            emptyMessage = empty;
            notifyDataSetChanged();
        }

        @Override public int getItemCount() {
            return Math.max(1, rows.size());
        }

        @Override
        public SelectorHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            LinearLayout root = new LinearLayout(QuranActivity.this);
            root.setOrientation(LinearLayout.VERTICAL);
            TextView empty = Ui.text(QuranActivity.this, "", 15, Ui.MUTED, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(16), dp(28), dp(16), dp(28));
            root.addView(empty, Ui.matchWrap());

            LinearLayout row = new LinearLayout(QuranActivity.this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutParams(new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(72)));
            root.addView(row);
            View divider = Ui.hairline(QuranActivity.this);
            root.addView(divider, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1))));

            LinearLayout body = new LinearLayout(QuranActivity.this);
            body.setOrientation(LinearLayout.HORIZONTAL);
            body.setGravity(Gravity.CENTER_VERTICAL);
            body.setPadding(dp(4), dp(8), dp(4), dp(8));
            body.setClickable(true);
            body.setFocusable(true);
            Ui.pressable(body);

            TextView badge = Ui.text(QuranActivity.this, "", 13, Ui.MUTED, true);
            badge.setGravity(Gravity.CENTER);
            badge.setSingleLine(true);
            badge.setIncludeFontPadding(false);
            badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            body.addView(badge, new LinearLayout.LayoutParams(dp(36), dp(48)));

            LinearLayout texts = new LinearLayout(QuranActivity.this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setPadding(dp(8), 0, dp(8), 0);
            TextView title = Ui.text(QuranActivity.this, "", 16, Ui.TEXT, true);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            texts.addView(title, Ui.matchWrap());
            TextView details = Ui.text(QuranActivity.this, "", 12, Ui.MUTED, false);
            details.setMaxLines(2);
            details.setEllipsize(TextUtils.TruncateAt.END);
            details.setPadding(0, dp(2), 0, 0);
            texts.addView(details, Ui.matchWrap());
            body.addView(texts, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView arabic = Ui.text(QuranActivity.this, "", 20, Ui.ACCENT, false);
            arabic.setTypeface(Ui.amiri(QuranActivity.this));
            arabic.setGravity(Gravity.RIGHT);
            arabic.setTextDirection(View.TEXT_DIRECTION_RTL);
            arabic.setSingleLine(true);
            arabic.setEllipsize(TextUtils.TruncateAt.END);
            arabic.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            body.addView(arabic, new LinearLayout.LayoutParams(dp(88),
                    ViewGroup.LayoutParams.WRAP_CONTENT));

            row.addView(body, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1f));

            MaterialButton audio = iconButton(R.drawable.ic_volume, "Putar audio", null);
            row.addView(audio, new LinearLayout.LayoutParams(dp(48), dp(48)));
            MaterialButton download = iconButton(R.drawable.ic_download, "Unduh audio offline", null);
            row.addView(download, new LinearLayout.LayoutParams(dp(48), dp(48)));
            MaterialButton remove = iconButton(R.drawable.ic_delete, "Hapus penanda", null);
            row.addView(remove, new LinearLayout.LayoutParams(dp(48), dp(48)));
            return new SelectorHolder(root, body, badge, title, details, arabic,
                    audio, download, remove, empty);
        }

        @Override
        public void onBindViewHolder(SelectorHolder holder, int position) {
            boolean isEmpty = rows.isEmpty();
            holder.empty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
            holder.body.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
            holder.audio.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
            if (isEmpty) {
                holder.empty.setText(emptyMessage);
                holder.download.setVisibility(View.GONE);
                holder.remove.setVisibility(View.GONE);
                return;
            }
            SelectorRow row = rows.get(position);
            QuranData.Ayah ayah = data.ayahs.get(row.index);
            QuranData.Surah surah = data.surah(ayah.surahNumber);
            holder.badge.setText(row.badge);
            holder.badge.setTextSize(row.badge.length() > 2 ? 12 : 13);
            holder.title.setText(row.title);
            holder.details.setText(row.details);
            holder.arabic.setText(row.arabicName);
            holder.body.setContentDescription(row.openDescription);
            holder.body.setOnClickListener(v -> openAt(row.index,
                    selectedTab == 1 ? ReadingNav.MODE_JUZ : ReadingNav.MODE_SURAH));
            holder.audio.setContentDescription("Putar audio "
                    + Reciters.displayName(preferences.reciter()) + " dari "
                    + surah.latinName + " ayat " + ayah.number);
            holder.audio.setOnClickListener(v -> playFrom(row.index,
                    selectedTab == 1 ? ReadingNav.MODE_JUZ : ReadingNav.MODE_SURAH));
            if (row.surahNumber > 0) {
                QuranData.Surah target = data.surah(row.surahNumber);
                holder.download.setVisibility(View.VISIBLE);
                holder.download.setIcon(AppCompatResources.getDrawable(QuranActivity.this,
                        downloads.isComplete(target) ? R.drawable.ic_check : R.drawable.ic_download));
                holder.download.setContentDescription(downloadDescription(target));
                holder.download.setOnClickListener(v -> onDownloadButton(target));
            } else {
                holder.download.setVisibility(View.GONE);
            }
            if (row.bookmark) {
                holder.remove.setVisibility(View.VISIBLE);
                holder.remove.setContentDescription("Hapus penanda " + surah.latinName
                        + " ayat " + ayah.number);
                holder.remove.setOnClickListener(v -> {
                    preferences.removeBookmark(ayah.surahNumber, ayah.number);
                    rebuildSelectorRows();
                });
            } else {
                holder.remove.setVisibility(View.GONE);
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Reading screen
    // ---------------------------------------------------------------------------------------------

    private void renderReading() {
        if (data == null) return;
        screen = Screen.READING;
        applyKeepScreenOn();
        searchInput = null;
        searchResults = null;
        searchResultAdapter = null;
        searchResultSummary = null;
        searchEmpty = null;
        QuranData.Ayah current = currentAyah();
        QuranData.Surah surah = data.surah(current.surahNumber);
        // The passage starts at the active ayat, so a selection outside it can no longer be shown.
        int lastIndexInSurah = data.indexOf(surah.number, surah.verseCount);
        if (selectedAyahIndex >= 0
                && (selectedAyahIndex < currentIndex || selectedAyahIndex > lastIndexInSurah)) {
            selectedAyahIndex = -1;
        }
        if (readingPage != null && readingPassage != null && passageAdapter != null) {
            // Cached reader page: no new Views, RecyclerView or adapter; only dynamic parts change.
            setContentView(readingPage);
            refreshReadingForCurrentAyah();
            return;
        }
        root = newPage();
        audioStatus = null;

        // Header: back + title/location + settings, then ONE thin nav row (Surah or Juz, never both).
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        MaterialButton back = iconButton(R.drawable.ic_arrow_back, "Kembali ke daftar Surah, Juz, dan penanda",
                this::renderSelector);
        header.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER);
        heading.setOrientation(LinearLayout.VERTICAL);
        readingTitle = Ui.text(this, surah.latinName, 19, Ui.TEXT, true);
        readingTitle.setGravity(Gravity.CENTER);
        readingTitle.setSingleLine(true);
        readingTitle.setEllipsize(TextUtils.TruncateAt.END);
        readingTitle.setContentDescription("Surah " + surah.latinName);
        ViewCompat.setAccessibilityHeading(readingTitle, true);
        readingLocation = Ui.text(this, getString(R.string.reading_location, current.surahNumber,
                current.juzNumber, current.number), 12, Ui.MUTED, false);
        readingLocation.setGravity(Gravity.CENTER);
        readingLocation.setSingleLine(true);
        readingLocation.setEllipsize(TextUtils.TruncateAt.END);
        heading.addView(readingTitle, Ui.matchWrap());
        heading.addView(readingLocation, Ui.matchWrap());
        LinearLayout.LayoutParams headingParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        headingParams.setMargins(dp(6), 0, dp(6), 0);
        header.addView(heading, headingParams);
        MaterialButton settings = iconButton(R.drawable.ic_settings, "Buka pengaturan bacaan dan audio",
                this::openSettings);
        header.addView(settings, new LinearLayout.LayoutParams(dp(48), dp(48)));
        root.addView(header, Ui.matchWrap());

        navRow = new LinearLayout(this);
        navRow.setOrientation(LinearLayout.HORIZONTAL);
        navRow.setGravity(Gravity.CENTER);
        navPrev = navCell();
        navCurrent = navCell();
        navCurrent.setClickable(false);
        navNext = navCell();
        navRow.addView(navPrev, new LinearLayout.LayoutParams(0, dp(48), 1f));
        navRow.addView(navSeparator(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(48)));
        navRow.addView(navCurrent, new LinearLayout.LayoutParams(0, dp(48), 1f));
        navRow.addView(navSeparator(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(48)));
        navRow.addView(navNext, new LinearLayout.LayoutParams(0, dp(48), 1f));
        root.addView(navRow, Ui.matchWrap());

        readingProgress = progressBar(surah.verseCount, current.number, 2);
        root.addView(readingProgress, matchWrapWithTop(4));

        // Reading controls, centred with an even 8 dp gap: play, refresh, previous, next.
        // Each control is a 48 dp touch target around a 40 dp visual (play: green circle).
        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        readingAudioButton = barButton(R.drawable.ic_play_arrow,
                "Putar audio " + Reciters.displayName(preferences.reciter()) + " untuk ayat aktif",
                this::toggleAudio);
        readingAudioButton.setBackgroundTintList(ColorStateList.valueOf(Ui.ACCENT));
        readingAudioButton.setIconTint(ColorStateList.valueOf(Ui.ON_ACCENT));
        readingAudioButton.setCornerRadius(dp(20));
        readingAudioButton.setInsetTop(dp(4));
        readingAudioButton.setInsetBottom(dp(4));
        addReadingControl(controls, readingAudioButton);
        MaterialButton refreshButton = barButton(R.drawable.ic_refresh,
                "Putar ulang audio ayat aktif", this::startAudio);
        addReadingControl(controls, refreshButton);
        previousButton = barButton(R.drawable.ic_arrow_back, "Ke ayat sebelumnya", () -> moveBy(-1));
        addReadingControl(controls, previousButton);
        nextButton = barButton(R.drawable.ic_arrow_forward, "Ke ayat berikutnya", () -> moveBy(1));
        addReadingControl(controls, nextButton);
        root.addView(controls, Ui.matchWrap());
        root.addView(Ui.hairline(this), Ui.hairlineParams(this, 0));

        // The passage lists the remaining ayat of the active Surah, below a scrolling Surah header
        // card. A RecyclerView only builds the cards on screen, so long Surahs open and scroll
        // smoothly; the adapter lives as long as this page and only gets new data on Surah change.
        phonePassageFirstIndex = currentIndex;
        phonePassageCount = lastIndexInSurah - currentIndex + 1;
        readingPassage = new RecyclerView(this);
        passageLayout = new LinearLayoutManager(this);
        passageAdapter = new AyahAdapter();
        passageLayout.setInitialPrefetchItemCount(4);
        readingPassage.setLayoutManager(passageLayout);
        readingPassage.setAdapter(passageAdapter);
        readingPassage.setItemAnimator(null);
        readingPassage.setItemViewCacheSize(8);
        readingPassage.setClipToPadding(false);
        readingPassage.setPadding(0, dp(2), 0, dp(10));
        readingPassage.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout.LayoutParams passageParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        passageParams.topMargin = dp(4);
        root.addView(readingPassage, passageParams);
        readingPassage.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(RecyclerView view, int dx, int dy) {
                if (dy != 0) updateActiveAyahFromScroll();
            }

            @Override public void onScrollStateChanged(RecyclerView view, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_IDLE) flushScrollSync();
            }
        });
        readingPassage.addOnItemTouchListener(new RecyclerView.SimpleOnItemTouchListener() {
            @Override public boolean onInterceptTouchEvent(RecyclerView view, MotionEvent event) {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN && autoScrolling) {
                    stopAutoScroll();
                }
                return false;
            }
        });

        audioStatus = Ui.text(this, audioMessage, 12, Ui.MUTED, false);
        audioStatus.setGravity(Gravity.CENTER);
        audioStatus.setPadding(dp(8), dp(6), dp(8), 0);
        audioStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        root.addView(audioStatus, Ui.matchWrap());
        readingPage = root;
        setContentView(root);
        syncReadingHeader();
        syncReadingControls();
        if (externalDisplay != null) externalDisplay.refreshReadingContent();
    }

    /** One tappable (or plain) cell of the thin Surah/Juz navigation row: 13 sp, muted, centred. */
    private TextView navCell() {
        TextView cell = Ui.text(this, "", 13, Ui.MUTED, false);
        cell.setGravity(Gravity.CENTER);
        cell.setSingleLine(true);
        cell.setEllipsize(TextUtils.TruncateAt.END);
        cell.setPadding(dp(4), 0, dp(4), 0);
        cell.setClickable(true);
        cell.setFocusable(true);
        Ui.pressable(cell);
        return cell;
    }

    private TextView navSeparator() {
        TextView bar = Ui.text(this, "|", 13, Ui.MUTED, false);
        bar.setGravity(Gravity.CENTER);
        bar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return bar;
    }

    /**
     * SURAH mode: "‹ 35. Fatir | 36. Ya-Sin | 37. As-Saffat ›"; JUZ mode:
     * "‹ Juz 21 | Juz 22 | Juz 23 ›". Never both. Ends have no neighbour: blank, no action.
     */
    private void syncNavRow(QuranData.Ayah current) {
        if (navPrev == null || navCurrent == null || navNext == null) return;
        if (readingNavMode == ReadingNav.MODE_JUZ) {
            int prev = ReadingNav.prevJuz(current.juzNumber);
            int next = ReadingNav.nextJuz(current.juzNumber);
            bindNavCell(navPrev, prev == -1 ? null : "‹ Juz " + prev,
                    prev == -1 ? null : "Ke awal Juz " + prev, prev == -1 ? null : () -> openJuz(prev));
            navCurrent.setText("Juz " + current.juzNumber);
            navCurrent.setContentDescription("Juz " + current.juzNumber + ", sedang dibaca");
            bindNavCell(navNext, next == -1 ? null : "Juz " + next + " ›",
                    next == -1 ? null : "Ke awal Juz " + next, next == -1 ? null : () -> openJuz(next));
        } else {
            int prev = ReadingNav.prevSurah(current.surahNumber);
            int next = ReadingNav.nextSurah(current.surahNumber);
            bindNavCell(navPrev, prev == -1 ? null : "‹ " + prev + ". " + data.surah(prev).latinName,
                    prev == -1 ? null : "Ke awal Surah " + data.surah(prev).latinName,
                    prev == -1 ? null : () -> openSurah(prev));
            navCurrent.setText(current.surahNumber + ". " + data.surah(current.surahNumber).latinName);
            navCurrent.setContentDescription("Surah " + data.surah(current.surahNumber).latinName
                    + ", sedang dibaca");
            bindNavCell(navNext, next == -1 ? null : next + ". " + data.surah(next).latinName + " ›",
                    next == -1 ? null : "Ke awal Surah " + data.surah(next).latinName,
                    next == -1 ? null : () -> openSurah(next));
        }
    }

    private void bindNavCell(TextView cell, String label, String description, Runnable action) {
        cell.setText(label == null ? "" : label);
        cell.setContentDescription(description);
        cell.setEnabled(action != null);
        cell.setClickable(action != null);
        cell.setOnClickListener(action == null ? null : v -> action.run());
    }

    private void addReadingControl(LinearLayout row, MaterialButton button) {
        FrameLayout cell = new FrameLayout(this);
        cell.addView(button, new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.CENTER));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(48), dp(48));
        params.setMargins(dp(4), 0, dp(4), 0);
        row.addView(cell, params);
    }

    private static final class SearchResult {
        final int ayahIndex;
        final String category;
        final String title;
        final String details;

        SearchResult(int ayahIndex, String category, String title, String details) {
            this.ayahIndex = ayahIndex;
            this.category = category;
            this.title = title;
            this.details = details;
        }
    }

    private final class SearchResultHolder extends RecyclerView.ViewHolder {
        final LinearLayout card;
        final TextView category;
        final TextView title;
        final TextView details;
        final TextView excerpt;

        SearchResultHolder(LinearLayout card, TextView category, TextView title,
                           TextView details, TextView excerpt) {
            super(card);
            this.card = card;
            this.category = category;
            this.title = title;
            this.details = details;
            this.excerpt = excerpt;
        }
    }

    private final class SearchResultAdapter extends RecyclerView.Adapter<SearchResultHolder> {
        private final List<SearchResult> results = new ArrayList<>();

        void replace(List<SearchResult> replacement) {
            int oldSize = results.size();
            results.clear();
            if (oldSize > 0) notifyItemRangeRemoved(0, oldSize);
            results.addAll(replacement);
            if (!replacement.isEmpty()) notifyItemRangeInserted(0, replacement.size());
        }

        @Override
        public SearchResultHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            LinearLayout card = new LinearLayout(QuranActivity.this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(8), dp(12), dp(8), dp(12));
            Ui.pressable(card);
            card.setClickable(true);
            card.setFocusable(true);
            RecyclerView.LayoutParams params = new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = 0;
            card.setLayoutParams(params);

            TextView category = Ui.text(QuranActivity.this, "", 12, Ui.ACCENT, true);
            card.addView(category, Ui.matchWrap());
            TextView title = Ui.text(QuranActivity.this, "", 17, Ui.TEXT, true);
            title.setPadding(0, dp(3), 0, 0);
            card.addView(title, Ui.matchWrap());
            TextView details = Ui.text(QuranActivity.this, "", 12, Ui.MUTED, false);
            details.setPadding(0, dp(2), 0, 0);
            card.addView(details, Ui.matchWrap());
            TextView excerpt = Ui.text(QuranActivity.this, "", 14, Ui.TEXT, false);
            excerpt.setMaxLines(3);
            excerpt.setEllipsize(TextUtils.TruncateAt.END);
            excerpt.setPadding(0, dp(8), 0, 0);
            card.addView(excerpt, Ui.matchWrap());
            return new SearchResultHolder(card, category, title, details, excerpt);
        }

        @Override
        public void onBindViewHolder(SearchResultHolder holder, int position) {
            SearchResult result = results.get(position);
            QuranData.Ayah ayah = data.ayahs.get(result.ayahIndex);
            String excerpt = translationExcerpt(ayah.translation);
            holder.category.setText(result.category);
            holder.title.setText(result.title);
            holder.details.setText(result.details);
            holder.excerpt.setText(excerpt);
            holder.card.setContentDescription(result.category + ". " + result.title + ". "
                    + result.details + ". Terjemahan: " + excerpt + ". Buka ayat.");
            holder.card.setOnClickListener(view -> openAt(result.ayahIndex, ReadingNav.MODE_SURAH));
        }

        @Override
        public int getItemCount() {
            return results.size();
        }
    }

    private static String translationExcerpt(String translation) {
        if (translation == null) return "";
        String text = translation.trim();
        if (text.length() <= 180) return text;
        int end = text.lastIndexOf(' ', 180);
        if (end < 120) end = 177;
        return text.substring(0, end).trim() + "…";
    }

    /** One ayat card in the phone passage. Views are created once per holder and re-bound. */
    private final class AyahHolder extends RecyclerView.ViewHolder {
        final LinearLayout card;
        final TextView badge;
        final TextView marker;
        final ImageView bookmarkMark;
        final TextView arabic;
        final TextView latinLabel;
        final TextView latin;
        final TextView translationLabel;
        final TextView translation;

        AyahHolder(LinearLayout card, TextView badge, TextView marker, ImageView bookmarkMark,
                   TextView arabic, TextView latinLabel, TextView latin,
                   TextView translationLabel, TextView translation) {
            super(card);
            this.card = card;
            this.badge = badge;
            this.marker = marker;
            this.bookmarkMark = bookmarkMark;
            this.arabic = arabic;
            this.latinLabel = latinLabel;
            this.latin = latin;
            this.translationLabel = translationLabel;
            this.translation = translation;
        }
    }

    private static final int VIEW_HEADER = 0;
    private static final int VIEW_AYAH = 1;

    private final class SurahHeaderHolder extends RecyclerView.ViewHolder {
        final TextView arabicName;
        final TextView latinName;
        final TextView meta;
        final TextView basmala;

        SurahHeaderHolder(LinearLayout root, TextView arabicName, TextView latinName, TextView meta,
                          TextView basmala) {
            super(root);
            this.arabicName = arabicName;
            this.latinName = latinName;
            this.meta = meta;
            this.basmala = basmala;
        }
    }

    /** Position 0 is the Surah header card; ayat follow at positions 1..count. */
    private final class AyahAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        @Override
        public int getItemViewType(int position) {
            return position == 0 ? VIEW_HEADER : VIEW_AYAH;
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            return viewType == VIEW_HEADER ? createSurahHeaderHolder() : createAyahHolder();
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            if (position == 0) {
                bindSurahHeader((SurahHeaderHolder) holder);
            } else {
                bindAyah((AyahHolder) holder, phonePassageFirstIndex + position - 1);
            }
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position, List<Object> payloads) {
            if (position == 0) {
                bindSurahHeader((SurahHeaderHolder) holder);
            } else if (payloads.contains(PAYLOAD_STATE)) {
                // Active/selected highlight only: texts are not re-measured.
                bindAyahState((AyahHolder) holder, phonePassageFirstIndex + position - 1);
            } else {
                bindAyah((AyahHolder) holder, phonePassageFirstIndex + position - 1);
            }
        }

        @Override
        public int getItemCount() {
            return phonePassageCount + 1;
        }
    }

    /**
     * Ornamental Surah header: double frame drawn in code (2 dp OUTLINE border, 3 dp gap,
     * 1 dp outer line), Arabic name, Latin name, "Surah N · Juz M · X Ayat", and under it the
     * Basmala line (not for At-Taubah).
     */
    private SurahHeaderHolder createSurahHeaderHolder() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setLayoutParams(new RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        wrap.setPadding(dp(2), dp(8), dp(2), dp(4));

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackground(Ui.shape(this, Ui.BG, 10, 1, Ui.ACCENT));
        outer.setPadding(dp(3), dp(3), dp(3), dp(3));
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setGravity(Gravity.CENTER_HORIZONTAL);
        inner.setBackground(Ui.shape(this, Ui.SURFACE, 8, 2, Ui.OUTLINE));
        inner.setPadding(dp(12), dp(14), dp(12), dp(14));
        outer.addView(inner, Ui.matchWrap());
        wrap.addView(outer, Ui.matchWrap());

        TextView arabicName = Ui.text(this, "", 26, Ui.TEXT, false);
        arabicName.setTypeface(Ui.amiri(this));
        arabicName.setGravity(Gravity.CENTER);
        arabicName.setTextDirection(View.TEXT_DIRECTION_RTL);
        arabicName.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        inner.addView(arabicName, Ui.matchWrap());
        TextView latinName = Ui.text(this, "", 15, Ui.TEXT, true);
        latinName.setGravity(Gravity.CENTER);
        latinName.setPadding(0, dp(4), 0, 0);
        inner.addView(latinName, Ui.matchWrap());
        TextView meta = Ui.text(this, "", 13, Ui.MUTED, false);
        meta.setGravity(Gravity.CENTER);
        meta.setPadding(0, dp(2), 0, 0);
        inner.addView(meta, Ui.matchWrap());

        TextView basmala = Ui.text(this, "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ", 20, Ui.TEXT, false);
        basmala.setTypeface(Ui.amiri(this));
        basmala.setGravity(Gravity.CENTER);
        basmala.setTextDirection(View.TEXT_DIRECTION_RTL);
        basmala.setPadding(0, dp(12), 0, dp(4));
        basmala.setContentDescription("Bismillahirrahmanirrahim");
        wrap.addView(basmala, Ui.matchWrap());
        return new SurahHeaderHolder(wrap, arabicName, latinName, meta, basmala);
    }

    private void bindSurahHeader(SurahHeaderHolder holder) {
        QuranData.Ayah first = data.ayahs.get(Math.max(0, Math.min(phonePassageFirstIndex,
                data.ayahs.size() - 1)));
        QuranData.Surah surah = data.surah(first.surahNumber);
        QuranData.Ayah surahStart = data.ayahs.get(data.indexOf(surah.number, 1));
        holder.arabicName.setText(surah.arabicName);
        holder.latinName.setText(surah.latinName);
        holder.meta.setText("Surah " + surah.number + " · Juz " + surahStart.juzNumber + " · "
                + surah.verseCount + " Ayat");
        holder.meta.setContentDescription("Surah " + surah.number + ", Juz " + surahStart.juzNumber
                + ", " + surah.verseCount + " ayat");
        boolean showBasmala = surah.number != 9;   // At-Taubah has no Basmala
        holder.basmala.setVisibility(showBasmala ? View.VISIBLE : View.GONE);
        holder.basmala.setTextColor(playingBismillah ? Ui.ACCENT : Ui.TEXT);
        basmalaView = holder.basmala;
    }

    @SuppressLint("RtlHardcoded")
    private AyahHolder createAyahHolder() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setClickable(true);
        card.setFocusable(true);
        RecyclerView.LayoutParams cardParams = new RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = 0;
        card.setLayoutParams(cardParams);
        View sideBar = new View(this);
        sideBar.setTag("sideBar");
        sideBar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        card.addView(sideBar, new LinearLayout.LayoutParams(dp(3),
                ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(dp(13), dp(14), dp(8), dp(16));
        card.addView(inner, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView badge = Ui.text(this, "", 13, Ui.MUTED, true);
        badge.setGravity(Gravity.CENTER);
        badge.setSingleLine(true);
        badge.setIncludeFontPadding(false);
        badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        top.addView(badge, new LinearLayout.LayoutParams(dp(36), dp(24)));
        TextView marker = Ui.text(this, "", 12, Ui.MUTED, true);
        marker.setLetterSpacing(0.04f);
        LinearLayout.LayoutParams markerParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        markerParams.setMargins(dp(10), 0, dp(8), 0);
        top.addView(marker, markerParams);
        ImageView bookmarkMark = new ImageView(this);
        bookmarkMark.setImageResource(R.drawable.ic_bookmark_filled);
        bookmarkMark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        top.addView(bookmarkMark, new LinearLayout.LayoutParams(dp(22), dp(22)));
        inner.addView(top, Ui.matchWrap());

        TextView arabic = Ui.text(this, "", preferences.fontArabic(), Ui.TEXT, false);
        arabic.setTypeface(Ui.amiri(this));
        arabic.setGravity(Gravity.RIGHT);
        arabic.setTextDirection(View.TEXT_DIRECTION_RTL);
        arabic.setLineSpacing(dp(10), 1.05f);
        arabic.setPadding(0, dp(16), 0, dp(14));
        inner.addView(arabic, Ui.matchWrap());

        View divider = new View(this);
        divider.setBackgroundColor(Ui.OUTLINE);
        inner.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        TextView latinLabel = Ui.text(this, "Transliterasi", 12, Ui.ACCENT, true);
        latinLabel.setPadding(0, dp(12), 0, 0);
        inner.addView(latinLabel, Ui.matchWrap());
        TextView latin = Ui.text(this, "", preferences.fontLatin(), Ui.TEXT, false);
        latin.setTypeface(Typeface.DEFAULT, Typeface.ITALIC);
        latin.setLineSpacing(dp(3), 1.0f);
        latin.setPadding(0, dp(4), 0, dp(2));
        inner.addView(latin, Ui.matchWrap());

        TextView translationLabel = Ui.text(this, "Terjemahan Kemenag", 12, Ui.ACCENT, true);
        translationLabel.setPadding(0, dp(12), 0, 0);
        inner.addView(translationLabel, Ui.matchWrap());
        TextView translation = Ui.text(this, "", preferences.fontTranslation(), Ui.TEXT, false);
        translation.setLineSpacing(dp(3), 1.0f);
        translation.setPadding(0, dp(4), 0, 0);
        inner.addView(translation, Ui.matchWrap());

        final AyahHolder holder = new AyahHolder(card, badge, marker, bookmarkMark, arabic, latinLabel,
                latin, translationLabel, translation);
        card.setOnLongClickListener(view -> {
            confirmHolderAyahBookmark(holder);
            return true;
        });
        // TalkBack and Voice Access open the same save/remove confirmation as a long press.
        ViewCompat.addAccessibilityAction(card, "Penanda, salin, atau bagikan ayat", (view, arguments) -> {
            confirmHolderAyahBookmark(holder);
            return true;
        });
        inner.addView(Ui.hairline(this), Ui.hairlineParams(this, 14));
        return holder;
    }

    private void confirmHolderAyahBookmark(AyahHolder holder) {
        int position = holder.getBindingAdapterPosition();
        if (position == RecyclerView.NO_POSITION) return;
        if (position < 1) return;
        confirmBookmarkForAyah(phonePassageFirstIndex + position - 1);
    }

    private GradientDrawable cardBackground(int state) {
        if (cardBackgrounds[state] == null) {
            int fill = state == 0 ? Ui.BG : Ui.ACCENT_SOFT;
            cardBackgrounds[state] = Ui.shape(this, fill, 0, 0, 0);
        }
        return cardBackgrounds[state];
    }

    private void bindAyah(AyahHolder holder, int index) {
        QuranData.Ayah ayah = data.ayahs.get(index);
        // Mushaf-style number at the end of the Arabic text; the header badge stays.
        holder.arabic.setText(ayah.arabic + " " + Reciters.ayahNumberMark(ayah.number));
        holder.latin.setText(ayah.transliteration);
        holder.translation.setText(ayah.translation);
        int translationVisibility = translationVisible ? View.VISIBLE : View.GONE;
        holder.translationLabel.setVisibility(translationVisibility);
        holder.translation.setVisibility(translationVisibility);
        bindAyahState(holder, index);
    }

    /** Highlight/labels only; safe as a RecyclerView payload bind during scroll. */
    private void bindAyahState(AyahHolder holder, int index) {
        QuranData.Ayah ayah = data.ayahs.get(index);
        QuranData.Surah surah = data.surah(ayah.surahNumber);
        // While the Bismillah clip plays, the Basmala line is the active one, not ayat 1.
        boolean active = index == currentIndex && !playingBismillah;
        boolean selected = index == selectedAyahIndex;
        boolean bookmarked = preferences.hasBookmark(ayah.surahNumber, ayah.number);
        int state = selected ? 2 : active ? 1 : 0;

        holder.card.setBackground(cardBackground(state));
        View sideBar = holder.card.findViewWithTag("sideBar");
        if (sideBar != null) {
            sideBar.setBackgroundColor(active || selected ? Ui.ACCENT : Ui.BG);
        }
        holder.badge.setText(String.valueOf(ayah.number));
        holder.badge.setTextColor(active || selected ? Ui.ACCENT : Ui.MUTED);
        holder.marker.setText(selected
                ? "Dipilih untuk penanda · " + surah.latinName + " · " + ayah.number
                : active ? "Ayat aktif · " + surah.latinName + " · " + ayah.number
                : surah.latinName + " · Ayat " + ayah.number);
        holder.marker.setTextColor(active || selected ? Ui.ACCENT : Ui.MUTED);
        holder.bookmarkMark.setVisibility(bookmarked ? View.VISIBLE : View.GONE);

        List<String> states = new ArrayList<>();
        if (active) states.add("Ayat aktif");
        if (selected) states.add("Dipilih untuk Penanda");
        if (bookmarked) states.add("Tersimpan sebagai penanda");
        ViewCompat.setStateDescription(holder.card, states.isEmpty() ? null : TextUtils.join(", ", states));
    }

    private void notifyAyahChanged(int index) {
        if (passageAdapter == null || index < phonePassageFirstIndex
                || index >= phonePassageFirstIndex + phonePassageCount) return;
        passageAdapter.notifyItemChanged(index - phonePassageFirstIndex + 1, PAYLOAD_STATE);
    }

    /** The ayat closest to the top of the list is the active one; the very end of the list is the last. */
    private void updateActiveAyahFromScroll() {
        if (readingPassage == null || passageLayout == null || phonePassageCount == 0) return;
        int first = passageLayout.findFirstVisibleItemPosition();
        if (first == RecyclerView.NO_POSITION) return;
        int target = first;
        View firstView = passageLayout.findViewByPosition(first);
        View secondView = passageLayout.findViewByPosition(first + 1);
        if (firstView != null && secondView != null) {
            int top = readingPassage.getPaddingTop();
            if (Math.abs(secondView.getTop() - top) < Math.abs(firstView.getTop() - top)) target = first + 1;
        }
        target = Math.max(1, target);   // position 0 is the Surah header card
        if (!readingPassage.canScrollVertically(1)) target = phonePassageCount;

        final int nextIndex = phonePassageFirstIndex + target - 1;
        if (nextIndex < 0 || nextIndex >= data.ayahs.size() || nextIndex == currentIndex) return;
        final int previousIndex = currentIndex;
        if (mediaPlayer != null) {
            stopAudio(false);
            audioMessage = "Audio dihentikan saat ayat aktif berubah.";
        }
        currentIndex = nextIndex;
        // Adapter updates are not allowed while RecyclerView is dispatching a scroll.
        final AyahAdapter adapter = passageAdapter;
        readingPassage.post(() -> {
            if (screen != Screen.READING || adapter != passageAdapter) return;
            notifyAyahChanged(previousIndex);
            notifyAyahChanged(nextIndex);
            syncReadingHeader();
        });
        scheduleScrollSync();
    }

    /** Disk save, controls and the TV page wait until scrolling settles. */
    private void scheduleScrollSync() {
        if (pendingScrollSync != null) mainHandler.removeCallbacks(pendingScrollSync);
        pendingScrollSync = this::flushScrollSync;
        mainHandler.postDelayed(pendingScrollSync, 250);
    }

    private void flushScrollSync() {
        if (pendingScrollSync != null) mainHandler.removeCallbacks(pendingScrollSync);
        pendingScrollSync = null;
        if (screen != Screen.READING || data == null) return;
        preferences.saveLastIndex(currentIndex);
        syncReadingHeader();
        syncReadingControls();
        syncReadingDownloadButton();
        if (externalDisplay != null) externalDisplay.refreshReadingContent();
    }

    private LinearLayout.LayoutParams toolParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(48), 1f);
        params.setMargins(dp(3), 0, dp(3), 0);
        return params;
    }

    private void applyKeepScreenOn() {
        if (screen == Screen.READING && preferences != null && preferences.keepScreenOn()) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    private void showJumpToAyahDialog() {
        QuranData.Surah surah = data.surah(currentAyah().surahNumber);
        String[] numbers = new String[surah.verseCount];
        for (int i = 0; i < numbers.length; i++) numbers[i] = String.valueOf(i + 1);
        GridView grid = new GridView(this);
        grid.setNumColumns(5);
        grid.setPadding(dp(12), dp(8), dp(12), dp(8));
        grid.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, numbers));
        grid.setContentDescription("Pilih nomor ayat Surah " + surah.latinName);
        androidx.appcompat.app.AlertDialog dialog = dialog()
                .setTitle("Lompat ke ayat · " + surah.latinName)
                .setView(grid)
                .setNegativeButton("Batal", null)
                .create();
        grid.setOnItemClickListener((parent, view, position, id) -> {
            dialog.dismiss();
            moveToIndex(data.indexOf(surah.number, position + 1));
        });
        dialog.show();
    }

    // ---------------------------------------------------------------------------------------------
    // Auto-scroll reading (hands-free, no drag)
    // ---------------------------------------------------------------------------------------------

    private void toggleAutoScroll() {
        if (autoScrolling) {
            stopAutoScroll();
        } else {
            autoScrolling = true;
            autoScrollLastFrame = 0;
            syncAutoScrollButton();
            Choreographer.getInstance().postFrameCallback(this::autoScrollFrame);
        }
    }

    private void autoScrollFrame(long frameTimeNanos) {
        if (!autoScrolling || readingPassage == null || screen != Screen.READING) {
            autoScrolling = false;
            syncAutoScrollButton();
            return;
        }
        if (autoScrollLastFrame != 0) {
            float seconds = (frameTimeNanos - autoScrollLastFrame) / 1_000_000_000f;
            int[] speeds = {30, 60, 110};
            int dy = Math.max(1, Math.round(dp(speeds[preferences.autoScrollSpeed()]) * seconds));
            readingPassage.scrollBy(0, dy);
            if (!readingPassage.canScrollVertically(1)) {
                stopAutoScroll();
                return;
            }
        }
        autoScrollLastFrame = frameTimeNanos;
        Choreographer.getInstance().postFrameCallback(this::autoScrollFrame);
    }

    private void stopAutoScroll() {
        autoScrolling = false;
        syncAutoScrollButton();
    }

    private void syncAutoScrollButton() {
        if (autoScrollButton == null) return;
        autoScrollButton.setText(autoScrolling ? "Berhenti gulir" : "Gulir otomatis");
        autoScrollButton.setContentDescription(autoScrolling
                ? "Berhenti gulir otomatis bacaan"
                : "Mulai gulir otomatis bacaan");
    }

    private void syncReadingHeader() {
        if (readingTitle == null || readingLocation == null) return;
        QuranData.Ayah current = currentAyah();
        QuranData.Surah surah = data.surah(current.surahNumber);
        readingTitle.setText(surah.latinName);
        readingTitle.setContentDescription("Surah " + surah.latinName);
        readingLocation.setText(getString(R.string.reading_location, current.surahNumber,
                current.juzNumber, current.number));
        if (readingProgress != null) {
            readingProgress.setMax(Math.max(1, surah.verseCount));
            readingProgress.setProgressCompat(current.number, false);
        }
        syncNavRow(current);
    }

    // ---------------------------------------------------------------------------------------------
    // Salah: prayer schedule, qibla, adhan reminders, qadha
    // ---------------------------------------------------------------------------------------------

    private static final String[][] CITIES = {
            {"Jakarta", "-6.2088", "106.8456"}, {"Surabaya", "-7.2575", "112.7521"},
            {"Bandung", "-6.9175", "107.6191"}, {"Medan", "3.5952", "98.6722"},
            {"Semarang", "-6.9667", "110.4167"}, {"Makassar", "-5.1477", "119.4327"},
            {"Palembang", "-2.9761", "104.7754"}, {"Yogyakarta", "-7.7956", "110.3695"},
            {"Denpasar", "-8.6500", "115.2167"}, {"Balikpapan", "-1.2379", "116.8529"},
            {"Pontianak", "-0.0263", "109.3425"}, {"Banjarmasin", "-3.3194", "114.5908"},
            {"Manado", "1.4748", "124.8421"}, {"Jayapura", "-2.5916", "140.6690"},
            {"Padang", "-0.9471", "100.4172"}, {"Pekanbaru", "0.5071", "101.4478"},
            {"Banda Aceh", "5.5483", "95.3238"}, {"Mataram", "-8.5833", "116.1167"},
            {"Kupang", "-10.1772", "123.6070"}, {"Ambon", "-3.6954", "128.1814"},
    };

    private void renderSalah() {
        screen = Screen.SALAH;
        applyKeepScreenOn();
        stopSalahTicker();
        root = newPage();

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(iconButton(R.drawable.ic_arrow_back, "Kembali ke beranda",
                () -> { stopSalahTicker(); renderSelector(); }),
                new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView heading = Ui.text(this, "Salah", 22, Ui.TEXT, true);
        heading.setGravity(Gravity.CENTER);
        ViewCompat.setAccessibilityHeading(heading, true);
        header.addView(heading, new LinearLayout.LayoutParams(0, dp(52), 1f));
        View spacer = new View(this);
        header.addView(spacer, new LinearLayout.LayoutParams(dp(48), dp(48)));
        root.addView(header, Ui.matchWrap());

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, dp(2), 0, dp(20));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        if (!preferences.hasPrayerLocation()) {
            buildSalahNoLocation(content);
            requestPrayerLocation(content);
        } else {
            buildSalahContent(content);
        }
        if (externalDisplay != null) externalDisplay.refreshReadingContent();
    }

    private void buildSalahNoLocation(LinearLayout content) {
        content.removeAllViews();
        TextView title = Ui.text(this, "Lokasi belum diketahui", 17, Ui.TEXT, true);
        content.addView(title, matchWrapWithTop(16));
        TextView detail = Ui.text(this,
                "Jadwal sholat dihitung offline dari lokasimu. Izinkan lokasi agar otomatis, "
                        + "atau pilih kota secara manual.",
                14, Ui.MUTED, false);
        detail.setPadding(0, dp(6), 0, 0);
        content.addView(detail, Ui.matchWrap());
        MaterialButton retry = button("Gunakan lokasi HP", () -> requestPrayerLocation(content));
        content.addView(retry, matchWrapWithTop(14));
        MaterialButton manual = button("Pilih kota manual", () -> showCityPicker(content));
        content.addView(manual, matchWrapWithTop(8));
        addQadhaSections(content);
    }

    private void showCityPicker(LinearLayout content) {
        String[] names = new String[CITIES.length];
        for (int i = 0; i < CITIES.length; i++) names[i] = CITIES[i][0];
        dialog().setTitle("Pilih kota")
                .setItems(names, (d, which) -> {
                    preferences.setPrayerLocation(Double.parseDouble(CITIES[which][1]),
                            Double.parseDouble(CITIES[which][2]), CITIES[which][0], true);
                    Adhan.scheduleAll(this);
                    if (screen == Screen.SALAH) renderSalah();
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void requestPrayerLocation(LinearLayout content) {
        boolean coarse = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        boolean fine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        if (!coarse && !fine) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION}, 41);
            return;
        }
        fetchLocation(content);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == 41 && screen == Screen.SALAH) {
            boolean granted = false;
            for (int result : results) {
                if (result == PackageManager.PERMISSION_GRANTED) granted = true;
            }
            if (granted) {
                renderSalah();
                // renderSalah sees no saved location yet and fetches again via its own path;
                // fetch directly to be sure a fix is requested.
                fetchLocation(null);
            }
        }
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 42);
        }
    }

    @SuppressLint("MissingPermission")
    private void fetchLocation(LinearLayout content) {
        LocationManager manager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        if (manager == null) return;
        Location best = null;
        for (String provider : new String[]{LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER}) {
            try {
                Location last = manager.getLastKnownLocation(provider);
                if (last != null && (best == null || last.getTime() > best.getTime())) best = last;
            } catch (IllegalArgumentException | SecurityException ignored) { }
        }
        if (best != null) {
            savePrayerLocation(best);
            return;
        }
        if (locationListener != null) return;
        locationListener = new LocationListener() {
            @Override public void onLocationChanged(Location location) {
                stopLocationUpdates();
                savePrayerLocation(location);
            }
            @Override public void onProviderDisabled(String provider) { }
            @Override public void onProviderEnabled(String provider) { }
            @Override public void onStatusChanged(String provider, int status, Bundle extras) { }
        };
        boolean requested = false;
        for (String provider : new String[]{LocationManager.NETWORK_PROVIDER,
                LocationManager.GPS_PROVIDER}) {
            try {
                if (manager.isProviderEnabled(provider)) {
                    manager.requestLocationUpdates(provider, 0, 0, locationListener,
                            Looper.getMainLooper());
                    requested = true;
                }
            } catch (IllegalArgumentException | SecurityException ignored) { }
        }
        if (!requested) locationListener = null;
    }

    private void stopLocationUpdates() {
        if (locationListener == null) return;
        LocationManager manager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        if (manager != null) manager.removeUpdates(locationListener);
        locationListener = null;
    }

    private void savePrayerLocation(Location location) {
        final double lat = location.getLatitude();
        final double lon = location.getLongitude();
        preferences.setPrayerLocation(lat, lon, "", false);
        Adhan.scheduleAll(this);
        if (screen == Screen.SALAH) renderSalah();
        Thread geocoder = new Thread(() -> {
            String place = "";
            try {
                if (Geocoder.isPresent()) {
                    List<Address> addresses = new Geocoder(this, new Locale("id", "ID"))
                            .getFromLocation(lat, lon, 1);
                    if (addresses != null && !addresses.isEmpty()) {
                        Address address = addresses.get(0);
                        place = address.getLocality() != null ? address.getLocality()
                                : address.getSubAdminArea() != null ? address.getSubAdminArea() : "";
                    }
                }
            } catch (Exception ignored) { }
            if (!place.isEmpty() && !preferences.prayerManual()) {
                preferences.setPrayerLocation(lat, lon, place, false);
                runOnUiThread(() -> {
                    if (screen == Screen.SALAH) renderSalah();
                });
            }
        }, "prayer-geocoder");
        geocoder.start();
    }

    private void buildSalahContent(LinearLayout content) {
        double lat = preferences.prayerLat();
        double lon = preferences.prayerLon();
        String place = preferences.prayerPlace();
        java.util.Calendar today = java.util.Calendar.getInstance();
        ensureSalahCache(today, lat, lon);
        int[] times = salahTimesCache;

        String placeText = place.isEmpty()
                ? String.format(Locale.ROOT, "%.4f, %.4f", lat, lon) : place;
        TextView locationLabel = Ui.text(this,
                placeText + (preferences.prayerManual() ? " · kota manual" : " · lokasi HP"),
                15, Ui.TEXT, true);
        content.addView(locationLabel, matchWrapWithTop(12));

        String[] dayNames = {"Minggu", "Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu"};
        String[] monthNames = {"Januari", "Februari", "Maret", "April", "Mei", "Juni", "Juli",
                "Agustus", "September", "Oktober", "November", "Desember"};
        String gregorian = dayNames[today.get(java.util.Calendar.DAY_OF_WEEK) - 1] + ", "
                + today.get(java.util.Calendar.DAY_OF_MONTH) + " "
                + monthNames[today.get(java.util.Calendar.MONTH)] + " "
                + today.get(java.util.Calendar.YEAR);
        TextView dateLabel = Ui.text(this, gregorian + " · " + hijriDate(today), 13, Ui.MUTED, false);
        dateLabel.setPadding(0, dp(2), 0, 0);
        content.addView(dateLabel, Ui.matchWrap());

        LinearLayout locationButtons = new LinearLayout(this);
        locationButtons.setOrientation(LinearLayout.HORIZONTAL);
        MaterialButton refreshLocation = button("Perbarui lokasi", () -> {
            preferences.setPrayerLocation(lat, lon, place, false);
            requestPrayerLocation(content);
            fetchLocation(content);
        });
        locationButtons.addView(refreshLocation, toolParams());
        MaterialButton manual = button("Pilih kota", () -> showCityPicker(content));
        locationButtons.addView(manual, toolParams());
        content.addView(locationButtons, matchWrapWithTop(10));

        // Next prayer + countdown
        LinearLayout nextBox = new LinearLayout(this);
        nextBox.setOrientation(LinearLayout.VERTICAL);
        nextBox.setPadding(dp(16), dp(14), dp(16), dp(14));
        nextBox.setBackground(Ui.shape(this, Ui.ACCENT_SOFT, 8, 1, Ui.OUTLINE));
        salahNextName = Ui.text(this, "", 16, Ui.ACCENT, true);
        salahNextName.setGravity(Gravity.CENTER);
        nextBox.addView(salahNextName, Ui.matchWrap());
        salahCountdown = Ui.text(this, "", 34, Ui.TEXT, true);
        salahCountdown.setGravity(Gravity.CENTER);
        salahCountdown.setFontFeatureSettings("tnum");
        nextBox.addView(salahCountdown, Ui.matchWrap());
        content.addView(nextBox, matchWrapWithTop(14));
        startSalahTicker(lat, lon);

        // Today's times
        TextView todayHeading = Ui.text(this, "Jadwal hari ini", 16, Ui.ACCENT, true);
        content.addView(todayHeading, matchWrapWithTop(18));
        int nextIndex = nextPrayerIndex(times, today);
        for (int i = 0; i < PrayerTimes.NAMES.length; i++) {
            content.addView(prayerRow(PrayerTimes.NAMES[i], PrayerTimes.format(times[i]),
                    i == nextIndex), Ui.matchWrap());
        }
        TextView methodNote = Ui.text(this,
                "Metode Kemenag RI, dihitung offline. Koreksi menit dapat diatur di Pengaturan.",
                12, Ui.MUTED, false);
        methodNote.setPadding(0, dp(8), 0, 0);
        content.addView(methodNote, Ui.matchWrap());

        // Qibla
        double qibla = PrayerTimes.qiblaDegrees(lat, lon);
        TextView qiblaLabel = Ui.text(this, "Arah kiblat: "
                + String.format(Locale.ROOT, "%.0f°", qibla) + " dari utara", 15, Ui.TEXT, true);
        content.addView(qiblaLabel, matchWrapWithTop(18));
        content.addView(Ui.hairline(this), Ui.hairlineParams(this, 10));

        // Adhan reminders
        LinearLayout adhanSection = new LinearLayout(this);
        adhanSection.setOrientation(LinearLayout.VERTICAL);
        addAdhanSwitches(adhanSection);
        content.addView(adhanSection, Ui.matchWrap());
        content.addView(Ui.hairline(this), Ui.hairlineParams(this, 10));

        // Next 7 days
        TextView weekHeading = Ui.text(this, "7 hari ke depan", 16, Ui.ACCENT, true);
        content.addView(weekHeading, matchWrapWithTop(16));
        for (int add = 1; add <= 7; add++) {
            java.util.Calendar day = (java.util.Calendar) today.clone();
            day.add(java.util.Calendar.DAY_OF_MONTH, add);
            int[] dayTimes = salahWeekCache[add - 1];
            String label = dayNames[day.get(java.util.Calendar.DAY_OF_WEEK) - 1] + " "
                    + day.get(java.util.Calendar.DAY_OF_MONTH) + " "
                    + monthNames[day.get(java.util.Calendar.MONTH)];
            TextView dayLabel = Ui.text(this, label, 14, Ui.TEXT, true);
            content.addView(dayLabel, matchWrapWithTop(12));
            StringBuilder line = new StringBuilder();
            for (int i = PrayerTimes.SUBUH; i <= PrayerTimes.ISYA; i++) {
                if (i == PrayerTimes.TERBIT) continue;
                if (line.length() > 0) line.append("  ·  ");
                line.append(PrayerTimes.NAMES[i]).append(' ').append(PrayerTimes.format(dayTimes[i]));
            }
            TextView dayLine = Ui.text(this, line.toString(), 13, Ui.MUTED, false);
            dayLine.setFontFeatureSettings("tnum");
            dayLine.setPadding(0, dp(2), 0, 0);
            content.addView(dayLine, Ui.matchWrap());
        }
        content.addView(Ui.hairline(this), Ui.hairlineParams(this, 16));

        addQadhaSections(content);
    }

    /** Today + the next 7 days are computed once per (date, location, correction) and reused. */
    private void ensureSalahCache(java.util.Calendar today, double lat, double lon) {
        String key = today.get(java.util.Calendar.YEAR) + "-" + today.get(java.util.Calendar.DAY_OF_YEAR)
                + "|" + lat + "|" + lon + "|" + preferences.prayerCorrection();
        if (key.equals(salahKey) && salahTimesCache != null && salahWeekCache != null) return;
        salahTimesCache = PrayerTimes.compute(today, lat, lon, preferences.prayerCorrection());
        salahWeekCache = new int[7][];
        for (int add = 1; add <= 7; add++) {
            java.util.Calendar day = (java.util.Calendar) today.clone();
            day.add(java.util.Calendar.DAY_OF_MONTH, add);
            salahWeekCache[add - 1] = PrayerTimes.compute(day, lat, lon, preferences.prayerCorrection());
        }
        salahKey = key;
    }

    private View prayerRow(String name, String time, boolean next) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(8), dp(6), dp(8), dp(6));
        if (next) row.setBackground(Ui.shape(this, Ui.ACCENT_SOFT, 8, 0, 0));
        View marker = new View(this);
        marker.setBackgroundColor(next ? Ui.ACCENT : Color.TRANSPARENT);
        row.addView(marker, new LinearLayout.LayoutParams(dp(3), dp(28)));
        TextView nameView = Ui.text(this, name + (next ? " · berikutnya" : ""), 15,
                next ? Ui.ACCENT : Ui.TEXT, next);
        nameView.setPadding(dp(12), 0, 0, 0);
        row.addView(nameView, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView timeView = Ui.text(this, time, 16, Ui.TEXT, next);
        timeView.setFontFeatureSettings("tnum");
        row.addView(timeView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.setContentDescription(name + " pukul " + time + (next ? ", sholat berikutnya" : ""));
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.addView(row, Ui.matchWrap());
        wrapper.addView(Ui.hairline(this), Ui.hairlineParams(this, 0));
        return wrapper;
    }

    private int nextPrayerIndex(int[] times, java.util.Calendar now) {
        int nowMinutes = now.get(java.util.Calendar.HOUR_OF_DAY) * 60
                + now.get(java.util.Calendar.MINUTE);
        for (int i = PrayerTimes.SUBUH; i <= PrayerTimes.ISYA; i++) {
            if (i == PrayerTimes.TERBIT) continue;
            if (times[i] > nowMinutes) return i;
        }
        return PrayerTimes.SUBUH;
    }

    private String hijriDate(java.util.Calendar date) {
        if (Build.VERSION.SDK_INT < 24) return "";
        try {
            IslamicCalendar hijri = new IslamicCalendar();
            hijri.setTimeInMillis(date.getTimeInMillis());
            String[] months = {"Muharram", "Safar", "Rabiulawal", "Rabiulakhir", "Jumadilawal",
                    "Jumadilakhir", "Rajab", "Syaban", "Ramadan", "Syawal", "Zulkaidah", "Zulhijah"};
            return hijri.get(IslamicCalendar.DAY_OF_MONTH) + " "
                    + months[hijri.get(IslamicCalendar.MONTH)] + " "
                    + hijri.get(IslamicCalendar.YEAR) + " H";
        } catch (RuntimeException error) {
            return "";
        }
    }

    private void startSalahTicker(double lat, double lon) {
        stopSalahTicker();
        salahTicker = new Runnable() {
            @Override public void run() {
                if (screen != Screen.SALAH || salahCountdown == null) return;
                java.util.Calendar now = java.util.Calendar.getInstance();
                int[] times = PrayerTimes.compute(now, lat, lon, preferences.prayerCorrection());
                int next = nextPrayerIndex(times, now);
                java.util.Calendar target = (java.util.Calendar) now.clone();
                target.set(java.util.Calendar.HOUR_OF_DAY, 0);
                target.set(java.util.Calendar.MINUTE, 0);
                target.set(java.util.Calendar.SECOND, 0);
                target.set(java.util.Calendar.MILLISECOND, 0);
                target.add(java.util.Calendar.MINUTE, times[next]);
                if (target.getTimeInMillis() <= now.getTimeInMillis()) {
                    target.add(java.util.Calendar.DAY_OF_MONTH, 1);
                    int[] tomorrow = PrayerTimes.compute(target, lat, lon,
                            preferences.prayerCorrection());
                    target.set(java.util.Calendar.HOUR_OF_DAY, 0);
                    target.set(java.util.Calendar.MINUTE, 0);
                    target.add(java.util.Calendar.MINUTE, tomorrow[next]);
                }
                long diffSeconds = Math.max(0,
                        (target.getTimeInMillis() - now.getTimeInMillis()) / 1000);
                salahNextName.setText(PrayerTimes.NAMES[next] + " pukul "
                        + PrayerTimes.format(times[next]) + " · dalam");
                salahCountdown.setText(String.format(Locale.ROOT, "%02d:%02d:%02d",
                        diffSeconds / 3600, (diffSeconds % 3600) / 60, diffSeconds % 60));
                salahCountdown.setContentDescription("Sholat berikutnya " + PrayerTimes.NAMES[next]
                        + " dalam " + (diffSeconds / 3600) + " jam "
                        + ((diffSeconds % 3600) / 60) + " menit");
                mainHandler.postDelayed(this, 1000);
            }
        };
        mainHandler.post(salahTicker);
    }

    private void stopSalahTicker() {
        if (salahTicker != null) mainHandler.removeCallbacks(salahTicker);
        salahTicker = null;
        stopLocationUpdates();
    }

    // --- Qadha -------------------------------------------------------------------------------

    private void addQadhaSections(LinearLayout content) {
        addQadhaBlock(content, "Qadha salat",
                "Salat fardu yang terlewat tetap menjadi tanggungan dan wajib diqadha, "
                        + "termasuk yang ditinggalkan sengaja menurut jumhur ulama, disertai taubat. "
                        + "Yang tertidur atau lupa tidak berdosa, tetapi tetap mengqadha saat bangun "
                        + "atau ingat. Salat saat haid/nifas tidak diqadha.\n\n"
                        + "Niat di hati bersamaan takbiratul ihram, cukup menentukan salat fardu yang "
                        + "diganti; jumlah rakaat sama seperti salat asal. Bila terlewat tanpa uzur, "
                        + "qadha disegerakan dan didahulukan atas salat sunnah, selama waktu salat "
                        + "berjalan masih lapang. Mengqadha berurutan sesuai urutan asalnya sunnah, "
                        + "bukan syarat sah. Qadha fardu boleh dikerjakan kapan saja, termasuk setelah "
                        + "Subuh dan setelah Asar.\n\n"
                        + "Ringkasan mengikuti mazhab Syafi'i. Sumber: Rumaysho, Bincang Muslimah, "
                        + "Konsultasi Syariah (tautan di README).",
                preferences.qadhaSalatExpanded(),
                expanded -> preferences.setQadhaSalatExpanded(expanded));

        TextView[] totalLabel = new TextView[1];
        for (int i = 0; i < QadhaStore.PRAYERS.length; i++) {
            final int prayerIndex = i;
            content.addView(qadhaRow(QadhaStore.PRAYERS[i], qadha.prayerDebt(i), value -> {
                qadha.setPrayerDebt(prayerIndex, value);
                if (totalLabel[0] != null) {
                    totalLabel[0].setText("Total hutang salat: " + qadha.totalPrayerDebt());
                }
            }), Ui.matchWrap());
        }
        totalLabel[0] = Ui.text(this, "Total hutang salat: " + qadha.totalPrayerDebt(),
                15, Ui.TEXT, true);
        totalLabel[0].setFontFeatureSettings("tnum");
        content.addView(totalLabel[0], matchWrapWithTop(10));
        content.addView(Ui.hairline(this), Ui.hairlineParams(this, 16));

        addQadhaBlock(content, "Qadha puasa",
                "Niat qadha puasa ditetapkan pada malam hari, sejak Magrib hingga sebelum fajar, "
                        + "dan diperbarui setiap hari. Qadha dikerjakan di luar Ramadan, selesai "
                        + "sebelum Ramadan berikutnya, tidak wajib berturut-turut.\n\n"
                        + "Yang tidak mampu permanen (tua renta atau sakit tanpa harapan sembuh) "
                        + "mengganti dengan fidyah 1 mud makanan pokok per hari kepada fakir/miskin. "
                        + "Menunda qadha tanpa uzur hingga melewati Ramadan berikutnya: tetap wajib "
                        + "qadha ditambah fidyah per hari hutang.\n\n"
                        + "Ringkasan mengikuti mazhab Syafi'i. Sumber: NU Online (tautan di README).",
                preferences.qadhaPuasaExpanded(),
                expanded -> preferences.setQadhaPuasaExpanded(expanded));
        content.addView(qadhaRow("Hutang puasa (hari)", qadha.fastingDebt(),
                value -> qadha.setFastingDebt(value)), Ui.matchWrap());
    }

    /** Qadha heading + explanation that folds away; counts always stay visible. */
    private interface BoolSaver { void save(boolean value); }

    private void addQadhaBlock(LinearLayout content, String headingText, String bodyText,
                               boolean expanded, BoolSaver saver) {
        TextView heading = Ui.text(this, headingText, 17, Ui.ACCENT, true);
        ViewCompat.setAccessibilityHeading(heading, true);
        TextView body = Ui.text(this, bodyText, 14, Ui.TEXT, false);
        body.setLineSpacing(dp(3), 1.0f);
        body.setPadding(0, dp(8), 0, 0);
        body.setVisibility(expanded ? View.VISIBLE : View.GONE);
        MaterialButton toggle = button(expanded ? "▾ Sembunyikan penjelasan" : "▸ Tampilkan penjelasan",
                null);
        toggle.setOnClickListener(v -> {
            boolean next = body.getVisibility() != View.VISIBLE;
            body.setVisibility(next ? View.VISIBLE : View.GONE);
            toggle.setText(next ? "▾ Sembunyikan penjelasan" : "▸ Tampilkan penjelasan");
            toggle.setContentDescription((next ? "Sembunyikan penjelasan " : "Tampilkan penjelasan ")
                    + headingText);
            saver.save(next);
        });
        toggle.setContentDescription((expanded ? "Sembunyikan penjelasan " : "Tampilkan penjelasan ")
                + headingText);
        LinearLayout headRow = new LinearLayout(this);
        headRow.setOrientation(LinearLayout.HORIZONTAL);
        headRow.setGravity(Gravity.CENTER_VERTICAL);
        headRow.addView(heading, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        headRow.addView(toggle, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(48)));
        content.addView(headRow, matchWrapWithTop(20));
        content.addView(body, Ui.matchWrap());
    }

    private interface QadhaSaver { void save(int value); }

    private View qadhaRow(String label, int initial, QadhaSaver saver) {
        int[] value = {QadhaStore.clamp(initial)};
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(4), 0, dp(4));
        TextView name = Ui.text(this, label, 15, Ui.TEXT, false);
        row.addView(name, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setTextSize(15);
        input.setTextColor(Ui.TEXT);
        input.setGravity(Gravity.CENTER);
        input.setFontFeatureSettings("tnum");
        input.setText(String.valueOf(value[0]));
        input.setHint("0");
        input.setContentDescription("Jumlah hutang " + label + ", bisa diatur sendiri");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        }
        input.setBackground(Ui.shape(this, Ui.SURFACE, 8, 1, Ui.OUTLINE));
        input.setPadding(dp(6), dp(4), dp(6), dp(4));
        input.setSelectAllOnFocus(true);

        Runnable commit = () -> {
            try {
                value[0] = QadhaStore.clamp(Integer.parseInt(input.getText().toString().trim()));
            } catch (NumberFormatException ignored) {
                // Keep the previous value; the field is reset below.
            }
            input.setText(String.valueOf(value[0]));
            saver.save(value[0]);
        };
        input.setOnEditorActionListener((v, actionId, event) -> {
            commit.run();
            return false;
        });
        input.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) commit.run();
        });

        MaterialButton minus = iconButton(R.drawable.ic_remove, "Kurangi hutang " + label, () -> {
            value[0] = QadhaStore.decrement(value[0]);
            input.setText(String.valueOf(value[0]));
            saver.save(value[0]);
        });
        row.addView(minus, new LinearLayout.LayoutParams(dp(48), dp(48)));
        row.addView(input, new LinearLayout.LayoutParams(dp(72), dp(48)));
        MaterialButton plus = iconButton(R.drawable.ic_add, "Tambah hutang " + label, () -> {
            value[0] = QadhaStore.clamp(value[0] + 1);
            input.setText(String.valueOf(value[0]));
            saver.save(value[0]);
        });
        row.addView(plus, new LinearLayout.LayoutParams(dp(48), dp(48)));
        MaterialButton done = button("Sudah qadha", () -> {
            value[0] = QadhaStore.decrement(value[0]);
            input.setText(String.valueOf(value[0]));
            saver.save(value[0]);
            Toast.makeText(this, label + ": tersisa " + value[0] + ".",
                    Toast.LENGTH_SHORT).show();
        });
        done.setContentDescription("Tandai satu qadha " + label + " selesai");
        row.addView(done, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(48)));
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.addView(row, Ui.matchWrap());
        wrapper.addView(Ui.hairline(this), Ui.hairlineParams(this, 0));
        return wrapper;
    }

    // ---------------------------------------------------------------------------------------------
    // Settings
    // ---------------------------------------------------------------------------------------------

    // ---------------------------------------------------------------------------------------------
    // Kelola Audio: per reciter + per Surah, one download at a time
    // ---------------------------------------------------------------------------------------------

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

    // ---------------------------------------------------------------------------------------------
    // Navigation and state
    // ---------------------------------------------------------------------------------------------

    /** Resume card: keeps the navigation mode of the last reading session. */
    private void openAt(int index) {
        openAt(index, readingNavMode);
    }

    private void openAt(int index, int mode) {
        if (index < 0 || index >= data.ayahs.size()) return;
        setReadingNavMode(mode);
        stopAudio(false);
        selectedAyahIndex = -1;
        currentIndex = index;
        preferences.saveLastIndex(index);
        audioMessage = audioIdleMessage();
        renderReading();
    }

    private void moveBy(int offset) {
        int target = currentIndex + offset;
        if (target < 0 || target >= data.ayahs.size()) return;
        moveToIndex(target);
    }

    private void setReadingNavMode(int mode) {
        readingNavMode = ReadingNav.sanitizeMode(mode);
        preferences.setReadingNavMode(readingNavMode);
    }

    private void openSurah(int surahNumber) {
        if (surahNumber < 1 || surahNumber > data.surahs.size()) return;
        setReadingNavMode(ReadingNav.MODE_SURAH);
        moveToIndex(data.indexOf(surahNumber, 1));
    }

    private void openJuz(int juzNumber) {
        if (juzNumber < 1 || juzNumber > data.juz.size()) return;
        setReadingNavMode(ReadingNav.MODE_JUZ);
        QuranData.Juz juz = data.juz.get(juzNumber - 1);
        moveToIndex(data.indexOf(juz.startSurah, juz.startAyah));
    }

    private void moveToIndex(int target) {
        if (target < 0 || target >= data.ayahs.size()) return;
        boolean resumeAudio = mediaPlayer != null;
        stopAudio(false);
        selectedAyahIndex = -1;
        currentIndex = target;
        preferences.saveLastIndex(currentIndex);
        audioMessage = audioIdleMessage();
        if (screen == Screen.READING && readingPassage != null && passageAdapter != null) {
            refreshReadingForCurrentAyah();
        } else {
            renderReading();
        }
        if (resumeAudio) startAudio();
    }

    private void refreshReadingForCurrentAyah() {
        if (screen != Screen.READING || readingPassage == null || passageAdapter == null) {
            renderReading();
            return;
        }
        QuranData.Ayah current = currentAyah();
        QuranData.Surah surah = data.surah(current.surahNumber);
        phonePassageFirstIndex = currentIndex;
        phonePassageCount = data.indexOf(surah.number, surah.verseCount) - currentIndex + 1;
        syncReadingHeader();
        passageAdapter.notifyDataSetChanged();
        RecyclerView passage = readingPassage;
        passage.scrollToPosition(0);
        syncReadingControls();
        if (externalDisplay != null) externalDisplay.refreshReadingContent();
    }

    private QuranData.Ayah currentAyah() {
        return data.ayahs.get(Math.max(0, Math.min(currentIndex, data.ayahs.size() - 1)));
    }

    private void confirmBookmarkForAyah(int index) {
        if (index < 0 || index >= data.ayahs.size()) return;
        int previous = selectedAyahIndex;
        selectedAyahIndex = index;
        notifyAyahChanged(previous);
        notifyAyahChanged(index);

        QuranData.Ayah ayah = data.ayahs.get(index);
        QuranData.Surah surah = data.surah(ayah.surahNumber);
        boolean alreadyBookmarked = preferences.hasBookmark(ayah.surahNumber, ayah.number);
        String[] actions = {
                alreadyBookmarked ? "Hapus penanda" : "Simpan penanda",
                "Salin ayat",
                "Bagikan ayat"
        };
        dialog()
                .setTitle(surah.latinName + " · Ayat " + ayah.number)
                .setItems(actions, (dialog, which) -> {
                    if (which == 0) {
                        boolean saved = preferences.toggleBookmark(ayah.surahNumber, ayah.number);
                        Toast.makeText(this, (saved ? "Disimpan: " : "Dihapus: ")
                                        + surah.latinName + " ayat " + ayah.number + ".",
                                Toast.LENGTH_SHORT).show();
                    } else if (which == 1) {
                        copyAyah(ayah, surah);
                    } else {
                        shareAyah(ayah, surah);
                    }
                    clearAyahSelection(index);
                })
                .setNegativeButton("Batal", (dialog, which) -> clearAyahSelection(index))
                .setOnCancelListener(dialog -> clearAyahSelection(index))
                .show();
    }

    private static String ayahShareText(QuranData.Ayah ayah, QuranData.Surah surah) {
        return ayah.arabic + "\n\n" + ayah.transliteration + "\n\n" + ayah.translation
                + "\n\nQS " + surah.latinName + " (" + ayah.surahNumber + "):" + ayah.number;
    }

    private void copyAyah(QuranData.Ayah ayah, QuranData.Surah surah) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null) return;
        clipboard.setPrimaryClip(ClipData.newPlainText(
                "QS " + surah.latinName + ":" + ayah.number, ayahShareText(ayah, surah)));
        Toast.makeText(this, "Ayat disalin: " + surah.latinName + " ayat " + ayah.number + ".",
                Toast.LENGTH_SHORT).show();
    }

    private void shareAyah(QuranData.Ayah ayah, QuranData.Surah surah) {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_SUBJECT,
                "QS " + surah.latinName + " (" + ayah.surahNumber + "):" + ayah.number);
        intent.putExtra(Intent.EXTRA_TEXT, ayahShareText(ayah, surah));
        startActivity(Intent.createChooser(intent, "Bagikan ayat"));
    }

    private void clearAyahSelection(int index) {
        if (selectedAyahIndex != index) return;
        selectedAyahIndex = -1;
        notifyAyahChanged(index);
        syncReadingControls();
    }

    private void setTvTranslationVisible(boolean visible) {
        tvTranslationVisible = visible;
        preferences.setShowTvTranslation(visible);
        if (externalDisplay != null) externalDisplay.refreshReadingContent();
    }

    // ---------------------------------------------------------------------------------------------
    // Audio
    // ---------------------------------------------------------------------------------------------

    private void playFrom(int index, int mode) {
        if (index < 0 || index >= data.ayahs.size()) return;
        setReadingNavMode(mode);
        stopAudio(false);
        selectedAyahIndex = -1;
        currentIndex = index;
        preferences.saveLastIndex(index);
        renderReading();
        startAudio();
    }

    private void toggleAudio() {
        if (mediaPlayer != null) {
            stopAudio(true);
        } else {
            startAudio();
        }
    }

    private AudioAttributes audioAttributes() {
        return new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build();
    }

    @SuppressWarnings("deprecation")
    private boolean requestAudioFocus() {
        if (audioManager == null) return true;
        int result;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (audioFocusRequest == null) {
                audioFocusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                        .setAudioAttributes(audioAttributes())
                        .setOnAudioFocusChangeListener(focusListener)
                        .build();
            }
            result = audioManager.requestAudioFocus(audioFocusRequest);
        } else {
            result = audioManager.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN);
        }
        return result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    @SuppressWarnings("deprecation")
    private void abandonAudioFocus() {
        if (audioManager == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (audioFocusRequest != null) audioManager.abandonAudioFocusRequest(audioFocusRequest);
        } else {
            audioManager.abandonAudioFocus(focusListener);
        }
    }

    /** User-started playback (play, refresh, move while playing). */
    private void startAudio() {
        startAudio(false);
    }

    /**
     * @param autoContinued true when the player rolled on by itself from the previous ayat
     *                      (incl. from the previous Surah): then no Bismillah is added.
     */
    private void startAudio(boolean autoContinued) {
        if (data == null) return;
        stopAudio(false);
        if (!requestAudioFocus()) {
            audioMessage = "Audio tidak dapat diputar sekarang. Aplikasi lain sedang memakai suara.";
            syncReadingControls();
            return;
        }
        QuranData.Ayah ayah = currentAyah();
        final int generation = ++audioGeneration;
        // Per-ayah files do not contain the Bismillah, so it is a separate clip played first:
        // only when starting at ayat 1 of Surah 2-114 except 9 (Al-Fatihah has it as ayat 1).
        playClip(generation, ReadingNav.shouldPlayBismillah(ayah.surahNumber, ayah.number, autoContinued));
    }

    /** Plays the Bismillah clip (global ayah 1 of the active reciter) or the active ayat. */
    private void playClip(final int generation, final boolean bismillahClip) {
        final QuranData.Ayah ayah = currentAyah();
        // Al-Fatihah ayat 1 (global 1) IS the Bismillah: same file, same offline path.
        final QuranData.Ayah clip = bismillahClip ? data.ayahs.get(0) : ayah;
        final MediaPlayer player = new MediaPlayer();
        mediaPlayer = player;
        attachAudioBoost(player);
        if (playingBismillah != bismillahClip) {
            playingBismillah = bismillahClip;
            syncBismillahState();
        }
        audioMessage = (bismillahClip ? "Memuat Bismillah " : "Memuat audio ")
                + Reciters.displayName(preferences.reciter()) + "…";
        syncReadingControls();
        try {
            player.setAudioAttributes(audioAttributes());
            File localAudio = downloads.localFile(clip);
            final boolean offline = localAudio != null;
            if (offline) {
                player.setDataSource(localAudio.getAbsolutePath());
            } else if (bismillahClip) {
                player.setDataSource(Reciters.bismillahUrl(preferences.reciter()));
            } else {
                player.setDataSource(Reciters.audioUrl(preferences.reciter(), ayah.globalNumber));
            }
            player.setOnPreparedListener(mp -> {
                if (mediaPlayer != mp || generation != audioGeneration) {
                    mp.release();
                    return;
                }
                try {
                    mp.setPlaybackParams(mp.getPlaybackParams().setSpeed(preferences.audioSpeed()));
                    mp.start();
                    audioMessage = bismillahClip
                            ? "Memutar Bismillah · " + speedText(preferences.audioSpeed())
                                    + (offline ? " · offline" : " · streaming")
                            : "Memutar " + data.surah(ayah.surahNumber).latinName
                                    + " ayat " + ayah.number + " · " + speedText(preferences.audioSpeed())
                                    + (offline ? " · offline" : " · streaming");
                    syncReadingControls();
                    if (externalDisplay != null) externalDisplay.refreshReadingContent();
                } catch (IllegalStateException | IllegalArgumentException error) {
                    handleAudioFailure(mp);
                }
            });
            player.setOnCompletionListener(mp -> {
                if (mediaPlayer != mp || generation != audioGeneration) return;
                releasePlayer(mp);
                if (bismillahClip) {
                    // Bismillah done: carry on with ayat 1 on the same playback session.
                    playingBismillah = false;
                    syncBismillahState();
                    audioMessage = "Memuat audio ayat 1…";
                    syncReadingControls();
                    playClip(generation, false);
                    return;
                }
                if (currentIndex < data.ayahs.size() - 1) {
                    currentIndex++;
                    preferences.saveLastIndex(currentIndex);
                    audioMessage = "Memuat audio ayat berikutnya…";
                    if (screen == Screen.READING) refreshReadingForCurrentAyah();
                    else if (externalDisplay != null) externalDisplay.refreshReadingContent();
                    startAudio(true);
                } else {
                    abandonAudioFocus();
                    audioMessage = "Selesai pada ayat terakhir.";
                    syncReadingControls();
                }
            });
            player.setOnErrorListener((mp, what, extra) -> {
                if (mediaPlayer == mp) handleAudioFailure(mp);
                return true;
            });
            player.prepareAsync();
        } catch (IOException | IllegalArgumentException | IllegalStateException error) {
            handleAudioFailure(player);
        }
    }

    /** Basmala line turns accent while the Bismillah plays; ayat 1 is not marked active then. */
    private void syncBismillahState() {
        if (basmalaView != null) basmalaView.setTextColor(playingBismillah ? Ui.ACCENT : Ui.TEXT);
        notifyAyahChanged(currentIndex);
    }

    private void handleAudioFailure(MediaPlayer player) {
        if (mediaPlayer == player) releasePlayer(player);
        if (playingBismillah) {
            playingBismillah = false;
            syncBismillahState();
        }
        abandonAudioFocus();
        audioMessage = "Audio tidak dapat diputar. Periksa koneksi internet lalu coba lagi.";
        syncReadingControls();
        Toast.makeText(this, "Audio tidak dapat diputar. Periksa koneksi internet.", Toast.LENGTH_LONG).show();
    }

    private void releasePlayer(MediaPlayer player) {
        if (mediaPlayer == player) {
            mediaPlayer = null;
            releaseAudioEnhancer();
        }
        try { player.reset(); } catch (IllegalStateException ignored) { }
        try { player.release(); } catch (IllegalStateException ignored) { }
    }

    private void stopAudio(boolean showStatus) {
        audioGeneration++;
        final boolean wasBismillah = playingBismillah;
        playingBismillah = false;
        MediaPlayer old = mediaPlayer;
        mediaPlayer = null;
        releaseAudioEnhancer();
        if (old != null) {
            try { old.setOnPreparedListener(null); } catch (IllegalStateException ignored) { }
            try { old.setOnCompletionListener(null); } catch (IllegalStateException ignored) { }
            try { old.setOnErrorListener(null); } catch (IllegalStateException ignored) { }
            try { old.stop(); } catch (IllegalStateException ignored) { }
            try { old.release(); } catch (IllegalStateException ignored) { }
            abandonAudioFocus();
        }
        if (wasBismillah) syncBismillahState();
        if (showStatus) {
            audioMessage = "Audio dihentikan.";
            syncReadingControls();
        }
    }

    private void syncReadingControls() {
        if (previousButton != null) {
            previousButton.setEnabled(currentIndex > 0);
            previousButton.setContentDescription(currentIndex == 0
                    ? "Sebelumnya, awal Al-Qur'an" : "Ke ayat sebelumnya");
        }
        if (nextButton != null) {
            boolean hasNext = currentIndex < data.ayahs.size() - 1;
            nextButton.setEnabled(hasNext);
            nextButton.setContentDescription(hasNext ? "Ke ayat berikutnya" : "Berikutnya, akhir Al-Qur'an");
        }
        if (readingAudioButton != null) {
            boolean playing = mediaPlayer != null;
            readingAudioButton.setIcon(AppCompatResources.getDrawable(this,
                    playing ? R.drawable.ic_pause : R.drawable.ic_play_arrow));
            readingAudioButton.setContentDescription(playing
                    ? "Hentikan audio ayat yang sedang diputar atau dimuat"
                    : "Putar audio " + Reciters.displayName(preferences.reciter())
                            + " untuk ayat aktif");
        }
        if (audioStatus != null) audioStatus.setText(audioMessage);
        syncReadingDownloadButton();
    }

    void setAudioSpeed(float speed) {
        preferences.setAudioSpeed(speed);
        if (mediaPlayer != null) {
            try {
                mediaPlayer.setPlaybackParams(mediaPlayer.getPlaybackParams().setSpeed(preferences.audioSpeed()));
            } catch (IllegalStateException | IllegalArgumentException ignored) { }
        }
        if (audioMessage.startsWith("Memutar ") && !playingBismillah) {
            QuranData.Ayah current = currentAyah();
            boolean offline = downloads.localFile(current) != null;
            audioMessage = "Memutar " + data.surah(current.surahNumber).latinName
                    + " ayat " + current.number + " · " + speedText(preferences.audioSpeed())
                    + (offline ? " · offline" : " · streaming");
            if (audioStatus != null) audioStatus.setText(audioMessage);
        }
    }

    void setAudioBoostDb(int decibels) {
        preferences.setAudioBoostDb(decibels);
        applyAudioBoost();
    }

    private static String audioBoostText(int decibels) {
        return decibels == 0 ? "0 dB" : "+" + decibels + " dB";
    }

    private void attachAudioBoost(MediaPlayer player) {
        releaseAudioEnhancer();
        LoudnessEnhancer enhancer = null;
        try {
            enhancer = new LoudnessEnhancer(player.getAudioSessionId());
            enhancer.setTargetGain(preferences.audioBoostDb() * 100);
            enhancer.setEnabled(true);
            loudnessEnhancer = enhancer;
        } catch (RuntimeException unsupported) {
            if (enhancer != null) {
                try { enhancer.setEnabled(false); } catch (RuntimeException ignored) { }
                try { enhancer.release(); } catch (RuntimeException ignored) { }
            }
            loudnessEnhancer = null;
        }
    }

    private void applyAudioBoost() {
        if (loudnessEnhancer == null) return;
        try {
            loudnessEnhancer.setTargetGain(preferences.audioBoostDb() * 100);
            loudnessEnhancer.setEnabled(true);
        } catch (RuntimeException unsupported) {
            releaseAudioEnhancer();
        }
    }

    private void releaseAudioEnhancer() {
        LoudnessEnhancer enhancer = loudnessEnhancer;
        loudnessEnhancer = null;
        if (enhancer == null) return;
        try { enhancer.setEnabled(false); } catch (RuntimeException ignored) { }
        try { enhancer.release(); } catch (RuntimeException ignored) { }
    }

    static String speedText(float speed) {
        return String.format(Locale.ROOT, "%.2f×", speed);
    }

    // ---------------------------------------------------------------------------------------------
    // TV presentation
    // ---------------------------------------------------------------------------------------------

    @Override
    public boolean shouldShowOnExternalDisplay() {
        return data != null && (screen == Screen.READING || settingsOpen);
    }

    @Override
    public View createReadingContent(Context context) {
        return TvReadingContent.build(context, data, preferences, currentIndex, tvTranslationVisible);
    }

    // ---------------------------------------------------------------------------------------------
    // View helpers
    // ---------------------------------------------------------------------------------------------

    private void setContentView(LinearLayout page) {
        root = page;
        super.setContentView(page);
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

    private void styleTabButton(MaterialButton button) {
        int[][] states = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{}
        };
        button.setBackgroundTintList(ColorStateList.valueOf(Color.TRANSPARENT));
        button.setTextColor(new ColorStateList(states, new int[]{Ui.ACCENT, Ui.MUTED}));
        button.setStrokeWidth(0);
        button.setCornerRadius(0);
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

    /** Borderless variant used inside the reading control bar. */
    private MaterialButton barButton(int iconResource, String description, Runnable action) {
        MaterialButton view = iconButton(iconResource, description, action);
        view.setBackgroundTintList(ColorStateList.valueOf(Color.TRANSPARENT));
        view.setStrokeWidth(0);
        view.setRippleColor(ColorStateList.valueOf(Ui.ACCENT_SOFT));
        return view;
    }

    private int dp(int value) {
        return Ui.dp(this, value);
    }

    private LinearLayout.LayoutParams matchWrapWithTop(int top) {
        return Ui.matchWrap(this, top);
    }
}
