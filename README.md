# JETS8

A fully offline Android gym tracker. There's no account, no sign-in, no ads, and **no INTERNET permission**. All data lives in a local Room database on the device.

Built with Kotlin, Jetpack Compose, Room and Navigation Compose. Charts are drawn by hand on a Compose `Canvas`, so the app uses no chart library and has a small dependency footprint.

## Screenshots

<table>
  <tr>
    <td align="center" valign="top" width="25%">
      <img src="docs/screenshots/splash.png" width="200" alt="Sticker-slam launch splash"><br>
      <sub><b>Splash</b></sub>
    </td>
    <td align="center" valign="top" width="25%">
      <img src="docs/screenshots/log.png" width="200" alt="Training log with collapsible exercise cards"><br>
      <sub><b>Training log</b></sub>
    </td>
    <td align="center" valign="top" width="25%">
      <img src="docs/screenshots/track.png" width="200" alt="Logging a set with LED steppers"><br>
      <sub><b>Track a set</b></sub>
    </td>
    <td align="center" valign="top" width="25%">
      <img src="docs/screenshots/graph.png" width="200" alt="Exercise analysis with estimated 1RM graph"><br>
      <sub><b>Exercise analysis</b></sub>
    </td>
  </tr>
  <tr>
    <td align="center" valign="top" width="25%">
      <img src="docs/screenshots/calendar.png" width="200" alt="Month calendar with trained days"><br>
      <sub><b>Calendar</b></sub>
    </td>
    <td align="center" valign="top" width="25%">
      <img src="docs/screenshots/analytics.png" width="200" alt="Stats overview, weekly volume and training split"><br>
      <sub><b>Stats</b></sub>
    </td>
    <td align="center" valign="top" width="25%">
      <img src="docs/screenshots/body.png" width="200" alt="Body weight trend and BMI"><br>
      <sub><b>Body</b></sub>
    </td>
    <td align="center" valign="top" width="25%">
      <img src="docs/screenshots/settings.png" width="200" alt="Settings with units, rest timer and CSV backup"><br>
      <sub><b>Settings</b></sub>
    </td>
  </tr>
  <tr>
    <td align="center" valign="top" width="25%">
      <img src="docs/screenshots/records.png" width="200" alt="Personal records as headline cards"><br>
      <sub><b>Records</b></sub>
    </td>
    <td align="center" valign="top" width="25%">
      <img src="docs/screenshots/edit.png" width="200" alt="Editing an exercise"><br>
      <sub><b>Edit exercise</b></sub>
    </td>
    <td align="center" valign="top" width="25%">
      <img src="docs/screenshots/night.png" width="200" alt="Training log in night mode"><br>
      <sub><b>Night mode</b></sub>
    </td>
    <td></td>
  </tr>
</table>

## Features

**Tracking**
- Daily training log with date navigation and a calendar jump, and **collapsible exercise cards** that fold down to a one-line summary. Logging stops at today, so workouts can't be entered for future dates.
- **Named workouts**: give each day's session a name such as "Chest & Tri Day" or "Push", typed in or picked from quick picks
- **Copy any past workout**: pick a day from your recent workouts or a calendar, preview it, and copy all its sets (and its name) into the day you're on
- Exercise library of about 55 seeded exercises in 8 categories, plus custom exercises and categories. Hold an exercise in the picker (or tap ✎ on its screen) to rename it, move it to another category, change its tracking type or delete it.
- Four tracking types: weight × reps, reps only, distance + time, and time only
- Big −/+ steppers with a configurable weight increment. Inputs prefill from your last set.
- Tap any set to edit or delete it, and add an optional note to each set. Deletes are instant with an UNDO bar instead of "are you sure?" dialogs.
- Previous-session reference panel: tap a set there to load its values
- Rest timer that can auto-start after each set. Pick 1:00, 1:30 or 2:00, or set a **custom length** from 0:05 to 10:00. It survives screen changes, offers ±15s and skip, and vibrates and beeps at zero.
- A note field that stays out of the way behind a "+ note" link

**Progress**
- A ★ marks each exercise's single all-time best set (with its estimated 1RM), and a toast pops when you beat it
- Per-exercise **History**, **Graph** and **Records** tabs
- Records: estimated 1RM (Epley), max weight, max reps, best session volume, a 1–12RM rep-max table, best pace and lifetime totals
- Graphs for estimated 1RM, max weight, volume, reps, distance, time and pace over 1M, 3M, 6M, 1Y or ALL. Tap the chart to inspect points with a crosshair.

**Comparisons (STATS tab)**
- Overview: sessions, last 30 days vs the prior 30 days, weekly streak, and 30-day volume and sets with ▲▼ deltas
- Weekly output bar chart covering 12 weeks of volume, sessions or sets
- Training split showing sets per category over the last 30 days
- **VS EXERCISE**: two exercises overlaid on one chart, with a best/latest/change table
- **VS PERIOD**: this 4, 8, 12, 26 or 52 weeks vs the previous equal period, overlaid on one chart, with a delta table

**Body**
- Body-weight log (one entry per day), a trend chart, 30-day change, low/high, and history with day-to-day deltas
- **BMI calculator** from your latest weight and a saved height (cm or inches), with the WHO bands on a scale

**System**
- Day, night, or follow-the-phone theme
- Launcher shortcut: long-press the icon for "Add exercise" to today
- Haptic taps on steppers, saves and new personal bests (no extra permission)
- Screen-reader labels on every icon button; text scales with the system font size up to 1.3x
- Android backup includes the workout database and settings
- Metric/imperial toggle. Data is stored in metric and converted for display.
- CSV export of workouts and body weight via the Android file picker
- CSV import that accepts JETS8 exports, plus CSVs from other gym logs that use the same columns. Workout names are included in JETS8 exports.
- Wipe-all-logs option, behind a confirmation

## Design

A sleek Shibuya-punk look:
- Plain cream screens, with halftone dot paper kept for the header bands under a red rule
- Cel-shaded controls: flat fills, thin black outlines and small hard offset shadows (no blur). Buttons press down into their shadow.
- White cards with a colour swatch for the category; sets line up in columns (weight · reps · e1RM · ★) so lists scan at a glance. Collapsed cards turn into a quiet dashed outline.
- Text tabs, chips and the bottom bar mark the selected item with a slanted red underline
- Every tab has the same header band: the JETS8 logo, the section name and its Japanese label, with day or month navigation on Log and Calendar
- Black LED boards with yellow dot-matrix digits for number inputs, summary strips, charts and the rest timer
- Settings laid out as rows with segmented toggles, and hazard tape on Wipe All Logs
- Short, quiet animations: screens fade, selection underlines grow, buttons sink when pressed, cards fold smoothly and charts draw themselves in
- A sticker-slam launch splash. The Android 12+ system splash is blanked so the app opens straight into it.
- Fonts: **Dela Gothic One** for headings, **Space Mono** for text and numbers, and **DotGothic16** for LED digits and Japanese labels. All are bundled in `res/font`, so they work offline.

Fonts: Dela Gothic One, DotGothic16 and Space Mono are licensed under the SIL Open Font License 1.1.

## Tests

- `./gradlew test` runs the JVM unit tests (CSV, formatting, stats).
- `./gradlew connectedDebugAndroidTest` runs the Room migration test on a device or emulator.

## Run it

1. Open the project folder in **Android Studio** (Ladybug or newer) with File → Open.
2. Let Gradle sync. Android Studio downloads AGP 8.13, Kotlin 2.0.21 and the Compose BOM.
3. Plug in a phone with USB debugging enabled, or start an emulator, then press **Run ▶**.

To get an installable APK, use Build → Build App Bundle(s) / APK(s) → Build APK(s).

Requires Android 8.0 (API 26) or newer.

## Project layout

```
app/src/main/java/com/rjxavier/jets8/
├── Jets8App.kt, MainActivity.kt
├── data/      Room entities (incl. named workout days), DAO, database + migrations, repository, seed library, CSV, prefs
├── domain/    Units & formatting, stats (e1RM, PRs, series, summaries, rep maxes)
├── timer/     RestTimer (app-wide coroutine timer)
└── ui/
    ├── AppRoot.kt       navigation, bottom bar, rest-timer bar, undo bar
    ├── state/           one ViewModel per screen; heavy stats run off the main thread
    ├── theme/           day and night palettes, text styles, motion timings, fonts
    ├── components/      Basics, Cards (incl. headline cards), Controls, Headers, Dialogs, Feedback (undo + haptics), Modifiers, StreetPrint, Splash
    ├── charts/          LineChart (multi-series, tap-to-inspect), BarChart
    └── screens/         Log, Picker, Track, Calendar, Progress, Body, Settings, MonthGrid, workout dialogs
```
