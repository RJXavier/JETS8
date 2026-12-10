# JETS8

The only gym tracker you'll need. Made by Raj Xavier Rozario.

JETS8 is a fully offline Android gym tracker. There's no account, no sign-in, no ads, and **no INTERNET permission**. Everything lives in a local database on your phone, and you can export and import it as CSV whenever you like.

<p align="center">
  <img src="docs/jets8-tour.gif" width="320" alt="JETS8 tour: the splash, then the Log, Calendar, Stats (lifts and cardio), Body and Settings screens, ending on the splash again">
</p>

## The story

JETS8 started on 28 November 2026 as **Y2Fit**, a plain set logger with one rule: logging a set mid-workout should take a couple of taps, with one hand, between efforts. The first version was all function. It had a daily log, an exercise library, a rest timer, records and CSV export.

The next day it got a look of its own. The app was redesigned in a Shibuya-punk sticker-bomb style, then refined into something sleeker that still read as punk. It was renamed **JETS8** with a new icon.

From then on, design and features grew in rounds, and every round followed the same loop:

1. **Mock it up first.** Each idea started as a set of HTML mockups, with two or three options side by side drawn to the app's real proportions. They're kept in [`docs/mockups`](docs/mockups): colour palettes, background textures, print animations, gradient backgrounds and six numbered rounds of screens. Picking from options you can see beats arguing about descriptions.
2. **Pick and refine.** The chosen option was often a mix ("B for the calendar, A for the stats"), and a better thought-out version was drawn before any code was written.
3. **Build it in Compose.** No UI kit and no chart library. Cards, charts, the muscle map, the textures and the animations are all drawn in the app, which keeps it small.
4. **Test it on a device.** Every screen and transition was walked through on an emulator, including at 130% system font size to catch text running off the screen. The bugs found there were fixed before the round closed.

A few principles decided most of the arguments:

- **A set is logged in seconds.** Big steppers, inputs filled in from your last set, and undo instead of "are you sure?".
- **Private by construction.** Offline, no account, and data you can take with you.
- **Feedback over decoration.** Every number or graphic has to answer a training question, like "what do I lift next?", "which muscles did this week hit?" or "is this lift going up?".
- **Light.** No dependency or permission gets added without a clear payoff. The only permission is vibrate, for the rest timer.

Some ideas didn't survive the mockups. Animated gradient backgrounds were mocked up and lost to printed paper textures, which suited the look better. Others came from living with the app: the slim LED strip on the Log and the sectioned stat tiles both came from asking how to show the same numbers in less space.

## The design

Shibuya punk, printed. The app should feel like a gig flyer pinned in a gym:

- **Paper and ink.** Cream paper screens with an ink-black outline on every card and control, and small hard offset shadows with no blur. Buttons press down into their shadow.
- **Backgrounds you choose.** There are 11 printed textures in three groups. **Paper** has Washi, Toner and Sumi. **Pattern** has Seigaiha, Asanoha, Kikkō, Shippō and Yagasuri. **Print** has Riso, Halftone and Street. The top and bottom bars and the launch splash follow the one you pick.
- **LED boards.** Black panels with yellow dot-matrix digits for number inputs, the day's totals, charts and the rest timer.
- **Sectioned tiles.** Stats sit in one tile split into sections by ink rules. Changes show as small flat chips with a green or red arrow.
- **Yellow means edit.** Anything you can edit carries a yellow pencil key.
- **Bilingual headers.** Every tab has the same header band: the JETS8 logo, the section name and its Japanese label.
- **Quiet motion.** Cards flip in, numbers count up and roll like counters, charts draw themselves in, and selection underlines slide across. Text too long for its space scrolls sideways like a station board. Phones with reduced motion get still versions.
- **Day and night.** Day, night, or follow the phone.
- **Fonts.** **Dela Gothic One** for headings, **Space Mono** for text and numbers, and **DotGothic16** for LED digits and Japanese labels. All are bundled, so they work offline.

## Features

**Logging**
- A daily log you can swipe between days, with arrows and a jump back to today. Each exercise is a card you can fold down to one line.
- **Named workouts** like "Chest & Tri Day" or "Push", typed in or picked from quick picks.
- **Copy any past workout** into the day you're on, name included.
- **Routines**: a saved list of exercises with target sets × reps or a rep range such as 8–12. Start one and the log shows what's left. NEXT UP suggests the routine you did longest ago.
- **Progression hint**: one NEXT line with the weight and reps to try, and LOAD to fill it in.
- About 65 seeded exercises in 8 categories, plus your own exercises and categories.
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
- A body-weight log with a trend chart over 1M, 3M, 6M, 1Y or ALL, and a **BMI** calculator using your saved height.

**System**
- Theme, background texture, kg or lb, km or miles, cm or inches.
- CSV export of workouts, body weight and routines, CSV import, and Android backup.
- A launcher shortcut to add an exercise to today, plus haptic feedback.
- Screen-reader labels on icon buttons, and text that scales with the system font size.

## Run it

1. Open the project folder in **Android Studio** (Ladybug or newer).
2. Let Gradle sync.
3. Plug in a phone with USB debugging enabled, or start an emulator, and press **Run ▶**.

Requires Android 8.0 (API 26) or newer.

## Tests

- `./gradlew test` runs the JVM unit tests for CSV, formatting and stats.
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
docs/mockups/    the HTML design rounds
```

## Credits

The muscle map outlines are adapted from [react-body-highlighter](https://github.com/giavinh79/react-body-highlighter) (MIT, © 2020 GV79). Dela Gothic One, DotGothic16 and Space Mono are licensed under the SIL Open Font License 1.1.
