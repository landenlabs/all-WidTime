<table border="0">
  <tr>
    <td>
      <!-- VERSION -->v6.12.04<br>
      <!-- DATE -->03-Dec-2026<br>
      Android (Java)<br>
      <a href="https://github.com/landenlabs/all-WidTime">Repo</a>
    </td>
    <td>
      <a href="https://landenlabs.com">
        <img src="screens/landenlabs_400.webp" width="300" alt="LanDen Labs">
      </a>
    </td>
  </tr>
</table>

# WidTime (all World Time)

An Android (Java) home screen **widget** that shows the current date and time for cities you
choose from around the world. Each widget has its own list of cities, colors, text size and
date/time format. Optional battery bars show the battery level and an estimate of the time
left, or, with no cities, the whole widget can be one large battery bar. While the phone is charging the widget shows charging details instead, and an alarm
sounds if the charger is unplugged.

**By [LanDen Labs](https://github.com/landenlabs) (2026)**

---

### Screenshots

<table>
  <tr>
    <td><b>World clocks</b><br><img src="screens/times.png" width="100%" alt="Widget showing Boston and Los Angeles times with the battery level bar"></td>
    <td><b>Charging</b><br><img src="screens/charging.png" width="100%" alt="Widget showing 83% charging, fast, AC, 1.10 A"></td>
    <td><b>Unplug alarm</b><br><img src="screens/alarm.png" width="100%" alt="Charger disconnected alarm in the widget and notification"></td>
  </tr>
  <tr>
    <td><b>Settings: cities and appearance</b><br><img src="screens/settings-1.png" width="100%" alt="Configure screen with cities, text color, text size and date/time format"></td>
    <td><b>Settings: preview and background</b><br><img src="screens/settings-2.png" width="100%" alt="Configure screen with preview, background color and opacity, battery bars"></td>
    <td><b>Settings: battery and charging</b><br><img src="screens/settings-3.png" width="100%" alt="Configure screen with battery bars, charging alarm option and Save"></td>
  </tr>
  <tr>
    <td><b>Battery only</b><br><img src="screens/batter-bar.png" width="100%" alt="Battery-only widget: a large bar at 77% with a lightning bolt while charging, above the normal charging widget"></td>
    <td></td>
    <td></td>
  </tr>
</table>

---

### Features

**World clocks**
- Add as many cities as you like from a bundled offline list of about 100 major cities and
  their time zones. Search by city or country.
- If your city isn't listed, enter a name and a UTC offset (for example `+05:30`, `-08:00` or `Z`).
- Set the date/time format with a `java.time.format.DateTimeFormatter` pattern, for example
  `EEE d MMM, HH:mm`. Lowercase `a` prints am/pm in lowercase and uppercase `A` prints AM/PM.
- A live preview in the configuration screen shows the result before you save.

**Appearance**
- Text color and background color (pick a preset swatch or enter a hex value), text size and
  background opacity, set per widget.
- The widget can be resized horizontally and vertically.

**Battery**
- Optional battery level bar along the top: green above 60%, yellow from 40% to 60%, red below 40%.
- Optional time-left bar along the bottom, where a full bar is 24 hours. Android has no public
  "time until empty" API, so the app measures how fast the level drops while unplugged. The
  bar fills in after the level has dropped a couple of percent.
- **Battery-only mode.** With no cities shown and only the level bar turned on (time-left bar off),
  the whole widget becomes one large battery bar: 80% of the widget's width and height, over a
  dark textured track, with the percent in large text across the middle. It stays up while
  charging, when the bar turns a brighter shade and shows ⚡. Charging pings, speech and the
  unplug alarm still work, and the alarm takes over the widget while it sounds.

**Charging pings and unplug alarm** (optional, off by default; turn on under **Charging**)
- While charging, the widget shows battery level, charge speed (slow, fast, super fast),
  power source (AC, USB, wireless, dock) and current, in place of the clocks.
- A short ping plays every 2 minutes (5 times), then every 5 minutes (5 times), then every
  10 minutes while the phone charges. Pings follow the notification volume.
- When the charger is unplugged, the alarm sound plays for 5 seconds every 5 minutes until
  you tap **Stop** (in the notification, the alarm screen or the widget) or plug the charger
  back in.
- A small foreground service watches the charger, because Android 8 and later deliver
  charger connect and disconnect events only to running apps. It restarts after a reboot.

**Low battery alert** (optional, off by default; under **Battery**)
- Sounds once when the battery drops below 20% while unplugged. It stays quiet until the
  battery has been charged above 30%, then watches for the next drop below 20%. It follows the
  notification volume, vibrates instead when the phone is on vibrate, and stays quiet on
  silent. It uses the same small foreground service as the charging alerts.

**Galaxy Watch charging** (optional, off by default; under **Charging**)
- Needs the companion **WidTime Watch** app (module `wear`) on a Wear OS watch: Galaxy Watch4
  or newer. Install it on the watch from the Play Store and open it once.
- **Show watch battery on the widget** adds a line such as `⌚ 45% ⚡ Charging` under the clocks.
  It is hidden once the last reading is old (15 minutes while charging, 3 hours otherwise).
- **Notify when the watch is fully charged** posts one notification per charge, using the
  notification sound. It clears when the watch comes off the charger.
- The watch runs no background service. A "requires charging" job wakes it when it goes on the
  charger, an alarm re-checks every minute while it charges, and a 30 minute job reports the
  level otherwise. Readings go straight to the phone over the Wear OS Data Layer.

**Boot chime** (optional, off by default; under **Charging**)
- After a restart, plays a short chime once the phone reaches the lock screen and is ready to
  use, with a brief "Phone restarted" notification. It follows the notification volume, so it
  is silent on vibrate, silent or Do Not Disturb.

**Widget shortcuts**
- Tapping the widget (clocks, battery bars or charging text) opens a small popup over it with
  this widget's **Settings**, the device's **Date & time** settings and the battery screens the
  device has (battery usage, history, saver, adaptive battery, per-app battery, Samsung Device
  Care). Buttons for screens a device doesn't have are left out. The alarm panel and the
  charging bell keep their own tap actions.

### Sounds and notifications

Most of the app's sounds are played by Android as **notification sounds**, not by the app
itself. This section explains why, how each sound behaves, and what users can break.

**Why**
- **Android 17 audio hardening.** Android mutes audio played by an app in the background unless
  its foreground service was started while the app was on screen. The charger monitor is
  started from boot and from app updates, so its own audio was muted: the unplug alarm screen
  appeared but made no sound. A notification's sound is played by the system, so it isn't
  affected. (Android 16 only logs it: `AudioHardening background playback would be muted`.)
  Toggling a setting restarted the service from the settings screen, which is why the alarm
  worked again after a toggle, until the next reboot or update.
- **Pixel "avalanche" polite notifications.** For a while after boot, Pixel mutes notification
  sounds except for exempt categories (alarm, reminder, event, call). The boot chime is
  therefore posted as a *reminder*, which still respects Do Not Disturb by default.
- **Spoken battery %** needs neither: the text-to-speech engine plays the speech in its own
  process, so it is heard even when the app's own audio would be muted.

**How each sound is played**

| Sound | Played as | Channel (Settings > Notifications) | Notification shown |
|---|---|---|---|
| Unplug alarm | notification sound, user's **alarm** sound on the alarm stream, repeated for 5 s every 5 min | *Charger disconnected alarm sound* | for the 5 s it sounds, plus the separate *Charger disconnected alarm* notice with **Stop** and the alarm screen |
| Charging ping | notification sound (`res/raw/charge_ping.wav`) | *Charging pings* | about 2 s |
| Low battery beep | notification sound (`res/raw/low_battery.wav`); vibrates on vibrate mode | *Low battery beep* | about 2 s |
| Boot chime | notification sound (`res/raw/boot_chime.wav`), category reminder | *Restart chime* | "Phone restarted", 15 s, also on the lock screen |
| Spoken battery % | text-to-speech, notification volume | none | none |
| Settings previews | played directly by the app (the screen is in the foreground) | none | none |

The channels are created when the matching feature is turned on. A channel's sound can't be
changed by the app after it is created (only by the user), so a change of sound means a new
channel id. The `.wav` files are referenced by name (`android.resource://…/raw/<name>`, which
stays valid across app updates) and are kept in release builds by `res/raw/keep.xml`.
`SystemSound` and `BootTone` hold the code.

**What users can change, and what happens**

| User action | Notification | Sound |
|---|---|---|
| Swipes away a sound notification while it plays | removed | stops. For the alarm, only the current 5 s burst stops; the next one plays 5 min later |
| Hides notifications on the lock screen (system setting) | not on the lock screen | still plays |
| Sets a channel to Silent or Minimized | stays in the shade, quietly | none |
| Turns a channel off, or all of the app's notifications off, or denies the notification permission | none | the app plays the sound itself instead: heard on Android 16 and older, **muted on Android 17** after a reboot or update |
| Do Not Disturb | per the user's DND settings (alarms are normally allowed, reminders not) | per DND |
| Swipes away the *Charger disconnected alarm* notice | removed | the alarm keeps repeating; stop it from the widget or by plugging in |

A sound can't play without its notification: Android only plays sounds for channels that also
show the notification. The short sound notifications remove themselves, so they don't pile up.

**Known issues**
- On Android 17, a user who silences the *Charger disconnected alarm sound* channel by
  mistake gets an alarm screen with no sound. The settings screen doesn't warn about this yet.
- Pixel's notification cooldown may play repeated pings more quietly.
- The low battery beep and the pings are plain status notifications, so they are muted if
  they happen during the post-boot avalanche window.

**Checking on a device** (`adb logcat`)
- `AudioHardening background playback muted for com.landenlabs.widtime`: the app's own audio
  was muted (Android 17).
- `RingtonePlayer play uri=android.resource://com.landenlabs.widtime/raw/…`: the system played
  one of the app's notification sounds.
- `notification_alert [0|com.landenlabs.widtime|<id>|…, buzz, beep, blink, politeness, reason, …]`:
  `beep=1` means the sound played. `politeness=2` with a nonzero reason means it was muted, and
  `StrategyAvalanche: active true` (with `persist.log.tag.NotifAttentionHelper` set to VERBOSE
  before boot) shows the avalanche window. Notification ids: 41 boot chime, 42 alarm sound,
  43 ping, 44 low battery.

---

### Requirements

- Android 8.0 (API 26) or newer.
- Internet is used only by the Add city search, which looks up cities, coordinates and time zones
  with the free [Open-Meteo geocoding API](https://open-meteo.com/en/docs/geocoding-api)
  (GeoNames data, CC BY 4.0). Offline, a built-in list of major cities is used.
- Permissions: notifications, exact alarms (Alarms & reminders), foreground service, full-screen
  alarm, wake lock and start at boot, all used only by the charging sounds, the unplug alarm and
  the boot chime. Notifications must be allowed for the sounds to play reliably (see
  [Sounds and notifications](#sounds-and-notifications)).
- Only the typed city name is sent, to Open-Meteo. See the [privacy policy](https://landenlabs.github.io/all-WidTime/privacy-policy.html).

### Setup

1. Long-press the home screen, choose **Widgets**, and add **all World Time**.
2. The configuration screen opens. Tap **Add city** to add cities.
3. Under **Appearance**, **Background**, **Battery** and **Charging**, choose the options you want.
4. On Android 14 and newer, exact alarms are off by default. If **Charging** shows "Exact alarms
   are off", tap **Allow exact alarms** so the pings and unplug alarm play on time. Without it
   they still work but can be several minutes late.
5. Tap **Save**. To change the settings later, tap the widget, then **Settings**.

### Building

```
./gradlew assembleDebug
```

Outputs are named after the version, for example `WidTime-1.0-debug.apk`. The watch app builds
alongside it as `wear/build/outputs/apk/debug/WidTime-Wear-1.0-debug.apk`. It has the same
application ID and must be signed with the same key as the phone app, or the two can't talk.
Its versionCode is the phone's plus 1,000,000,000, so both can go in one Play listing. The Play Store bundle
(R8 shrinks and obfuscates release builds) is built with:

```
./gradlew bundleRelease
```

This builds `app/build/outputs/bundle/release/` (phone) and `wear/build/outputs/bundle/release/`
(watch). Upload the watch bundle to the listing's Wear OS release track; the Wear OS form
factor has to be added under **Advanced settings > Form factors** first.

Unit tests for the charging, battery estimate and widget mode logic run with:

```
./gradlew test
```

---

### License

```
Copyright 2026 Dennis Lang (LanDen Labs)

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

 http://www.apache.org/licenses/LICENSE-2.0
Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```
See [LICENSE](LICENSE) for the full license text.
