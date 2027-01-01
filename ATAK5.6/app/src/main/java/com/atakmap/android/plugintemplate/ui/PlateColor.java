package com.atakmap.android.plugintemplate.ui;

/** Colors of a report button. Pure Java, so it's unit-tested off-device. */
public final class PlateColor {

    public static final int DARK_TEXT = 0xFF17191A;
    public static final int LIGHT_TEXT = 0xFFFFFFFF;
    /** Used when the project gives no color, or one Android can't read. */
    public static final int FALLBACK = 0xFF315D84;

    private PlateColor() {}

    /** {@code #RGB}, {@code #RRGGBB} or {@code #AARRGGBB}; the result is always opaque. */
    public static int parse(String value) {
        if (value == null) return FALLBACK;
        String hex = value.trim();
        if (!hex.startsWith("#")) return FALLBACK;
        hex = hex.substring(1);
        if (hex.length() == 3) {
            StringBuilder wide = new StringBuilder(6);
            for (char c : hex.toCharArray()) wide.append(c).append(c);
            hex = wide.toString();
        }
        if (hex.length() != 6 && hex.length() != 8) return FALLBACK;
        for (char c : hex.toCharArray()) {
            if (Character.digit(c, 16) < 0) return FALLBACK;
        }
        return 0xFF000000 | (int) (Long.parseLong(hex, 16) & 0xFFFFFF);
    }

    /** Black or white, whichever is easier to read on {@code background}. */
    public static int textOn(int background) {
        return contrast(background, LIGHT_TEXT) >= contrast(background, DARK_TEXT)
                ? LIGHT_TEXT : DARK_TEXT;
    }

    /** WCAG contrast ratio, 1 to 21. */
    static double contrast(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double luminance(int color) {
        return 0.2126 * linear(color >> 16 & 0xFF) + 0.7152 * linear(color >> 8 & 0xFF)
                + 0.0722 * linear(color & 0xFF);
    }

    private static double linear(int channel) {
        double c = channel / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }
}
