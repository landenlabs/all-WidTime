// ----------------------------------------------------------------------
// Copyright (c) 2026 LanDen Labs - Dennis Lang
// https://landenlabs.com
// ----------------------------------------------------------------------

package com.landenlabs.widtime.ui;

import android.app.Activity;
import android.content.SharedPreferences;
import android.view.View;

import androidx.core.view.ViewCompat;

import com.landenlabs.widtime.R;

/**
 * Makes a settings section collapsible: tapping its header shows or hides its body and turns the
 * chevron. While collapsed, the header's summary strip (filled by {@link SectionSummary}) hints at
 * the hidden settings. Whether each section is open is remembered across visits (for all widgets).
 */
final class CollapsibleSection {

    private static final String PREFS = "settings_ui";

    private CollapsibleSection() {
    }

    static void bind(Activity activity, int headerId, int bodyId, int chevronId, int summaryId,
                     String key, boolean expandedByDefault) {
        SharedPreferences prefs = activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE);
        View header = activity.findViewById(headerId);
        View body = activity.findViewById(bodyId);
        View chevron = activity.findViewById(chevronId);
        View summary = activity.findViewById(summaryId);
        String prefKey = "expanded_" + key;

        apply(activity, header, body, chevron, summary, prefs.getBoolean(prefKey, expandedByDefault));
        header.setOnClickListener(v -> {
            boolean expanded = body.getVisibility() != View.VISIBLE;
            prefs.edit().putBoolean(prefKey, expanded).apply();
            apply(activity, header, body, chevron, summary, expanded);
        });
    }

    private static void apply(Activity activity, View header, View body, View chevron, View summary,
                              boolean expanded) {
        body.setVisibility(expanded ? View.VISIBLE : View.GONE);
        summary.setVisibility(expanded ? View.GONE : View.VISIBLE);
        chevron.setRotation(expanded ? 180f : 0f);
        ViewCompat.setStateDescription(header, activity.getString(expanded ? R.string.expanded : R.string.collapsed));
    }
}
