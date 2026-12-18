package com.ishar.quran;

/**
 * WCAG contrast ratios computed from hex colour values (no Android classes,
 * so plain JUnit can use this). Used by the pre-delivery audit tests.
 */
final class Contrast {
    private Contrast() { }

    /** Relative luminance of an sRGB colour given as "#RRGGBB" or "RRGGBB". */
    static double luminance(String hex) {
        String clean = hex.startsWith("#") ? hex.substring(1) : hex;
        int rgb = (int) Long.parseLong(clean, 16);
        return luminanceRgb(rgb);
    }

    static double luminanceRgb(int rgb) {
        double r = channel(((rgb >> 16) & 0xFF) / 255.0);
        double g = channel(((rgb >> 8) & 0xFF) / 255.0);
        double b = channel((rgb & 0xFF) / 255.0);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double channel(double c) {
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    /** Contrast ratio between two "#RRGGBB" colours, 1.0 (same) to 21.0. */
    static double ratio(String foreground, String background) {
        double light = luminance(foreground);
        double dark = luminance(background);
        double hi = Math.max(light, dark);
        double lo = Math.min(light, dark);
        return (hi + 0.05) / (lo + 0.05);
    }
}
