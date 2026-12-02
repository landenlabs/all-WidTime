// ----------------------------------------------------------------------
// Copyright (c) 2026 LanDen Labs - Dennis Lang
// https://landenlabs.com
// ----------------------------------------------------------------------

package com.landenlabs.widtime.ui;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.landenlabs.widtime.R;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Shortcut popup shown over the widget when it is tapped. It shows this widget's settings, the
 * device's Date &amp; time screen, the battery screens this device actually has, and a close
 * button. It is a translucent activity, not a widget state: picking a shortcut, tapping outside, Back or Home finishes it (noHistory), so
 * the widget itself never changes and there is nothing to restore when the user comes back.
 *
 * <p>The launcher puts the tapped view's screen rectangle in the intent (getSourceBounds), which
 * is used to place the popup over the widget. Without it the popup is centered.
 */
public class ActionOverlayActivity extends AppCompatActivity {

    private static final int BUTTON_WIDTH_DP = 64;
    private static final int EDGE_MARGIN_DP = 8;

    /** Samsung Device Care battery page (One UI 3+, then older). Not public; checked at runtime. */
    private static final ComponentName[] SAMSUNG_BATTERY = {
            new ComponentName("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"),
            new ComponentName("com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity"),
    };

    private int widgetId = AppWidgetManager.INVALID_APPWIDGET_ID;
    private View root;
    private LinearLayout card;

    /**
     * Tap action for the whole widget and, as the list template, for each city row. Mutable so
     * the launcher can fill in the tapped view's bounds; the component is explicit and the
     * activity is not exported, so nothing else can be redirected through it.
     */
    public static PendingIntent pendingIntent(Context context, int widgetId) {
        Intent intent = new Intent(context, ActionOverlayActivity.class)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                .setData(Uri.parse("widtime://actions/" + widgetId));
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            flags |= PendingIntent.FLAG_MUTABLE;
        }
        return PendingIntent.getActivity(context, widgetId, intent, flags);
    }

    /** One shortcut button. */
    private static final class Action {
        final @DrawableRes int icon;
        final @StringRes int label;
        final Runnable run;

        Action(int icon, int label, Runnable run) {
            this.icon = icon;
            this.label = label;
            this.run = run;
        }
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        widgetId = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        setContentView(R.layout.activity_action_overlay);
        root = findViewById(R.id.overlay_root);
        card = findViewById(R.id.overlay_card);

        root.setOnClickListener(v -> finish());   // Tap outside the popup.
        card.setOnClickListener(v -> { });        // Don't let taps between buttons close it.

        addButtons(buildActions());
        Rect bounds = getIntent().getSourceBounds();
        if (bounds != null) {   // Cover the tapped widget's width, within the screen.
            int screen = getResources().getDisplayMetrics().widthPixels - 2 * dp(EDGE_MARGIN_DP);
            card.setMinimumWidth(Math.min(bounds.width(), screen));
        }
        root.post(this::placeCard);
    }

    private List<Action> buildActions() {
        List<Action> actions = new ArrayList<>();
        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            actions.add(new Action(R.drawable.ic_settings, R.string.action_settings, this::openWidgetSettings));
        }

        // System screens: each is offered only if it resolves to an exported activity, and a
        // screen reachable from two intents (e.g. Samsung maps "battery usage" to Device Care)
        // is shown once.
        Set<String> seen = new HashSet<>();
        addSystem(actions, seen, R.drawable.ic_schedule, R.string.action_date_time,
                new Intent(Settings.ACTION_DATE_SETTINGS));
        addSystem(actions, seen, R.drawable.ic_battery_full, R.string.action_battery,
                new Intent(Intent.ACTION_POWER_USAGE_SUMMARY));
        addSystem(actions, seen, R.drawable.ic_battery_full, R.string.action_device_care,
                explicit(SAMSUNG_BATTERY[0]), explicit(SAMSUNG_BATTERY[1]));
        addSystem(actions, seen, R.drawable.ic_graphic_eq, R.string.action_battery_history,
                new Intent("com.android.settings.battery.action.POWER_USAGE_ADVANCED"),
                new Intent("com.google.android.settings.action.LAUNCH_POWER_USAGE_ADVANCED"));
        addSystem(actions, seen, R.drawable.ic_power, R.string.action_battery_saver,
                new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS));
        addSystem(actions, seen, R.drawable.ic_autorenew, R.string.action_adaptive_battery,
                new Intent("com.google.android.settings.fuelgauge.batterysaver.AdaptiveBatteryTrampoline"));
        addSystem(actions, seen, R.drawable.ic_battery_alert, R.string.action_battery_apps,
                new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));

        actions.add(new Action(R.drawable.ic_close, R.string.action_close, this::finish));
        return actions;
    }

    private static Intent explicit(ComponentName component) {
        return new Intent().setComponent(component);
    }

    /** Adds the first candidate that resolves to an exported, not-yet-shown activity. */
    private void addSystem(List<Action> actions, Set<String> seen, int icon, int label, Intent... candidates) {
        PackageManager pm = getPackageManager();
        for (Intent candidate : candidates) {
            ResolveInfo info = pm.resolveActivity(candidate, PackageManager.MATCH_DEFAULT_ONLY);
            if (info == null || info.activityInfo == null) {
                continue;
            }
            ActivityInfo ai = info.activityInfo;
            if (!ai.exported || !TextUtils.isEmpty(ai.permission) && pm.checkPermission(ai.permission, getPackageName())
                    != PackageManager.PERMISSION_GRANTED) {
                continue;
            }
            String key = ai.packageName + "/" + ai.name;
            if (!seen.add(key)) {
                return;   // Same screen as an earlier button.
            }
            actions.add(new Action(icon, label, () -> launch(candidate)));
            return;
        }
    }

    private void openWidgetSettings() {
        Intent intent = new Intent(this, WidgetConfigActivity.class)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                .setData(Uri.parse("widtime://configure/" + widgetId));
        launch(intent);
    }

    /** Starts the target in its own task and closes the popup, so Back from it lands on the home screen. */
    private void launch(Intent target) {
        try {
            startActivity(new Intent(target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.action_unavailable, Toast.LENGTH_SHORT).show();
        }
        finish();
    }

    private void addButtons(List<Action> actions) {
        int buttonWidth = dp(BUTTON_WIDTH_DP);
        int available = getResources().getDisplayMetrics().widthPixels - 2 * dp(EDGE_MARGIN_DP)
                - card.getPaddingLeft() - card.getPaddingRight();
        int maxCols = Math.max(1, Math.min(actions.size(), available / buttonWidth));
        int rows = (actions.size() + maxCols - 1) / maxCols;
        int cols = (actions.size() + rows - 1) / rows;   // Even rows: 7 buttons on 5 columns -> 4 + 3.

        LinearLayout row = null;
        for (int i = 0; i < actions.size(); i++) {
            if (i % cols == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_HORIZONTAL);
                card.addView(row, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            row.addView(makeButton(actions.get(i)), new LinearLayout.LayoutParams(
                    buttonWidth, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    private View makeButton(Action action) {
        LinearLayout button = new LinearLayout(this);
        button.setOrientation(LinearLayout.VERTICAL);
        button.setGravity(Gravity.CENTER_HORIZONTAL);
        button.setPadding(dp(2), dp(6), dp(2), dp(6));
        TypedValue ripple = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, ripple, true);
        button.setBackgroundResource(ripple.resourceId);
        button.setClickable(true);
        button.setFocusable(true);
        button.setContentDescription(getString(action.label));
        button.setOnClickListener(v -> action.run.run());

        ImageView icon = new ImageView(this);
        icon.setImageResource(action.icon);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        button.addView(icon, new LinearLayout.LayoutParams(dp(28), dp(28)));

        TextView label = new TextView(this);
        label.setText(action.label);
        label.setTextColor(0xFFFFFFFF);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        label.setGravity(Gravity.CENTER_HORIZONTAL);
        label.setMaxLines(1);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(2);
        button.addView(label, lp);
        return button;
    }

    /** Centers the popup on the tapped view (or the screen) and keeps it inside the system bars. */
    private void placeCard() {
        Rect bounds = getIntent().getSourceBounds();
        int margin = dp(EDGE_MARGIN_DP);
        Insets bars = Insets.NONE;
        WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(root);
        if (insets != null) {
            bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
        }
        int[] rootOnScreen = new int[2];
        root.getLocationOnScreen(rootOnScreen);

        float cx = root.getWidth() / 2f;
        float cy = root.getHeight() / 2f;
        if (bounds != null) {
            cx = bounds.exactCenterX() - rootOnScreen[0];
            cy = bounds.exactCenterY() - rootOnScreen[1];
        }
        float x = clamp(cx - card.getWidth() / 2f, bars.left + margin,
                root.getWidth() - bars.right - margin - card.getWidth());
        float y = clamp(cy - card.getHeight() / 2f, bars.top + margin,
                root.getHeight() - bars.bottom - margin - card.getHeight());
        card.setX(x);
        card.setY(y);
        card.setVisibility(View.VISIBLE);
    }

    private static float clamp(float value, float min, float max) {
        return max < min ? min : Math.max(min, Math.min(max, value));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
