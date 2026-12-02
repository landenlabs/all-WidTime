// ----------------------------------------------------------------------
// Copyright (c) 2026 LanDen Labs - Dennis Lang
// https://landenlabs.com
// ----------------------------------------------------------------------

package com.landenlabs.widtime.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;

import com.google.android.material.color.MaterialColors;
import com.landenlabs.widtime.R;

/**
 * Fills a section header's summary strip (shown while the section is collapsed) with small icons,
 * short values and color dots that hint at the section's current settings. Each icon carries the
 * setting's label as its content description, so TalkBack reads the summary with the header.
 */
final class SectionSummary {

    private static final int ICON_DP = 18;
    private static final int DOT_DP = 16;
    private static final int GAP_DP = 8;
    private static final int ICON_TEXT_GAP_DP = 2;

    private final LinearLayout row;
    private final Context context;
    private final int color;

    private SectionSummary(LinearLayout row) {
        this.row = row;
        this.context = row.getContext();
        this.color = MaterialColors.getColor(row, com.google.android.material.R.attr.colorOnSurfaceVariant);
        row.removeAllViews();
    }

    static SectionSummary begin(LinearLayout row) {
        return new SectionSummary(row);
    }

    /** An icon only, e.g. "time left bar is on". */
    SectionSummary icon(@DrawableRes int icon, @StringRes int description) {
        return iconText(icon, context.getString(description), null);
    }

    /** An icon followed by a short value, e.g. speech icon + "10%". */
    SectionSummary iconText(@DrawableRes int icon, CharSequence description, CharSequence text) {
        ImageView image = new ImageView(context);
        image.setImageResource(icon);
        image.setImageTintList(ColorStateList.valueOf(color));
        image.setContentDescription(description);
        int size = dp(ICON_DP);
        add(image, new LinearLayout.LayoutParams(size, size), true);
        if (text != null) {
            addText(text, false);
        }
        return this;
    }

    SectionSummary text(CharSequence text) {
        addText(text, true);
        return this;
    }

    /** A filled circle in {@code rgb} (alpha ignored), outlined so dark colors show on dark themes. */
    SectionSummary colorDot(int rgb, CharSequence description) {
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(0xFF000000 | rgb);
        dot.setStroke(Math.max(1, dp(1)), color);
        View view = new View(context);
        view.setBackground(dot);
        view.setContentDescription(description);
        int size = dp(DOT_DP);
        add(view, new LinearLayout.LayoutParams(size, size), true);
        return this;
    }

    /** Finishes the strip; with nothing enabled it says "Off". */
    void done() {
        if (row.getChildCount() == 0) {
            addText(context.getString(R.string.summary_off), true);
        }
    }

    private void addText(CharSequence text, boolean newItem) {
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextColor(color);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        view.setSingleLine(true);
        add(view, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT), newItem);
    }

    private void add(View view, LinearLayout.LayoutParams params, boolean newItem) {
        if (row.getChildCount() > 0) {
            params.setMarginStart(dp(newItem ? GAP_DP : ICON_TEXT_GAP_DP));
        }
        row.addView(view, params);
    }

    private int dp(int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }
}
