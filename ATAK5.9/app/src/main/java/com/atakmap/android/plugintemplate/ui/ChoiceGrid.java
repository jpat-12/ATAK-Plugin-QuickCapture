package com.atakmap.android.plugintemplate.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/**
 * Equal-width buttons, as many in a row as their words allow, filling the whole width.
 * Rows stay even: five choices that fit four in a row become three and two.
 */
final class ChoiceGrid extends ViewGroup {

    private final int gap;
    private int columns = 1;

    ChoiceGrid(Context context, int gap) {
        super(context);
        this.gap = gap;
    }

    static int columnsFor(int count, int widest, int width, int gap) {
        if (count <= 0) return 1;
        int fit = Math.max(1, Math.min(count, (width + gap) / Math.max(1, widest + gap)));
        int rows = (count + fit - 1) / fit;
        return (count + rows - 1) / rows;
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int free = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        int widest = 0;
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).measure(free, free);
            widest = Math.max(widest, getChildAt(i).getMeasuredWidth());
        }
        columns = columnsFor(getChildCount(), widest, width, gap);
        int cell = MeasureSpec.makeMeasureSpec((width - gap * (columns - 1)) / columns,
                MeasureSpec.EXACTLY);
        int height = 0;
        for (int start = 0; start < getChildCount(); start += columns) {
            int end = Math.min(getChildCount(), start + columns);
            int tallest = 0;
            for (int i = start; i < end; i++) {
                getChildAt(i).measure(cell, free);
                tallest = Math.max(tallest, getChildAt(i).getMeasuredHeight());
            }
            for (int i = start; i < end; i++) {
                getChildAt(i).measure(cell, MeasureSpec.makeMeasureSpec(tallest, MeasureSpec.EXACTLY));
            }
            height += tallest + (start == 0 ? 0 : gap);
        }
        setMeasuredDimension(width, height);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int y = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            int x = i % columns * (child.getMeasuredWidth() + gap);
            child.layout(x, y, x + child.getMeasuredWidth(), y + child.getMeasuredHeight());
            if (i % columns == columns - 1) y += child.getMeasuredHeight() + gap;
        }
    }
}
