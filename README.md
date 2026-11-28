# REPCORE//2K

A fully offline Android gym tracker in the spirit of FitNotes. There's no account, no sign-in, no ads, and **no INTERNET permission**. All data lives in a local Room database on the device.

Built with Kotlin, Jetpack Compose, Room and Navigation Compose. Charts are drawn by hand on a Compose `Canvas`, so the app uses no chart library and has a small dependency footprint.

## Features

**Tracking**
- Daily training log with date navigation, a calendar jump, and a one-tap **Repeat last workout**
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
- CSV import that accepts RepCore exports **and FitNotes CSV exports**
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

Fonts: Orbitron and Rajdhani are licensed under the SIL Open Font License 1.1.

## Run it

1. Open the `RepCore` folder in **Android Studio** (Ladybug or newer) with File → Open.
2. Let Gradle sync. Android Studio downloads AGP 8.7.3, Kotlin 2.0.21 and the Compose BOM.
3. Plug in a phone with USB debugging enabled, or start an emulator, then press **Run ▶**.

To get an installable APK, use Build → Build App Bundle(s) / APK(s) → Build APK(s).

Requires Android 8.0 (API 26) or newer.

## Project layout

```
app/src/main/java/com/rjxavier/repcore/
├── RepApp.kt, MainActivity.kt
├── data/      Room entities, DAO, database, repository, seed library, CSV import/export, prefs
├── domain/    Units & formatting, stats (e1RM, PRs, series, summaries, rep maxes)
├── timer/     RestTimer (app-wide coroutine timer)
└── ui/
    ├── AppRoot.kt       navigation, bottom bar, rest-timer bar
    ├── theme/           palette, type scale, cut-corner shapes
    ├── components/      Panel, buttons, chips, fields, steppers, dialogs, HUD modifiers
    ├── charts/          LineChart (multi-series, tap-to-inspect), BarChart
    └── screens/         Log, Picker, Track, Calendar, Progress, Body, Settings
```
