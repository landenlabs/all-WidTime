// ----------------------------------------------------------------------
// Copyright (c) 2026 LanDen Labs - Dennis Lang
// https://landenlabs.com
// ----------------------------------------------------------------------

package com.landenlabs.widtime.widget;

import android.content.Context;
import android.content.Intent;
import android.util.TypedValue;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import com.landenlabs.widtime.R;
import com.landenlabs.widtime.model.CityEntry;
import com.landenlabs.widtime.util.DateTimePatterns;
import com.landenlabs.widtime.util.WidgetPrefs;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CityRemoteViewsFactory implements RemoteViewsService.RemoteViewsFactory {

    private final Context context;
    private final int widgetId;
    private final List<CityEntry> entries = new ArrayList<>();

    CityRemoteViewsFactory(Context context, int widgetId) {
        this.context = context;
        this.widgetId = widgetId;
    }

    @Override
    public void onCreate() {
        loadData();
    }

    @Override
    public void onDataSetChanged() {
        loadData();
    }

    private void loadData() {
        entries.clear();
        entries.addAll(WidgetPrefs.getVisibleCities(context, widgetId));
    }

    @Override
    public void onDestroy() {
        entries.clear();
    }

    @Override
    public int getCount() {
        return entries.size();
    }

    @Override
    public RemoteViews getViewAt(int position) {
        if (position < 0 || position >= entries.size()) {
            return new RemoteViews(context.getPackageName(), R.layout.widget_time_item);
        }
        return buildRow(context, entries.get(position));
    }

    /** One city row; also used inline (RemoteCollectionItems) by TimeWidgetProvider on API 31+. */
    static RemoteViews buildRow(Context context, CityEntry entry) {
        RemoteViews row = new RemoteViews(context.getPackageName(), R.layout.widget_time_item);
        row.setTextViewText(R.id.item_city_label, entry.label);
        row.setTextColor(R.id.item_city_label, entry.textColor);
        row.setTextViewTextSize(R.id.item_city_label, TypedValue.COMPLEX_UNIT_SP, entry.textSizeSp);

        row.setTextViewText(R.id.item_city_time, formatTime(context, entry));
        row.setTextColor(R.id.item_city_time, entry.textColor);
        row.setTextViewTextSize(R.id.item_city_time, TypedValue.COMPLEX_UNIT_SP, entry.textSizeSp);

        row.setOnClickFillInIntent(R.id.item_root, new Intent());
        return row;
    }

    private static String formatTime(Context context, CityEntry entry) {
        try {
            ZoneId zoneId = ZoneId.of(entry.zoneId);
            ZonedDateTime now = ZonedDateTime.now(zoneId);
            return DateTimePatterns.format(now, entry.pattern, Locale.getDefault());
        } catch (DateTimeException | IllegalArgumentException e) {
            return context.getString(R.string.format_error);
        }
    }

    @Override
    public RemoteViews getLoadingView() {
        return null;
    }

    @Override
    public int getViewTypeCount() {
        return 1;
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public boolean hasStableIds() {
        return false;
    }
}
