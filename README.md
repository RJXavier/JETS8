# JETS8™

**The only gym tracker you'll need.** Designed and developed by Raj Xavier Rozario.

![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-16131F?labelColor=FFD400)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-16131F?labelColor=FFD400)
![Offline](https://img.shields.io/badge/network-none-16131F?labelColor=FFD400)

JETS8 is a fully offline Android gym tracker. There's no account, no sign-in, no ads, and **no INTERNET permission**. Everything lives in a local database on your phone, and you can export and import it as CSV whenever you like.

https://github.com/user-attachments/assets/43e43ff3-b8d0-4a33-a7cd-644d171a5deb

## The story

JETS8 started as a personal need, a plain set logger with one rule: logging a set mid-workout should take a couple of taps, with one hand, between efforts. The first version was all function. It had a daily log, an exercise library, a rest timer, records and CSV export.

The next day it got a look of its own. The app was redesigned in a Shibuya-punk sticker-bomb style, then refined into something sleeker that still read as punk. 

A few principles decided most of the arguments:

- **A set is logged in seconds.** Big steppers, inputs filled in from your last set, and undo instead of "are you sure?".
- **Private by construction.** Offline, no account, and data you can take with you.
- **Feedback over decoration.** Every number or graphic has to answer a training question, like "what do I lift next?", "which muscles did this week hit?" or "is this lift going up?".
- **Light.** No dependency or permission gets added without a clear payoff. The only permission is vibrate, for the rest timer.

Some ideas didn't survive the mockups. Animated gradient backgrounds were mocked up and lost to printed paper textures, which suited the look better. Others came from living with the app: the slim LED strip on the Log and the sectioned stat tiles both came from asking how to show the same numbers in less space.

## How the look evolved

The whole look was built in about two weeks, from 28 November to 12 December 2026. Each stage below shows the launch splash on top and the Log screen underneath.

<p align="center">
  <img src="docs/jets8-history.png" width="100%" alt="All seven stages of the JETS8 splash and Log screen side by side, oldest on the left">
</p>

**1. Y2Fit, the function-first start (28 Nov).** The first build was called Y2Fit and looked like a Y2K wellness app: soft glass bubbles, pastel blue gradients and rounded cards. It worked, but it felt like every other fitness app. A tracker you open between heavy sets wanted something louder, with more grit.

**2. The JETS8 sticker (29 Nov).** The next day the app was renamed JETS8 and repainted in a Shibuya punk sticker-bomb style, taking its cue from the street-art look of games like Bomb Rush Cyberfunk. The splash became a black JETS8 sticker slapped on at an angle with a small 筋トレ · GYM LOG tag, framed by yellow and black hazard tape. The Log went to cream paper, ink outlines, hard offset shadows, red buttons and yellow accents. That palette of paper, ink, red and yellow is still the base of the app.

**3. Night theme (1 Dec).** The splash stayed the same. The Log got a night palette: the same ink outlines and red and yellow, on near-black.

**4. The kanji seal (10 Dec).** The splash took its idea from a Japanese hanko stamp. A red seal with 筋 ("muscle") sits above a heavy red-shadowed JETS8, on washi paper, with the date and training-day count underneath. The Log got a bigger date header, a Japanese weekday under it, and an LED strip with the day's totals.

**5. English only (12 Dec).** The Japanese text came out so the app reads at a glance. The seal turned into a red 8. No screenshot was taken of this splash before it moved on again.

**6. The graffiti wall (12 Dec).** The "Tagged" concept from the [splash mockups](docs/mockups/splash.html) won. Eight graffiti photos were merged into one wall and repainted in a single toxic green and yellow colourway ([the wall mockup](docs/mockups/wall.html)). Pieces get taped up one after another, then a dripping JETS8 slams down on top. The same wall is tinted faintly into every background texture, so the header band carries it too.

**7. Now.** The tape came off the splash, and the wordmark became a Rubik Wet Paint tag that fills the width of the screen, with GYM LOG and the training-day count stamped underneath. The same dripping tag now sits in the corner of every screen's header. The Log keeps the ink outlines, hard shadows, red and yellow from the sticker stage, with the wall showing through behind the header and the day's totals on an LED strip.

<table>
  <tr>
    <th>JETS8 sticker · 29 Nov</th>
    <th>Kanji seal · 10 Dec</th>
    <th>Now · 12 Dec</th>
  </tr>
  <tr>
    <td><img src="docs/design/2-jets8-sticker.png" width="240" alt="JETS8 sticker splash with hazard tape, and the cream paper Log screen"></td>
    <td><img src="docs/design/4-kanji-seal.png" width="240" alt="Red kanji seal splash on washi paper, and the Log screen with the bigger date header"></td>
    <td><img src="docs/design/7-now.png" width="240" alt="Green and yellow graffiti wall splash with the dripping JETS8 wordmark, and the Log screen in the day theme"></td>
  </tr>
</table>

<details>
<summary>Every stage on its own</summary>

| Y2Fit · 28 Nov | Night theme · 1 Dec | English only · 12 Dec | Graffiti wall · 12 Dec |
|---|---|---|---|
| <img src="docs/design/1-y2fit.png" width="180" alt="Y2Fit glass bubble splash and pastel Log"> | <img src="docs/design/3-night-theme.png" width="180" alt="Night theme Log screens"> | <img src="docs/design/5-english-only.png" width="180" alt="English-only Log; no splash screenshot was taken"> | <img src="docs/design/6-graffiti-wall.png" width="180" alt="Graffiti wall splash with tape and the Log with the wall behind the header"> |

</details>

## The design

A Shibuya punk style inspired by games like Bomb Rush Cyberfunk.

- **Paper and ink.** Cream paper screens with an ink-black outline on every card and control, and small hard offset shadows with no blur. Buttons press down into their shadow.
- **Backgrounds you choose.** There are 11 printed textures in three groups. **Paper** has Washi, Toner and Sumi. **Pattern** has Seigaiha, Asanoha, Kikkō, Shippō and Yagasuri. **Print** has Riso, Halftone and Street. The top and bottom bars and the launch splash follow the one you pick.
- **LED boards.** Black panels with yellow dot-matrix digits for number inputs, the day's totals, charts and the rest timer.
- **Sectioned tiles.** Stats sit in one tile split into sections by ink rules. Changes show as small flat chips with a green or red arrow.
- **Yellow means edit.** Anything you can edit carries a yellow pencil key.
- **One header band.** Every tab has the same header: the dripping JETS8 tag in the corner and the section name, over the graffiti wall.
- **Quiet motion.** Cards flip in, numbers count up and roll like counters, charts draw themselves in, and selection underlines slide across. Text too long for its space scrolls sideways like a station board. Phones with reduced motion get still versions.
- **Day and night.** Day, night, or follow the phone.
- **Fonts.** **Rubik Wet Paint** for the JETS8 tag, **Dela Gothic One** for headings, **Space Mono** for text and numbers, and **DotGothic16** for LED digits. All are bundled, so they work offline.

## Features

**Logging**
- A daily log you can swipe between days, with arrows and a jump back to today. Each exercise is a card you can fold down to one line.
- **Named workouts** like "Chest & Tri Day" or "Push", typed in or picked from quick picks.
- **Copy any past workout** into the day you're on, name included.
- **Routines**: a saved list of exercises with target sets × reps or a rep range such as 8–12. Start one and the log shows what's left. NEXT UP suggests the routine you did longest ago.
- **Progression hint**: one NEXT line with the weight and reps to try, and LOAD to fill it in.
- 180 seeded exercises across lifting and cardio categories, plus your own exercises and categories.
- Four tracking types: weight × reps, reps only, distance + time, and time only. Cardio can also take calories and average heart rate.
- Big −/+ steppers with a configurable weight step. Tap any set to edit it, swipe to delete it, and undo either.
- A rest timer that can start itself after each set. Choose 1:00, 1:30, 2:00 or a custom length. It vibrates and beeps at zero.

**Each exercise**
- **TRACK**: log sets, see last session's sets (tap one to copy it), add a note, and see a muscle map of what the exercise works.
- **HISTORY**: records (estimated 1RM, best weight, reps and volume), a rep-max table, a progress graph and every past session.

**Calendar**
- A month grid of trained days, one tile with sessions, sets and the year's total, and a foldable list of the last 7 days.

**Stats**
- **Lifts**: volume, sessions, streak, sets and all-time days in one sectioned tile, with changes against the previous 30 days. Also a 12-week chart, your training split, and a **muscle heatmap** of the week or any single day. Tap a muscle to see which exercises worked it.
- **Exercise analysis**: one exercise, two exercises compared (VS EXERCISE), or this period against the last (VS PERIOD).
- **Cardio**: minutes, sessions, distance, pace and calories, a monthly distance goal, a 12-week chart and a month calendar.

**Body**
- **Guided setup** on the first visit: today's weight, your height, then a goal weight (skippable), one step at a time.
- A body-weight log with a **trend weight** that smooths out day-to-day swings, a chart over 1M, 3M, 6M, 1Y or ALL, weekly averages, and the date you're on pace to reach your goal.
- **BMI** from your trend weight, with your healthy weight range and where your goal lands.
- A **PROFILE** card to change your height and goal at any time.

**System**
- Theme, background texture, kg or lb, km or miles, cm or inches, weight step and rest timer.
- CSV export of workouts, body weight and routines, CSV import, and Android backup.
- A launcher shortcut to add an exercise to today, plus haptic feedback.
- Screen-reader labels on icon buttons, and text that scales with the system font size.

## Run it

1. Open the project folder in a current version of **Android Studio** (the build uses JDK 21).
2. Let Gradle sync.
3. Plug in a phone with USB debugging enabled, or start an emulator, and press **Run ▶**.

Requires Android 8.0 (API 26) or newer.

## Tests

- `./gradlew test` runs the JVM unit tests for CSV, formatting, stats, body weight and background tints.
- `./gradlew connectedDebugAndroidTest` runs the database migration test on a device or emulator.

## Project layout

```
app/src/main/java/com/rjxavier/jets8/
├── data/      Room entities, DAO, database + migrations, repository, seed library, CSV, prefs
├── domain/    units, formatting and stats (e1RM, records, series, summaries)
├── timer/     the app-wide rest timer
└── ui/
    ├── AppRoot.kt   navigation, bottom bar, rest-timer bar, undo bar
    ├── state/       one ViewModel per screen
    ├── theme/       palettes, text styles, motion timings, fonts
    ├── components/  cards, tiles, controls, headers, dialogs, icons, textures, splash
    ├── charts/      line and bar charts drawn on Canvas
    └── screens/     Log, Picker, Track, Calendar, Stats, Body, Settings and dialogs
docs/
├── jets8-showcase.mp4   the 60-second showcase video
├── jets8-history.png    every stage of the look side by side
├── design/              one image per stage
└── mockups/             the HTML design rounds
```

## Credits

The muscle map outlines are adapted from [react-body-highlighter](https://github.com/giavinh79/react-body-highlighter) (MIT, © 2020 GV79). Rubik Wet Paint, Dela Gothic One, DotGothic16 and Space Mono are licensed under the SIL Open Font License 1.1. The graffiti wall is built from photos published on [Unsplash](https://unsplash.com) under the Unsplash License.

## Trademark

© 2026 Raj Xavier Rozario. All rights reserved. JETS8™ and the JETS8 logo are trademarks of Raj Xavier Rozario.
