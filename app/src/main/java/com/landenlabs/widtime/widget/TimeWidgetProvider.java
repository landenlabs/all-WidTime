// ----------------------------------------------------------------------
// Copyright (c) 2026 LanDen Labs - Dennis Lang
// https://landenlabs.com
// ----------------------------------------------------------------------

package com.landenlabs.widtime.widget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

import com.landenlabs.widtime.R;
import com.landenlabs.widtime.alerts.ChargeAlerts;
import com.landenlabs.widtime.model.CityEntry;
import com.landenlabs.widtime.ui.ActionOverlayActivity;
import com.landenlabs.widtime.util.BatteryStatus;
import com.landenlabs.widtime.util.BatteryTemp;
import com.landenlabs.widtime.util.ChargeLogic;
import com.landenlabs.widtime.util.ChargingInfo;
import com.landenlabs.widtime.util.DischargeEstimator;
import com.landenlabs.widtime.util.WidgetMode;
import com.landenlabs.widtime.util.WidgetPrefs;
import com.landenlabs.widtime.watch.WatchBattery;

import java.util.List;
import java.util.Locale;

public class TimeWidgetProvider extends AppWidgetProvider {

    private static final String ACTION_TICK = "com.landenlabs.widtime.ACTION_TICK";
    private static final long TICK_INTERVAL_MILLIS = 60_000L;
    /** widget_time.xml: the top battery bar's height (BatteryBarStyle) and the content padding. */
    private static final float BATTERY_BAR_DP = 6f;
    private static final float CONTENT_PADDING_DP = 4f;

    /** Resized: the charging text is fitted to the new height. */
    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager appWidgetManager, int widgetId,
                                          Bundle newOptions) {
        updateAppWidget(context, appWidgetManager, widgetId);
    }

    /**
     * The widget's current height in dp, or 0 if the launcher hasn't reported it. Launchers
     * report MAX_HEIGHT as the portrait height and MIN_HEIGHT as the landscape height.
     */
    private static float widgetHeightDp(Context context, int widgetId) {
        Bundle options = AppWidgetManager.getInstance(context).getAppWidgetOptions(widgetId);
        if (options == null) {
            return 0f;
        }
        boolean portrait = context.getResources().getConfiguration().orientation
                != Configuration.ORIENTATION_LANDSCAPE;
        return options.getInt(portrait ? AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT
                : AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0);
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int widgetId : appWidgetIds) {
            updateAppWidget(context, appWidgetManager, widgetId);
        }
        scheduleTick(context);
        ChargeAlerts.syncService(context);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_TICK.equals(intent.getAction())) {
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            int[] ids = manager.getAppWidgetIds(new ComponentName(context, TimeWidgetProvider.class));
            if (ids.length == 0) {
                cancelTick(context);
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // Inline rows: a full update carries the new times (see updateAppWidget).
                for (int id : ids) {
                    updateAppWidget(context, manager, id);
                }
            } else {
                manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_list);
                refreshAll(context);
            }
        }
    }

    @Override
    public void onEnabled(Context context) {
        scheduleTick(context);
    }

    @Override
    public void onDisabled(Context context) {
        cancelTick(context);
        ChargeAlerts.syncService(context); // No widgets left: stops the charger monitor.
    }

    @Override
    public void onDeleted(Context context, int[] appWidgetIds) {
        for (int widgetId : appWidgetIds) {
            WidgetPrefs.delete(context, widgetId);
        }
        // The deleted widget may have been the only one with alerts or speech on.
        ChargeAlerts.syncService(context);
    }

    public static void updateAppWidget(Context context, AppWidgetManager appWidgetManager, int widgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_time);

        views.setInt(R.id.widget_root, "setBackgroundColor", WidgetPrefs.getBackgroundColor(context, widgetId));
        applyDynamicState(context, views, widgetId, BatteryStatus.refresh(context), ChargingInfo.read(context),
                ChargeAlerts.isAlarmActive(context, widgetId));

        boolean inlineRows = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S;
        if (inlineRows) {
            // Rows travel inside this update. With the older service adapter, Android 15+
            // converts the list in the background, and a list refresh right after an update can
            // re-send the widget's previous views over the new ones (the widget then showed old
            // settings for up to a few minutes).
            RemoteViews.RemoteCollectionItems.Builder rows = new RemoteViews.RemoteCollectionItems.Builder()
                    .setViewTypeCount(1)
                    .setHasStableIds(false);
            List<CityEntry> cities = WidgetPrefs.getVisibleCities(context, widgetId);
            for (int i = 0; i < cities.size(); i++) {
                rows.addItem(i, CityRemoteViewsFactory.buildRow(context, cities.get(i)));
            }
            views.setRemoteAdapter(R.id.widget_list, rows.build());
        } else {
            Intent serviceIntent = new Intent(context, CityRemoteViewsService.class);
            serviceIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
            serviceIntent.setData(Uri.parse("widtime://widget/" + widgetId));
            views.setRemoteAdapter(R.id.widget_list, serviceIntent);
        }
        views.setEmptyView(R.id.widget_list, R.id.widget_empty_view);

        // Any tap (cities, battery bars, charging text) opens the shortcut popup: this widget's
        // settings plus the device's battery screens. The alarm panel and bell keep their own.
        PendingIntent actionsIntent = ActionOverlayActivity.pendingIntent(context, widgetId);
        views.setOnClickPendingIntent(R.id.widget_root, actionsIntent);
        views.setOnClickPendingIntent(R.id.widget_empty_view, actionsIntent);
        views.setPendingIntentTemplate(R.id.widget_list, actionsIntent);
        views.setOnClickPendingIntent(R.id.alarm_panel, ChargeAlerts.alarmActivityIntent(context));
        views.setOnClickPendingIntent(R.id.charging_bell, ChargeAlerts.toggleMuteIntent(context));

        appWidgetManager.updateAppWidget(widgetId, views);
        if (!inlineRows) {
            appWidgetManager.notifyAppWidgetViewDataChanged(widgetId, R.id.widget_list);
        }
    }

    /**
     * Partially updates every widget's battery bars and its cities / charging / alarm panel.
     * The city list's contents are refreshed separately via notifyAppWidgetViewDataChanged.
     */
    public static void refreshAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] widgetIds = manager.getAppWidgetIds(new ComponentName(context, TimeWidgetProvider.class));
        if (widgetIds.length == 0) {
            return;
        }
        BatteryStatus status = BatteryStatus.refresh(context);
        ChargingInfo charging = ChargingInfo.read(context);
        boolean alarm = ChargeAlerts.isAlarmActive(context);
        for (int widgetId : widgetIds) {
            RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_time);
            // Only widgets with charging alerts on show the unplug alarm panel.
            boolean widgetAlarm = alarm && ChargeAlerts.isEnabled(context, widgetId);
            applyDynamicState(context, views, widgetId, status, charging, widgetAlarm);
            manager.partiallyUpdateAppWidget(widgetId, views);
        }
    }

    private static void applyDynamicState(Context context, RemoteViews views, int widgetId,
                                          BatteryStatus status, ChargingInfo charging, boolean alarm) {
        List<CityEntry> visible = WidgetPrefs.getVisibleCities(context, widgetId);

        // While charging (if the widget shows charging info) the charging panel replaces the
        // cities or the big bars, in every layout. At 100% the charge is done: back to the normal
        // look (the top battery bar stays while plugged). The unplug alarm wins over both.
        boolean showCharging = !alarm && charging.plugged && !ChargeLogic.isFull(charging.levelPercent)
                && WidgetPrefs.getShowChargingInfo(context, widgetId);

        // Big-bar mode replaces the whole widget unless the alarm or charging panel is up.
        WidgetMode.BigBars big = alarm || showCharging ? WidgetMode.BigBars.NONE : WidgetMode.bigBars(visible.size(),
                WidgetPrefs.getShowBatteryBar(context, widgetId),
                WidgetPrefs.getShowTimeLeftBar(context, widgetId),
                WidgetPrefs.getShowTempBar(context, widgetId),
                status.levelPercent, status.temperatureC);
        boolean bigMode = big != WidgetMode.BigBars.NONE;
        views.setViewVisibility(R.id.big_battery_panel, bigMode ? View.VISIBLE : View.GONE);
        views.setViewVisibility(R.id.widget_content, bigMode ? View.GONE : View.VISIBLE);
        if (bigMode) {
            views.setViewVisibility(R.id.big_battery_row, big.showBattery() ? View.VISIBLE : View.GONE);
            views.setViewVisibility(R.id.big_temp_row, big.showTemperature() ? View.VISIBLE : View.GONE);
            if (big.showBattery()) {
                applyBigBatteryBar(context, views, status.levelPercent, charging.plugged);
            }
            if (big.showTemperature()) {
                applyBigTempBar(context, views, status.temperatureC);
            }
            return;
        }

        applyBatteryBars(context, views, widgetId, status, charging.plugged);

        views.setViewVisibility(R.id.alarm_panel, alarm ? View.VISIBLE : View.GONE);
        views.setViewVisibility(R.id.charging_panel, showCharging ? View.VISIBLE : View.GONE);
        views.setViewVisibility(R.id.city_area, alarm || showCharging ? View.GONE : View.VISIBLE);

        // The charging and alarm panels take the first visible city's style.
        CityEntry style = visible.isEmpty() ? WidgetPrefs.defaultStyle(context, widgetId) : visible.get(0);
        int color = style.textColor;
        float size = style.textSizeSp;
        applyWatchStatus(context, views, widgetId, color, size);
        if (showCharging) {
            views.setTextViewText(R.id.charging_headline, context.getString(
                    charging.full ? R.string.charged_headline : R.string.charging_headline,
                    Math.max(charging.levelPercent, 0)));
            views.setTextViewText(R.id.charging_detail, chargingDetail(charging));
            boolean usb = charging.usbData != null;
            // Shrink all lines together when they don't fit the widget's height (large text
            // sizes or the system font scale). The top battery bar is always shown while plugged.
            float fit = WidgetMode.fitScale(
                    widgetHeightDp(context, widgetId) - BATTERY_BAR_DP - 2 * CONTENT_PADDING_DP,
                    context.getResources().getConfiguration().fontScale,
                    size, size * 0.8f, usb ? size * 0.8f : 0f);
            styleText(views, R.id.charging_headline, color, size * fit);
            styleText(views, R.id.charging_detail, color, size * 0.8f * fit);
            views.setViewVisibility(R.id.charging_usb, usb ? View.VISIBLE : View.GONE);
            if (usb) {
                views.setTextViewText(R.id.charging_usb, charging.usbData);
                styleText(views, R.id.charging_usb, color, size * 0.8f * fit);
            }
            applyBell(context, views, widgetId, color, size);
        }
        if (alarm) {
            views.setTextViewTextSize(R.id.alarm_headline, TypedValue.COMPLEX_UNIT_SP, size);
            styleText(views, R.id.alarm_detail, color, size * 0.8f);
        }
    }

    /** "⌚ 45% ⚡ Charging" under the clocks, while the watch's last reading is recent. */
    private static void applyWatchStatus(Context context, RemoteViews views, int widgetId,
                                         int color, float textSizeSp) {
        WatchBattery.State watch = WatchBattery.get(context);
        boolean show = WidgetPrefs.getShowWatchBattery(context, widgetId) && watch.isFresh();
        views.setViewVisibility(R.id.watch_status, show ? View.VISIBLE : View.GONE);
        if (!show) {
            return;
        }
        int text = watch.full ? R.string.watch_widget_full
                : watch.charging ? R.string.watch_widget_charging : R.string.watch_widget_battery;
        views.setTextViewText(R.id.watch_status, context.getString(text, watch.level));
        styleText(views, R.id.watch_status, color, textSizeSp * 0.8f);
    }

    /** e.g. "Fast · AC · 1.85 A"; parts the device doesn't report are left out. */
    private static String chargingDetail(ChargingInfo info) {
        StringBuilder sb = new StringBuilder();
        if (info.speed != null) {
            sb.append(info.speed.label);
        }
        if (info.source != null) {
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append(info.source);
        }
        if (!Double.isNaN(info.currentMilliAmps)) {
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append(String.format(Locale.getDefault(), "%.2f A", info.currentMilliAmps / 1000.0));
        }
        return sb.toString();
    }

    private static void styleText(RemoteViews views, int viewId, int color, float sizeSp) {
        views.setTextColor(viewId, color);
        views.setTextViewTextSize(viewId, TypedValue.COMPLEX_UNIT_SP, sizeSp);
    }

    /** Bell on the charging panel's right edge: mutes pings, speech + unplug alarm for this charge only. */
    private static void applyBell(Context context, RemoteViews views, int widgetId, int color,
                                  float textSizeSp) {
        if (!ChargeAlerts.hasChargingSounds(context, widgetId)) {
            views.setViewVisibility(R.id.charging_bell, View.GONE);
            return;
        }
        boolean muted = ChargeAlerts.isSessionMuted(context);
        views.setViewVisibility(R.id.charging_bell, View.VISIBLE);
        views.setImageViewResource(R.id.charging_bell, muted ? R.drawable.ic_bell_off : R.drawable.ic_bell);
        views.setInt(R.id.charging_bell, "setColorFilter", color);
        views.setInt(R.id.charging_bell, "setImageAlpha", muted ? 0x99 : 0xFF);
        views.setContentDescription(R.id.charging_bell,
                context.getString(muted ? R.string.bell_off_desc : R.string.bell_on_desc));
        if (Build.VERSION.SDK_INT >= 31) {
            // Scale with the text (two lines of it), but keep a usable touch target.
            float sideSp = Math.max(textSizeSp * 2f, 24f);
            views.setViewLayoutWidth(R.id.charging_bell, sideSp, TypedValue.COMPLEX_UNIT_SP);
            views.setViewLayoutHeight(R.id.charging_bell, sideSp, TypedValue.COMPLEX_UNIT_SP);
        }
    }

    /** The top (battery level) bar is always shown while charging, whatever the widget setting. */
    private static void applyBatteryBars(Context context, RemoteViews views, int widgetId,
                                         BatteryStatus status, boolean plugged) {
        boolean showBattery = (plugged || WidgetPrefs.getShowBatteryBar(context, widgetId))
                && status.levelPercent >= 0;
        views.setViewVisibility(R.id.battery_bar, showBattery ? View.VISIBLE : View.GONE);
        if (showBattery) {
            setBar(views, R.id.battery_bar, status.levelPercent);
        }

        boolean showTimeLeft = WidgetPrefs.getShowTimeLeftBar(context, widgetId);
        views.setViewVisibility(R.id.time_left_bar, showTimeLeft ? View.VISIBLE : View.GONE);
        if (showTimeLeft) {
            // Unknown estimate: show an empty track rather than a misleading value.
            double percent = Double.isNaN(status.hoursLeft)
                    ? 0 : DischargeEstimator.percentOfFullScale(status.hoursLeft);
            setBar(views, R.id.time_left_bar, percent);
        }

        // Unknown temperature: hide the bar (unlike time left, it never fills in later).
        boolean showTemp = WidgetPrefs.getShowTempBar(context, widgetId) && !Double.isNaN(status.temperatureC);
        views.setViewVisibility(R.id.temp_bar, showTemp ? View.VISIBLE : View.GONE);
        if (showTemp) {
            setBar(views, R.id.temp_bar, BatteryTemp.percentOfScale(status.temperatureC),
                    BatteryTemp.colorFor(status.temperatureC));
            views.setContentDescription(R.id.temp_bar, context.getString(R.string.big_temp_desc,
                    formatTemp(status.temperatureC)));
        }
    }

    /** The big level bar: level fill and centered percent; brighter fill and a bolt while plugged. */
    private static void applyBigBatteryBar(Context context, RemoteViews views, int levelPercent,
                                           boolean plugged) {
        int color = DischargeEstimator.colorForPercent(levelPercent);
        if (plugged) {
            color = WidgetMode.blendTowardWhite(color, WidgetMode.CHARGING_WHITEN);
        }
        views.setInt(R.id.big_battery_bar, "setImageLevel", levelPercent * 100);
        views.setInt(R.id.big_battery_bar, "setColorFilter", color);
        views.setTextViewText(R.id.big_battery_text, context.getString(
                plugged ? R.string.big_battery_text_charging : R.string.big_battery_text, levelPercent));
        views.setContentDescription(R.id.big_battery_text, context.getString(
                plugged ? R.string.big_battery_desc_charging : R.string.big_battery_desc, levelPercent));
    }

    /** The temperature big bar: fill from 20 °C (empty) to 60 °C (full), temperature centered. */
    private static void applyBigTempBar(Context context, RemoteViews views, double celsius) {
        setBar(views, R.id.big_temp_bar, BatteryTemp.percentOfScale(celsius), BatteryTemp.colorFor(celsius));
        String text = formatTemp(celsius);
        views.setTextViewText(R.id.big_temp_text, text);
        views.setContentDescription(R.id.big_temp_text, context.getString(R.string.big_temp_desc, text));
    }

    private static String formatTemp(double celsius) {
        return BatteryTemp.format(celsius, BatteryTemp.usesFahrenheit(Locale.getDefault()));
    }

    private static void setBar(RemoteViews views, int viewId, double percent) {
        setBar(views, viewId, percent, DischargeEstimator.colorForPercent(percent));
    }

    private static void setBar(RemoteViews views, int viewId, double percent, int color) {
        views.setInt(viewId, "setImageLevel", (int) Math.round(percent * 100));
        views.setInt(viewId, "setColorFilter", color);
    }

    private static void scheduleTick(Context context) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return;
        }
        alarmManager.setRepeating(
                AlarmManager.RTC,
                System.currentTimeMillis(),
                TICK_INTERVAL_MILLIS,
                tickPendingIntent(context));
    }

    private static void cancelTick(Context context) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) {
            alarmManager.cancel(tickPendingIntent(context));
        }
    }

    private static PendingIntent tickPendingIntent(Context context) {
        Intent intent = new Intent(context, TimeWidgetProvider.class);
        intent.setAction(ACTION_TICK);
        return PendingIntent.getBroadcast(
                context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
