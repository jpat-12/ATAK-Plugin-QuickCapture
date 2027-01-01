package com.atakmap.android.plugintemplate.ui;

import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.atakmap.android.plugintemplate.qc.PhotoRule;
import com.atakmap.android.plugintemplate.qc.QuickCaptureProject;
import com.atakmap.android.quickcapture.plugin.R;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The questions of one report and its photo, on a page inside the pane. Also used for the
 * questions a project asks once when it opens; those have no photo.
 */
public final class ReportForm extends LinearLayout {

    public interface Listener {
        void onBack();
        void onTakePhoto();
        /** Every required question is answered. Questions left empty have a null value. */
        void onSend(Map<String, Object> answers);
    }

    private final Look look;
    private final List<QuickCaptureProject.UserInput> inputs;
    private final String sendLabel;
    private final Listener listener;
    private final ScrollView scroll;
    private final LinearLayout footer;
    private final Map<String, TextView> labels = new LinkedHashMap<>();
    private final Map<String, EditText> edits = new LinkedHashMap<>();
    private final Map<String, Integer> picks = new LinkedHashMap<>();

    private PhotoRule rule;
    private String note = "";
    private Bitmap lastPhoto;
    private int photoCount;

    /** @param color the report button's color, or null for a page that belongs to no button */
    ReportForm(Look look, String title, Integer color, Bitmap icon,
               List<QuickCaptureProject.UserInput> inputs, PhotoRule rule, String sendLabel,
               boolean canGoBack, View extra, Listener listener) {
        super(look.context);
        this.look = look;
        this.inputs = inputs;
        this.rule = rule;
        this.sendLabel = sendLabel;
        this.listener = listener;
        setOrientation(VERTICAL);

        int background = color == null ? Look.BAR : color;
        int ink = color == null ? Look.TEXT : PlateColor.textOn(color);
        LinearLayout bar = look.bar(background);
        if (canGoBack) {
            bar.setPadding(look.dp(4), 0, look.dp(6), 0);
            ImageView arrow = look.iconButton(R.drawable.qc_ic_chevron_left, ink, 30, "Back");
            arrow.setOnClickListener(v -> listener.onBack());
            bar.addView(arrow);
        }
        if (icon != null) {
            ImageView sign = new ImageView(look.context);
            sign.setImageBitmap(icon);
            LayoutParams lp = new LayoutParams(look.dp(46), look.dp(46));
            lp.leftMargin = look.dp(8);
            bar.addView(sign, lp);
        }
        LayoutParams titleLp = Look.fill();
        if (canGoBack || icon != null) titleLp.leftMargin = look.dp(8);
        bar.addView(look.title(title, ink), titleLp);
        if (extra != null) bar.addView(extra);
        addView(bar, Look.wide());

        LinearLayout body = look.column();
        body.setPadding(look.dp(16), look.dp(10), look.dp(16), look.dp(4));
        for (QuickCaptureProject.UserInput input : inputs) addQuestion(body, input);
        scroll = new ScrollView(look.context);
        scroll.addView(body);
        addView(scroll, Look.fillHeight());

        footer = look.column();
        footer.setBackgroundColor(Look.BAR);
        footer.setPadding(look.dp(16), look.dp(8), look.dp(16), look.dp(10));
        addView(footer, Look.wide());
        fillFooter();
    }

    /** What the layer allows, once that is known. {@code note} explains a change. */
    public void setPhotoRule(PhotoRule rule, String note) {
        this.rule = rule;
        this.note = note;
        fillFooter();
    }

    public void setPhotos(Bitmap last, int count) {
        lastPhoto = last;
        photoCount = count;
        fillFooter();
    }

    /** Whether leaving the page would lose an answer or a photo. */
    public boolean isStarted() {
        if (photoCount > 0 || !picks.isEmpty()) return true;
        for (EditText edit : edits.values()) {
            if (!edit.getText().toString().trim().isEmpty()) return true;
        }
        return false;
    }

    private void addQuestion(LinearLayout body, QuickCaptureProject.UserInput input) {
        TextView label = look.text(labelFor(input), 17, Look.TEXT, look.semiBold);
        labels.put(input.id, label);
        LayoutParams labelLp = Look.wide();
        labelLp.bottomMargin = look.dp(6);
        body.addView(label, labelLp);

        View field = input.choices.isEmpty() ? textField(input) : choiceField(input);
        LayoutParams fieldLp = Look.wide();
        fieldLp.bottomMargin = look.dp(12);
        body.addView(field, fieldLp);
    }

    private CharSequence labelFor(QuickCaptureProject.UserInput input) {
        if (input.required) return input.label;
        SpannableStringBuilder text = new SpannableStringBuilder(input.label).append("  optional");
        text.setSpan(new ForegroundColorSpan(Look.QUIET), input.label.length(), text.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return text;
    }

    private View textField(QuickCaptureProject.UserInput input) {
        EditText edit = field(look, "");
        edit.setInputType(input.numeric
                ? InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                        | InputType.TYPE_NUMBER_FLAG_SIGNED
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                        | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        edit.setTypeface(look.medium);   // setInputType can reset it
        edits.put(input.id, edit);
        return edit;
    }

    /** A boxed text field. */
    static EditText field(Look look, String hint) {
        EditText edit = new EditText(look.context);
        GradientDrawable box = look.box(Look.BAR, 7);
        box.setStroke(look.dp(2), Look.FIELD_EDGE);
        edit.setBackground(box);
        edit.setPadding(look.dp(12), look.dp(10), look.dp(12), look.dp(10));
        edit.setMinHeight(look.dp(50));
        edit.setGravity(Gravity.CENTER_VERTICAL);
        edit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        edit.setTextColor(Look.TEXT);
        edit.setHintTextColor(Look.HINT);
        edit.setHint(hint);
        edit.setTypeface(look.medium);
        edit.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN);
        return edit;
    }

    private View choiceField(QuickCaptureProject.UserInput input) {
        ChoiceGrid grid = new ChoiceGrid(look.context, look.dp(8));
        List<TextView> buttons = new ArrayList<>();
        for (int i = 0; i < input.choices.size(); i++) {
            final int index = i;
            TextView button = look.text(input.choices.get(i).name, 18, Look.TEXT, look.semiBold);
            button.setGravity(Gravity.CENTER);
            button.setMinHeight(look.dp(46));
            button.setPadding(look.dp(10), look.dp(6), look.dp(10), look.dp(6));
            button.setFocusable(true);
            button.setOnClickListener(v -> {
                Integer before = picks.get(input.id);
                if (before != null && before == index && !input.required) picks.remove(input.id);
                else picks.put(input.id, index);
                labels.get(input.id).setTextColor(Look.TEXT);
                paint(buttons, picks.get(input.id));
            });
            buttons.add(button);
            grid.addView(button);
        }
        paint(buttons, null);
        return grid;
    }

    private void paint(List<TextView> buttons, Integer picked) {
        for (int i = 0; i < buttons.size(); i++) {
            boolean on = picked != null && picked == i;
            TextView button = buttons.get(i);
            int l = button.getPaddingLeft(), t = button.getPaddingTop();
            button.setBackground(look.pressable(look.box(on ? Look.TEXT : Look.RAISED, 7),
                    on ? Look.INK : Look.TEXT, 7));
            button.setPadding(l, t, l, t);
            button.setTextColor(on ? Look.INK : Look.TEXT);
            button.setSelected(on);
        }
    }

    private void fillFooter() {
        footer.removeAllViews();
        boolean needsPhoto = !rule.canSubmit(photoCount);
        String why = needsPhoto ? "This report needs a photo." : note;
        if (!why.isEmpty()) {
            LayoutParams lp = Look.wide();
            lp.bottomMargin = look.dp(8);
            footer.addView(look.text(why, 17, Look.QUIET, look.medium), lp);
        }
        if (needsPhoto) {
            View take = look.mainButton(R.drawable.qc_ic_camera, "Take photo");
            take.setOnClickListener(v -> listener.onTakePhoto());
            footer.addView(take, Look.wide());
            return;
        }
        LinearLayout row = new LinearLayout(look.context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        if (photoCount > 0) row.addView(thumbnail(), gapRight(76, 56));
        if (rule.mode != PhotoRule.Mode.NONE) {
            LinearLayout camera = look.button(R.drawable.qc_ic_camera, 26, "", 18, look.semiBold,
                    Look.RAISED, Look.TEXT, 7);
            camera.setContentDescription(rule.canTakeMore(photoCount)
                    ? "Take a photo" : "Take the photo again");
            camera.setOnClickListener(v -> listener.onTakePhoto());
            row.addView(camera, gapRight(60, 54));
        }
        View send = look.mainButton(0, sendLabel);
        send.setOnClickListener(v -> trySend());
        row.addView(send, Look.fill());
        footer.addView(row, Look.wide());
    }

    private LayoutParams gapRight(int width, int height) {
        LayoutParams lp = new LayoutParams(look.dp(width), look.dp(height));
        lp.rightMargin = look.dp(10);
        return lp;
    }

    private View thumbnail() {
        FrameLayout frame = new FrameLayout(look.context);
        frame.setBackground(look.box(Look.RAISED, 4));
        frame.setClipToOutline(true);
        ImageView image = new ImageView(look.context);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setImageBitmap(lastPhoto);
        frame.addView(image, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        if (photoCount > 1) {
            TextView count = look.text(String.valueOf(photoCount), 16, Look.TEXT, look.bold);
            count.setBackground(look.box(Look.BAR, 4));
            count.setPadding(look.dp(6), look.dp(2), look.dp(6), look.dp(2));
            frame.addView(count, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM | Gravity.RIGHT));
        }
        frame.setContentDescription(photoCount == 1 ? "Photo taken" : photoCount + " photos taken");
        return frame;
    }

    private void trySend() {
        Map<String, Object> answers = new LinkedHashMap<>();
        TextView missing = null;
        for (QuickCaptureProject.UserInput input : inputs) {
            Object value = answer(input);
            TextView label = labels.get(input.id);
            boolean bad = input.required && (value == null || String.valueOf(value).isEmpty());
            label.setTextColor(bad ? Look.WARN : Look.TEXT);
            label.setText(bad ? input.label + "  Answer this first" : labelFor(input));
            if (bad && missing == null) missing = label;
            answers.put(input.id, value);
        }
        if (missing != null) {
            scroll.smoothScrollTo(0, missing.getTop() - look.dp(10));
            return;
        }
        listener.onSend(answers);
    }

    private Object answer(QuickCaptureProject.UserInput input) {
        EditText edit = edits.get(input.id);
        if (edit == null) {
            Integer index = picks.get(input.id);
            return index == null ? null : input.choices.get(index).code;
        }
        String typed = edit.getText().toString().trim();
        // An empty number would be sent as text, which ArcGIS refuses for a number field.
        return typed.isEmpty() && input.numeric ? null : typed;
    }

}
