package com.atakmap.android.plugintemplate.ui;

import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.atakmap.android.quickcapture.plugin.R;

/**
 * One report button, drawn like a road sign: the project's color, a thin line just inside the
 * edge, and the project's own icon. Its second line says what happened to the last report.
 */
final class Plate extends LinearLayout {

    private final Look look;
    private final String label;
    private final int color;
    private final boolean link;
    private final ImageView sign;
    private final TextView name;
    private final LinearLayout statusRow;
    private final ImageView statusIcon;
    private final TextView statusText;

    /**
     * @param narrow  three or more buttons in a row: the icon goes above the words
     * @param tablet  bigger icon and words
     */
    Plate(Look look, String label, int color, boolean link, boolean narrow, boolean tablet) {
        super(look.context);
        this.look = look;
        this.label = label;
        this.color = color;
        this.link = link;
        setOrientation(narrow ? VERTICAL : HORIZONTAL);
        setGravity(narrow ? Gravity.CENTER : Gravity.CENTER_VERTICAL);
        setPadding(look.dp(10), look.dp(8), look.dp(12), look.dp(8));
        setMinimumHeight(look.dp(tablet ? 132 : narrow ? 112 : 88));
        setFocusable(true);

        sign = new ImageView(look.context);
        sign.setScaleType(ImageView.ScaleType.FIT_CENTER);
        sign.setVisibility(GONE);
        int size = look.dp(tablet ? (narrow ? 60 : 84) : (narrow ? 40 : 60));
        LayoutParams signLp = new LayoutParams(size, size);
        if (narrow) signLp.bottomMargin = look.dp(4);
        else signLp.rightMargin = look.dp(6);
        addView(sign, signLp);

        LinearLayout words = look.column();
        if (narrow) words.setGravity(Gravity.CENTER_HORIZONTAL);
        name = look.text(label, tablet ? (narrow ? 22 : 28) : (narrow ? 18 : 22), 0, look.plateBold);
        name.setLineSpacing(0, 0.92f);
        if (narrow) name.setGravity(Gravity.CENTER);
        words.addView(name, Look.wrap());

        statusRow = new LinearLayout(look.context);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        statusIcon = new ImageView(look.context);
        int small = look.dp(tablet ? 20 : 17);
        LayoutParams iconLp = new LayoutParams(small, small);
        iconLp.rightMargin = look.dp(4);
        statusRow.addView(statusIcon, iconLp);
        statusText = look.text("", tablet ? 19 : 16, 0, look.plateSemiBold);
        statusRow.addView(statusText, Look.wrap());
        LayoutParams statusLp = Look.wrap();
        statusLp.topMargin = look.dp(4);
        words.addView(statusRow, statusLp);
        addView(words, narrow ? Look.wide() : Look.fill());
        if (!narrow) setPadding(look.dp(14), look.dp(8), look.dp(12), look.dp(8));

        setStatus(ReportLog.State.NONE, "");
    }

    void setIcon(Bitmap icon) {
        if (icon == null) return;
        sign.setImageBitmap(icon);
        sign.setVisibility(VISIBLE);
        if (getOrientation() == HORIZONTAL) {
            setPadding(look.dp(8), look.dp(8), look.dp(12), look.dp(8));
        }
    }

    void setStatus(ReportLog.State state, String text) {
        boolean failed = state == ReportLog.State.FAILED;
        int ink = failed ? Look.TEXT : PlateColor.textOn(color);
        if (link && text.isEmpty()) text = "Opens a link";

        GradientDrawable edge = look.box(0, 6);
        if (failed) edge.setStroke(look.dp(2), color, look.dp(7), look.dp(4));
        else edge.setStroke(look.dp(2), ink);
        LayerDrawable face = new LayerDrawable(
                new Drawable[]{look.box(failed ? Look.BAR : color, 9), edge});
        int inset = look.dp(4);
        face.setLayerInset(1, inset, inset, inset, inset);
        // Keep this view's own padding: a layered background would replace it.
        int l = getPaddingLeft(), t = getPaddingTop(), r = getPaddingRight(), b = getPaddingBottom();
        setBackground(look.pressable(face, ink, 9));
        setPadding(l, t, r, b);

        name.setTextColor(ink);
        statusText.setTextColor(ink);
        statusText.setText(text);
        int icon = failed ? R.drawable.qc_ic_rotate_cw
                : state == ReportLog.State.SENT ? R.drawable.qc_ic_check
                : link ? R.drawable.qc_ic_external_link : 0;
        statusIcon.setVisibility(icon == 0 ? View.GONE : View.VISIBLE);
        if (icon != 0) {
            statusIcon.setImageDrawable(look.context.getResources().getDrawable(icon, null).mutate());
            statusIcon.setColorFilter(ink);
        }
        statusRow.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
        setContentDescription(text.isEmpty() ? label : label + ". " + text);
    }
}
