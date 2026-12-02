// ----------------------------------------------------------------------
// Copyright (c) 2026 LanDen Labs - Dennis Lang
// https://landenlabs.com
// ----------------------------------------------------------------------

package com.landenlabs.widtime.alerts;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.landenlabs.widtime.R;
import com.landenlabs.widtime.ui.LauncherActivity;

/**
 * Charging sounds played by the system as notification sounds, not by this app.
 *
 * <p>Android 17 (audio hardening) mutes audio from a background app unless its foreground
 * service was started while the app was on screen. The charger monitor is restarted from boot and
 * app updates, so it usually wasn't, and the unplug alarm, pings and low battery beep it played
 * itself were silent. A notification's sound is played by the system, so each sound here is a
 * short notification on its own channel that the system removes again once the sound is done.
 * Each channel's sound, volume rules and Do Not Disturb behavior are then the system's, and the
 * user can change them in the app's notification settings.
 *
 * <p>Every method returns false when notifications are off (permission, app or channel), so
 * {@link SoundPlayer} can fall back to playing the sound itself.
 */
final class SystemSound {

    private static final String CHANNEL_ALARM_SOUND = "alarm_sound";
    private static final String CHANNEL_PING = "charging_ping";
    private static final String CHANNEL_LOW_BATTERY = "low_battery_sound";

    private static final int NOTIFICATION_ALARM_SOUND = 42;
    private static final int NOTIFICATION_PING = 43;
    private static final int NOTIFICATION_LOW_BATTERY = 44;

    /** How long a ping / beep notification stays: just past its sound. */
    private static final long SHORT_SOUND_MILLIS = 2_000L;
    /** Off / on pairs in ms: three 400 ms buzzes (vibrate mode). */
    private static final long[] LOW_BATTERY_VIBRATE_PATTERN = {0, 400, 200, 400, 200, 400};

    private SystemSound() {
    }

    /**
     * The user's alarm sound, repeated (insistent) for {@code millis} on the alarm stream. The
     * system cancels the notification, and so its sound, when the time is up.
     */
    static boolean playAlarm(Context context, long millis) {
        if (!ready(context, CHANNEL_ALARM_SOUND)) {
            return false;
        }
        Notification notification = builder(context, CHANNEL_ALARM_SOUND, R.string.alarm_title, R.string.alarm_text,
                ChargeAlerts.alarmActivityIntent(context))
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setTimeoutAfter(millis)
                .build();
        notification.flags |= Notification.FLAG_INSISTENT; // Loop the sound until cancelled.
        return post(context, NOTIFICATION_ALARM_SOUND, notification);
    }

    static void stopAlarm(Context context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ALARM_SOUND);
    }

    static boolean playPing(Context context) {
        if (!ready(context, CHANNEL_PING)) {
            return false;
        }
        return post(context, NOTIFICATION_PING, builder(context, CHANNEL_PING,
                R.string.ping_title, R.string.ping_text, LauncherActivity.fromMonitorIntent(context))
                .setTimeoutAfter(SHORT_SOUND_MILLIS)
                .build());
    }

    /** Low beeps, or the buzz pattern on vibrate, or nothing on silent: the system's ringer rules. */
    static boolean playLowBattery(Context context) {
        if (!ready(context, CHANNEL_LOW_BATTERY)) {
            return false;
        }
        return post(context, NOTIFICATION_LOW_BATTERY, builder(context, CHANNEL_LOW_BATTERY,
                R.string.low_battery_title, R.string.low_battery_text, LauncherActivity.fromMonitorIntent(context))
                .setTimeoutAfter(SHORT_SOUND_MILLIS)
                .build());
    }

    /** Creates the channels, so they are in the notification settings once a sound is turned on. */
    static void createChannels(Context context) {
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        if (nm == null) {
            return;
        }
        if (nm.getNotificationChannel(CHANNEL_ALARM_SOUND) == null) {
            NotificationChannel alarm = new NotificationChannel(CHANNEL_ALARM_SOUND,
                    context.getString(R.string.channel_alarm_sound), NotificationManager.IMPORTANCE_DEFAULT);
            alarm.setDescription(context.getString(R.string.channel_alarm_sound_desc));
            alarm.setSound(Settings.System.DEFAULT_ALARM_ALERT_URI, attributes(AudioAttributes.USAGE_ALARM));
            alarm.enableVibration(false);
            alarm.setShowBadge(false);
            nm.createNotificationChannel(alarm);
        }
        if (nm.getNotificationChannel(CHANNEL_PING) == null) {
            NotificationChannel ping = new NotificationChannel(CHANNEL_PING,
                    context.getString(R.string.channel_ping), NotificationManager.IMPORTANCE_DEFAULT);
            ping.setDescription(context.getString(R.string.channel_ping_desc));
            ping.setSound(raw(context, "charge_ping"), attributes(AudioAttributes.USAGE_NOTIFICATION));
            ping.enableVibration(false);
            ping.setShowBadge(false);
            nm.createNotificationChannel(ping);
        }
        if (nm.getNotificationChannel(CHANNEL_LOW_BATTERY) == null) {
            NotificationChannel low = new NotificationChannel(CHANNEL_LOW_BATTERY,
                    context.getString(R.string.channel_low_battery), NotificationManager.IMPORTANCE_DEFAULT);
            low.setDescription(context.getString(R.string.channel_low_battery_desc));
            low.setSound(raw(context, "low_battery"), attributes(AudioAttributes.USAGE_NOTIFICATION));
            low.enableVibration(true);
            low.setVibrationPattern(LOW_BATTERY_VIBRATE_PATTERN);
            low.setShowBadge(false);
            nm.createNotificationChannel(low);
        }
    }

    /** Notifications allowed and this channel not turned off by the user. */
    private static boolean ready(Context context, String channelId) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            return false;
        }
        createChannels(context);
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        NotificationChannel channel = nm != null ? nm.getNotificationChannel(channelId) : null;
        return channel != null && channel.getImportance() >= NotificationManager.IMPORTANCE_DEFAULT;
    }

    private static NotificationCompat.Builder builder(Context context, String channelId, int title, int text,
            PendingIntent open) {
        return new NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
                .setContentTitle(context.getString(title))
                .setContentText(context.getString(text))
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setContentIntent(open)
                .setAutoCancel(true);
    }

    private static boolean post(Context context, int id, Notification notification) {
        try {
            // Re-posting an id that is still showing replaces it and sounds again.
            NotificationManagerCompat.from(context).cancel(id);
            NotificationManagerCompat.from(context).notify(id, notification);
            return true;
        } catch (SecurityException e) {
            return false;
        }
    }

    /** By name, not resource id: a channel keeps its sound URI across app updates. */
    private static Uri raw(Context context, String name) {
        return Uri.parse(ContentResolver.SCHEME_ANDROID_RESOURCE + "://" + context.getPackageName() + "/raw/" + name);
    }

    private static AudioAttributes attributes(int usage) {
        return new AudioAttributes.Builder()
                .setUsage(usage)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
    }
}
