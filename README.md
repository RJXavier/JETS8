# Y2Fit

A fully offline Android gym tracker in the spirit of FitNotes. There's no account, no sign-in, no ads, and **no INTERNET permission**. All data lives in a local Room database on the device.

Built with Kotlin, Jetpack Compose, Room and Navigation Compose. Charts are drawn by hand on a Compose `Canvas`, so the app uses no chart library and has a small dependency footprint.

## Screenshots

<table>
  <tr>
    <td align="center" valign="top" width="33%">
      <img src="docs/screenshots/splash.png" width="230" alt="Animated splash screen"><br>
      <sub><b>Splash</b></sub>
    </td>
    <td align="center" valign="top" width="33%">
      <img src="docs/screenshots/log.png" width="230" alt="Training log with a named workout"><br>
      <sub><b>Training log</b></sub>
    </td>
    <td align="center" valign="top" width="33%">
      <img src="docs/screenshots/track.png" width="230" alt="Logging a set with the rest timer running"><br>
      <sub><b>Track a set</b></sub>
    </td>
  </tr>
  <tr>
    <td align="center" valign="top" width="33%">
      <img src="docs/screenshots/graph.png" width="230" alt="Exercise progress graph"><br>
      <sub><b>Progress graph</b></sub>
    </td>
    <td align="center" valign="top" width="33%">
      <img src="docs/screenshots/compare.png" width="230" alt="Comparing this period with the previous one"><br>
      <sub><b>Period vs period</b></sub>
    </td>
    <td align="center" valign="top" width="33%">
      <img src="docs/screenshots/calendar.png" width="230" alt="Calendar with this month's workouts"><br>
      <sub><b>Calendar</b></sub>
    </td>
  </tr>
  <tr>
    <td align="center" valign="top" width="33%">
      <img src="docs/screenshots/copy.png" width="230" alt="Copying a past workout from the calendar"><br>
      <sub><b>Copy a workout</b></sub>
    </td>
    <td align="center" valign="top" width="33%">
      <img src="docs/screenshots/body.png" width="230" alt="Body weight trend"><br>
      <sub><b>Body weight</b></sub>
    </td>
    <td align="center" valign="top" width="33%">
      <img src="docs/screenshots/settings.png" width="230" alt="Settings and CSV backup"><br>
      <sub><b>Settings</b></sub>
    </td>
  </tr>
</table>

## Features

**Tracking**
- Daily training log with date navigation and a calendar jump. Logging stops at today, so workouts can't be entered for future dates.
- **Named workouts**: give each day's session a name such as "Chest & Tri Day" or "Push", typed in or picked from quick picks
- **Copy any past workout**: pick a day from your recent workouts or a calendar, preview it, and copy all its sets (and its name) into the day you're on
- Exercise library of about 55 seeded exercises in 8 categories, plus custom exercises and categories
- Four tracking types: weight × reps, reps only, distance + time, and time only
- Big −/+ steppers with a configurable weight increment. Inputs prefill from your last set.
- Tap any set to edit or delete it, and add an optional note to each set
- Previous-session reference panel: tap a set there to load its values
- Rest timer that can auto-start after each set. It survives screen changes, offers ±15s and skip, and vibrates and beeps at zero.

**Progress**
- Automatic personal-record detection (★PR), with a toast when you set a new one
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

**System**
- Metric/imperial toggle. Data is stored in metric and converted for display.
- CSV export of workouts and body weight via the Android file picker
- CSV import that accepts Y2Fit exports **and FitNotes CSV exports**. Workout names are included in Y2Fit exports.
- Wipe-all-logs option, behind a confirmation

## Design

Full Y2K / Frutiger-Aero look:
- A pastel holographic backdrop with pink, cyan and lavender blooms
- Frosted-glass cards with white rims and soft blue shadows
- Glossy candy "bubble" buttons with a specular highlight: aqua for main actions, hot pink for destructive ones, brushed silver for secondary ones
- Round brushed-metal −/+ and arrow buttons, and pill-shaped chips and tabs
- Chrome-gradient **Orbitron** headings and logo, with **Rajdhani** for body text. Both fonts are bundled in `res/font`, so they work offline.
- Charts sit on a dark "night" well, with a rainbow main line, glowing markers and a dashed pink comparison line
- The rest timer is a dark LCD-style capsule with glowing digits and a holographic progress bar
- An animated launch splash: a glossy aqua orb springs in, glass bubbles rise, and a chrome shine sweeps across "Y2Fit". The Android 12+ system splash is blanked so the app opens straight into it.
- Three chrome bubbles with iridescent rims drift slowly behind every screen. They're animated in the draw phase only, so they don't cause recomposition.

Fonts: Orbitron and Rajdhani are licensed under the SIL Open Font License 1.1.

## Run it

1. Open the `Y2Fit` folder in **Android Studio** (Ladybug or newer) with File → Open.
2. Let Gradle sync. Android Studio downloads AGP 8.7.3, Kotlin 2.0.21 and the Compose BOM.
3. Plug in a phone with USB debugging enabled, or start an emulator, then press **Run ▶**.

To get an installable APK, use Build → Build App Bundle(s) / APK(s) → Build APK(s).

Requires Android 8.0 (API 26) or newer.

## Project layout

```
app/src/main/java/com/rjxavier/y2fit/
├── Y2FitApp.kt, MainActivity.kt
├── data/      Room entities (incl. named workout days), DAO, database + migrations, repository, seed library, CSV, prefs
├── domain/    Units & formatting, stats (e1RM, PRs, series, summaries, rep maxes)
├── timer/     RestTimer (app-wide coroutine timer)
└── ui/
    ├── AppRoot.kt       navigation, bottom bar, rest-timer bar
    ├── theme/           palette, gloss/chrome brushes, fonts, shapes
    ├── components/      Panel, buttons, chips, fields, steppers, dialogs; Effects (splash, chrome bubbles)
    ├── charts/          LineChart (multi-series, tap-to-inspect), BarChart
    └── screens/         Log, Picker, Track, Calendar, Progress, Body, Settings, MonthGrid, workout dialogs
```
