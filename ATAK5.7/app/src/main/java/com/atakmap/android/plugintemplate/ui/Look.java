package com.atakmap.android.plugintemplate.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Colors, fonts and the few building blocks every QuickCapture screen shares. */
public final class Look {

    public static final int PANE = 0xFF2C2F31;
    public static final int BAR = 0xFF1F2223;
    public static final int RAISED = 0xFF44494C;
    public static final int TRACK = 0xFF3C4144;
    public static final int LINE = 0xFF4A5053;
    public static final int FIELD_EDGE = 0xFF767D81;
    public static final int TEXT = 0xFFFFFFFF;
    public static final int QUIET = 0xFFC3C9CC;
    public static final int HINT = 0xFFAAB1B4;
    public static final int WARN = 0xFFFFB4A8;
    public static final int INK = PlateColor.DARK_TEXT;

    final Context context;
    final Typeface medium;
    final Typeface semiBold;
    final Typeface bold;
    final Typeface plateBold;
    final Typeface plateSemiBold;

    public Look(Context context) {
        this.context = context;
        medium = font("Barlow-Medium", Typeface.DEFAULT);
        semiBold = font("Barlow-SemiBold", Typeface.DEFAULT_BOLD);
        bold = font("Barlow-Bold", Typeface.DEFAULT_BOLD);
        plateBold = font("BarlowSemiCondensed-Bold", Typeface.DEFAULT_BOLD);
        plateSemiBold = font("BarlowSemiCondensed-SemiBold", Typeface.DEFAULT_BOLD);
    }

    private Typeface font(String name, Typeface fallback) {
        try {
            return Typeface.createFromAsset(context.getAssets(), "fonts/" + name + ".ttf");
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    int dp(float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    TextView text(CharSequence value, float size, int color, Typeface face) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        view.setTextColor(color);
        view.setTypeface(face);
        view.setIncludeFontPadding(false);
        return view;
    }

    TextView title(CharSequence value, int color) {
        TextView view = text(value, 23, color, semiBold);
        view.setSingleLine(true);
        view.setEllipsize(TextUtils.TruncateAt.END);
        return view;
    }

    ImageView icon(int drawable, int color) {
        ImageView view = new ImageView(context);
        view.setImageDrawable(context.getResources().getDrawable(drawable, null).mutate());
        view.setColorFilter(color);
        return view;
    }

    /** A 48 dp square with an icon in it. */
    ImageView iconButton(int drawable, int color, float size, String description) {
        ImageView view = icon(drawable, color);
        int pad = dp((48 - size) / 2);
        view.setPadding(pad, pad, pad, pad);
        view.setBackground(pressable(box(0, 24), color, 24));
        view.setContentDescription(description);
        view.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        return view;
    }

    GradientDrawable box(int color, float radius) {
        GradientDrawable box = new GradientDrawable();
        box.setColor(color);
        box.setCornerRadius(dp(radius));
        return box;
    }

    Drawable pressable(Drawable content, int ink, float radius) {
        return new RippleDrawable(ColorStateList.valueOf(ink & 0xFFFFFF | 0x40000000),
                content, box(0xFFFFFFFF, radius));
    }

    /** Icon (0 for none) and words, centered. */
    LinearLayout button(int drawable, float iconSize, String label, float size, Typeface face,
                        int background, int color, float radius) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER);
        row.setPadding(dp(8), dp(4), dp(8), dp(4));
        row.setBackground(pressable(box(background, radius), color, radius));
        row.setContentDescription(label);
        row.setFocusable(true);
        if (drawable != 0) {
            row.addView(icon(drawable, color), new LinearLayout.LayoutParams(dp(iconSize), dp(iconSize)));
        }
        if (!label.isEmpty()) {
            TextView words = text(label, size, color, face);
            words.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lp = wrap();
            if (drawable != 0) lp.leftMargin = dp(10);
            row.addView(words, lp);
        }
        return row;
    }

    LinearLayout mainButton(int drawable, String label) {
        LinearLayout button = button(drawable, 25, label, 21, bold, TEXT, INK, 8);
        button.setMinimumHeight(dp(54));
        return button;
    }

    LinearLayout secondButton(String label) {
        LinearLayout button = button(0, 0, label, 18, semiBold, RAISED, TEXT, 7);
        button.setMinimumHeight(dp(46));
        return button;
    }

    LinearLayout column() {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    /** The 54 dp bar on top of every page. */
    LinearLayout bar(int background) {
        LinearLayout bar = new LinearLayout(context);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(background);
        bar.setMinimumHeight(dp(54));
        bar.setPadding(dp(16), 0, dp(6), 0);
        return bar;
    }

    /** Bar with an optional back arrow and a title that takes the free space. */
    LinearLayout titleBar(String title, View.OnClickListener back) {
        LinearLayout bar = bar(BAR);
        if (back != null) {
            bar.setPadding(dp(4), 0, dp(6), 0);
            ImageView arrow = iconButton(com.atakmap.android.quickcapture.plugin.R.drawable
                    .qc_ic_chevron_left, TEXT, 30, "Back");
            arrow.setOnClickListener(back);
            bar.addView(arrow);
        }
        LinearLayout.LayoutParams lp = fill();
        if (back != null) lp.leftMargin = dp(8);
        bar.addView(title(title, TEXT), lp);
        return bar;
    }

    static LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    /** Full width, as tall as needed. */
    static LinearLayout.LayoutParams wide() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    /** In a row: the width that is left over. */
    static LinearLayout.LayoutParams fill() {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
    }

    /** In a column: the height that is left over. */
    static LinearLayout.LayoutParams fillHeight() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
    }
}
