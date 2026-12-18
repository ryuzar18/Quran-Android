package com.ishar.quran;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;


/**
 * TV presentation page, night mushaf style. The active ayah is centred using the
 * Presentation window's actual laid-out size (measured in onLayout), never
 * DisplayMetrics — that mismatch blanked the TV in 1.1.0. Previous ayat stack
 * above, following below; neighbours may clip for very long ayat. Auto size
 * picks the largest Arabic size whose whole active block fits the real window;
 * a manual size that exceeds the window is scaled down until it fits.
 */
final class TvReadingContent {
    private static final int HORIZONTAL_PADDING_DP = 48;
    private static final int VERTICAL_PADDING_DP = 24;
    private static final int AYAH_SPACING_DP = 20;

    private TvReadingContent() { }

    static View build(Context context, QuranData data, ReadingPreferences preferences,
                      int currentIndex, boolean showTranslation) {
        return new TvPage(context, data, preferences, currentIndex, showTranslation);
    }

    private static final class TvPage extends FrameLayout {
        private final QuranData data;
        private final ReadingPreferences preferences;
        private final int currentIndex;
        private final boolean showTranslation;
        private int builtWidth = -1;
        private int builtHeight = -1;

        TvPage(Context context, QuranData data, ReadingPreferences preferences,
               int currentIndex, boolean showTranslation) {
            super(context);
            this.data = data;
            this.preferences = preferences;
            this.currentIndex = currentIndex;
            this.showTranslation = showTranslation;
            setBackgroundColor(nightBg());
        }

        @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
            int width = right - left;
            int height = bottom - top;
            if (width > 0 && height > 0 && (width != builtWidth || height != builtHeight)) {
                builtWidth = width;
                builtHeight = height;
                rebuild(width, height);
            }
            super.onLayout(changed, left, top, right, bottom);
        }

        private void rebuild(int width, int height) {
            removeAllViews();
            Context context = getContext();
            int horizontalPadding = Ui.dp(context, HORIZONTAL_PADDING_DP);
            int verticalPadding = Ui.dp(context, VERTICAL_PADDING_DP);
            int contentWidth = Math.max(1, width - horizontalPadding * 2);
            int contentHeight = Math.max(1, height - verticalPadding * 2);
            int spacing = Ui.dp(context, AYAH_SPACING_DP);

            int activeIndex = Math.max(0, Math.min(currentIndex, data.ayahs.size() - 1));
            QuranData.Ayah active = data.ayahs.get(activeIndex);

            int[] sizes;
            if (preferences.tvAutoSize()) {
                sizes = autoSizes(context, active, showTranslation, contentWidth, contentHeight);
            } else {
                sizes = new int[]{preferences.tvFontArabic(), preferences.tvFontLatin(),
                        preferences.tvFontTranslation()};
                sizes = shrinkToFit(context, active, showTranslation, sizes, contentWidth, contentHeight);
            }

            View activeBlock = buildBlock(context, active, sizes[0], sizes[1], sizes[2],
                    showTranslation, true);
            int activeHeight = measureBlock(activeBlock, contentWidth);
            int activeTop = verticalPadding + Math.max(0, (contentHeight - activeHeight) / 2);
            addBlock(activeBlock, horizontalPadding, activeTop, contentWidth);

            int neighbourArabic = Math.max(16, Math.round(sizes[0] * 0.55f));
            int neighbourLatin = Math.max(12, Math.round(sizes[1] * 0.8f));
            int neighbourTranslation = Math.max(12, Math.round(sizes[2] * 0.8f));

            int top = activeTop;
            for (int index = activeIndex - 1; index >= 0; index--) {
                View block = buildBlock(context, data.ayahs.get(index), neighbourArabic,
                        neighbourLatin, neighbourTranslation, showTranslation, false);
                int blockHeight = measureBlock(block, contentWidth);
                top = top - spacing - blockHeight;
                addBlock(block, horizontalPadding, top, contentWidth);
                if (top + blockHeight <= 0) break;
            }

            int bottomEdge = activeTop + activeHeight;
            for (int index = activeIndex + 1; index < data.ayahs.size(); index++) {
                View block = buildBlock(context, data.ayahs.get(index), neighbourArabic,
                        neighbourLatin, neighbourTranslation, showTranslation, false);
                int blockHeight = measureBlock(block, contentWidth);
                int blockTop = bottomEdge + spacing;
                addBlock(block, horizontalPadding, blockTop, contentWidth);
                bottomEdge = blockTop + blockHeight;
                if (blockTop >= height) break;
            }

            // Mushaf double frame around the whole page, drawn last so it stays
            // visible over neighbour boxes that clip at the edges. Insets sit
            // inside the existing content padding, so the active ayah centre
            // and text width are unchanged.
            addFrame(context, width, height, 16, 14, 1, nightLine());
            addFrame(context, width, height, 22, 20, 1, nightAccentDim());
        }

        private void addFrame(Context context, int width, int height,
                              int insetXDp, int insetYDp, int strokeDp, int color) {
            View frame = new View(context);
            frame.setBackground(Ui.shape(context, android.graphics.Color.TRANSPARENT,
                    4, strokeDp, color));
            frame.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            int insetX = Ui.dp(context, insetXDp);
            int insetY = Ui.dp(context, insetYDp);
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                    Math.max(1, width - insetX * 2), Math.max(1, height - insetY * 2));
            params.leftMargin = insetX;
            params.topMargin = insetY;
            addView(frame, params);
        }

        private void addBlock(View block, int left, int top, int width) {
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                    width, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.leftMargin = left;
            params.topMargin = top;
            addView(block, params);
        }
    }

    private static int nightBg() {
        return android.graphics.Color.rgb(18, 16, 12);
    }

    private static int nightText() {
        return android.graphics.Color.rgb(242, 234, 216);
    }

    private static int nightMuted() {
        return android.graphics.Color.rgb(196, 184, 158);
    }

    private static int nightAccent() {
        return android.graphics.Color.rgb(143, 203, 155);
    }

    private static int nightLine() {
        return android.graphics.Color.rgb(74, 66, 50);
    }

    private static int nightAccentDim() {
        return android.graphics.Color.rgb(62, 96, 70);
    }

    private static int nightSurface() {
        return android.graphics.Color.rgb(26, 23, 18);
    }

    private static int[] autoSizes(Context context, QuranData.Ayah ayah, boolean showTranslation,
                                   int contentWidth, int contentHeight) {
        int low = 18;
        int high = 120;
        int best = low;
        while (low <= high) {
            int mid = (low + high) / 2;
            int[] sizes = proportional(mid);
            View block = buildBlock(context, ayah, sizes[0], sizes[1], sizes[2],
                    showTranslation, true);
            if (measureBlock(block, contentWidth) <= contentHeight) {
                best = mid;
                low = mid + 1;
            } else {
                high = mid - 1;
            }
        }
        return proportional(best);
    }

    /** Manual sizes are honoured, but never allowed to overflow the real window. */
    private static int[] shrinkToFit(Context context, QuranData.Ayah ayah, boolean showTranslation,
                                     int[] sizes, int contentWidth, int contentHeight) {
        int[] result = sizes.clone();
        while (result[0] > 14) {
            View block = buildBlock(context, ayah, result[0], result[1], result[2],
                    showTranslation, true);
            if (measureBlock(block, contentWidth) <= contentHeight) break;
            result[0] = Math.max(14, Math.round(result[0] * 0.92f));
            result[1] = Math.max(11, Math.round(result[1] * 0.92f));
            result[2] = Math.max(11, Math.round(result[2] * 0.92f));
        }
        return result;
    }

    private static int[] proportional(int arabicSp) {
        return new int[]{arabicSp,
                Math.max(12, Math.round(arabicSp * 0.5f)),
                Math.max(12, Math.round(arabicSp * 0.45f))};
    }

    private static int measureBlock(View block, int contentWidth) {
        block.measure(View.MeasureSpec.makeMeasureSpec(contentWidth, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        return block.getMeasuredHeight();
    }

    /**
     * Tests the TV block layout against the longest ayah using the connected
     * display's metrics (settings gate only; the page itself measures its window).
     */
    static boolean fitsLongestAyah(Context context, QuranData data, int arabicSp, int latinSp,
                                   int translationSp) {
        int longestIndex = data.indexOf(2, 282);
        if (longestIndex < 0) return false;
        android.util.DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        int horizontalPadding = Ui.dp(context, HORIZONTAL_PADDING_DP);
        int verticalPadding = Ui.dp(context, VERTICAL_PADDING_DP);
        int contentWidth = Math.max(Ui.dp(context, 32), metrics.widthPixels - horizontalPadding * 2);
        int availableHeight = Math.max(0, metrics.heightPixels - verticalPadding * 2);
        QuranData.Ayah longest = data.ayahs.get(longestIndex);
        View block = buildBlock(context, longest, arabicSp, latinSp, translationSp, true, true);
        return measureBlock(block, contentWidth) <= availableHeight;
    }

    private static View buildBlock(Context context, QuranData.Ayah ayah, int arabicSp, int latinSp,
                                   int translationSp, boolean showTranslation, boolean active) {
        LinearLayout block = new LinearLayout(context);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setGravity(Gravity.CENTER_HORIZONTAL);
        block.setPadding(Ui.dp(context, 28), Ui.dp(context, 14), Ui.dp(context, 28), Ui.dp(context, 14));
        // Each ayah in its own bordered box: active green and thicker,
        // neighbours thin outline. Measured with the block, so auto-size
        // and centring account for the box.
        block.setBackground(Ui.shape(context,
                active ? nightSurface() : android.graphics.Color.TRANSPARENT,
                8, active ? 2 : 1, active ? nightAccent() : nightLine()));

        String label = (active ? "Ayat aktif · " : "") + ayah.surahNumber + " : " + ayah.number;
        TextView labelView = Ui.text(context, label, 14, active ? nightAccent() : nightMuted(), active);
        labelView.setGravity(Gravity.CENTER);
        block.addView(labelView, Ui.matchWrap());

        TextView arabic = Ui.text(context, ayah.arabic + " " + Reciters.ayahNumberMark(ayah.number), arabicSp, nightText(), false);
        arabic.setTypeface(Ui.amiri(context));
        arabic.setGravity(Gravity.CENTER);
        arabic.setTextDirection(View.TEXT_DIRECTION_RTL);
        arabic.setLineSpacing(Ui.dp(context, 6), 1.05f);
        arabic.setPadding(0, Ui.dp(context, 8), 0, Ui.dp(context, 6));
        block.addView(arabic, Ui.matchWrap());

        TextView latin = Ui.text(context, ayah.transliteration, latinSp, nightText(), false);
        latin.setGravity(Gravity.CENTER);
        latin.setLineSpacing(Ui.dp(context, 2), 1.0f);
        block.addView(latin, Ui.matchWrap());

        if (showTranslation) {
            TextView translation = Ui.text(context, ayah.translation, translationSp, nightMuted(), false);
            translation.setGravity(Gravity.CENTER);
            translation.setLineSpacing(Ui.dp(context, 2), 1.0f);
            translation.setPadding(0, Ui.dp(context, 6), 0, 0);
            block.addView(translation, Ui.matchWrap());
        }

        if (active) {
            View rule = new View(context);
            rule.setBackgroundColor(nightAccent());
            LinearLayout.LayoutParams ruleParams = new LinearLayout.LayoutParams(
                    Ui.dp(context, 64), Math.max(1, Ui.dp(context, 2)));
            ruleParams.topMargin = Ui.dp(context, 12);
            ruleParams.gravity = Gravity.CENTER_HORIZONTAL;
            block.addView(rule, ruleParams);
        }
        block.setContentDescription((active ? "Ayat aktif. " : "Ayat lain. ")
                + "Surah " + ayah.surahNumber + ", ayat " + ayah.number);
        return block;
    }
}
