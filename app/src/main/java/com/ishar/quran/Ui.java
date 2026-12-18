package com.ishar.quran;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.res.ResourcesCompat;

/**
 * Mushaf-paper design system: warm paper, ink, one deep-green accent.
 * Night mode is the same layout on ink with cream text. Flat rows and
 * hairlines only — no gradients, no floating cards.
 */
final class Ui {
    static int BG;
    static int SURFACE;
    static int SURFACE_HIGH;
    static int OUTLINE;
    static int TEXT;
    static int MUTED;
    static int ACCENT;
    static int ACCENT_SOFT;
    static int ON_ACCENT;
    static int DISABLED;
    static boolean night;

    // Legacy names kept so untouched logic compiles; all map to the paper palette.
    static int GOLD;
    static int CORAL;
    static int TEAL_BRIGHT;
    static int GOLD_WARM;
    static int GOLD_LINE;

    private static Typeface amiriQuran;

    static { apply(false); }

    private Ui() { }

    static void apply(boolean nightMode) {
        night = nightMode;
        if (nightMode) {
            BG = Color.rgb(18, 16, 12);
            SURFACE = Color.rgb(26, 23, 18);
            SURFACE_HIGH = Color.rgb(34, 30, 23);
            // 2.0.2: night hairline raised #4A4232 -> #6B5F45 so the outline
            // reaches >= 2:1 against every night surface (was 1.67-1.92:1,
            // now 2.64-3.03:1). Light scheme intentionally unchanged.
            OUTLINE = Color.rgb(107, 95, 69);
            TEXT = Color.rgb(242, 234, 216);
            MUTED = Color.rgb(196, 184, 158);
            ACCENT = Color.rgb(143, 203, 155);
            ACCENT_SOFT = Color.rgb(31, 46, 34);
            ON_ACCENT = Color.rgb(14, 26, 17);
            DISABLED = Color.rgb(122, 113, 94);
        } else {
            BG = Color.rgb(247, 241, 227);
            SURFACE = Color.rgb(255, 251, 240);
            SURFACE_HIGH = Color.rgb(239, 231, 211);
            OUTLINE = Color.rgb(216, 207, 187);
            TEXT = Color.rgb(28, 26, 21);
            MUTED = Color.rgb(92, 86, 72);
            ACCENT = Color.rgb(20, 83, 45);
            ACCENT_SOFT = Color.rgb(231, 239, 228);
            ON_ACCENT = Color.rgb(247, 241, 227);
            DISABLED = Color.rgb(150, 142, 124);
        }
        GOLD = ACCENT;
        CORAL = ACCENT;
        TEAL_BRIGHT = ACCENT;
        GOLD_WARM = SURFACE_HIGH;
        GOLD_LINE = OUTLINE;
    }

    /** Bundled Amiri Quran (OFL 1.1) for Arabic text on phone and TV. */
    static Typeface amiri(Context context) {
        if (amiriQuran == null) {
            try {
                amiriQuran = ResourcesCompat.getFont(context, R.font.amiri_quran);
            } catch (RuntimeException ignored) {
                amiriQuran = Typeface.DEFAULT;
            }
            if (amiriQuran == null) amiriQuran = Typeface.DEFAULT;
        }
        return amiriQuran;
    }

    static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable shape(Context context, int fill, float radiusDp, float strokeDp, int strokeColor) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(context, radiusDp));
        if (strokeDp > 0) drawable.setStroke(Math.max(1, dp(context, strokeDp)), strokeColor);
        return drawable;
    }

    static GradientDrawable oval(Context context, int fill, float strokeDp, int strokeColor) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(fill);
        if (strokeDp > 0) drawable.setStroke(Math.max(1, dp(context, strokeDp)), strokeColor);
        return drawable;
    }

    static TextView text(Context context, CharSequence value, float sizeSp, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(color);
        view.setIncludeFontPadding(true);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    /** Instant press feedback: subtle scale on touch-down, 120 ms ease-out. */
    static void pressable(View view) {
        view.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(120).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
                    break;
                default:
                    break;
            }
            return false;
        });
    }

    static View hairline(Context context) {
        View line = new View(context);
        line.setBackgroundColor(OUTLINE);
        line.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return line;
    }

    /**
     * Hairlines must always use this: a plain View with WRAP_CONTENT height
     * takes the whole remaining height under AT_MOST and blankets the screen
     * (the 2.0.0 reader bug). Height is locked to exactly 1 dp.
     */
    static LinearLayout.LayoutParams hairlineParams(Context context, float topDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(context, 1)));
        params.topMargin = dp(context, topDp);
        return params;
    }

    static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    static LinearLayout.LayoutParams matchWrap(Context context, float topDp) {
        LinearLayout.LayoutParams params = matchWrap();
        params.topMargin = dp(context, topDp);
        return params;
    }
}
