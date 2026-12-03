<img src="assets/icon.svg" width="64" height="64" alt="Kova">

# Kova

A native Android workout tracker built with Kotlin, Jetpack Compose, Material 3, and Room. Kova is designed to log gym sessions quickly and show clear strength progress over time.

<img src="assets/demo.gif" width="820" alt="Kova walkthrough showing Push, Pull, Legs routines, live set logging with floating rest timer, bench press progress from 60 kg to 75 kg, and weekly consistency calendar">

## Download

Download the latest Android APK from the [GitHub Releases](https://github.com/anderescaray/gymapp/releases/latest) page and open it on your device (Android 8.0+).

## What it does

- **Custom routines & rotation:** Organize your habitual training rotation (such as Push, Pull, Legs) plus occasional extra days (like an Arm day) that stay available on demand without disrupting your main cycle.
- **Linked exercises across days:** Link the same exercise across multiple routines so charts, personal records, manual 1RM, and last-session weights stay unified.
- **Guided workout logging:** Track sets, reps, and weight (or bodyweight/added load) with your last session shown as reference and quick-adjust controls.
- **Floating & lock-screen rest timer:** Automatically starts a smooth draggable rest timer pill over other apps (with full portrait and landscape edge positioning) plus a live lock-screen / Always-On Display countdown (Android Live Updates).
- **Progress charts:** View trends for estimated 1RM, max weight, total volume, and reps, with automatic personal record (PR) and plateau detection.
- **Weekly calendar:** See workout streaks and weekly consistency at a glance based on your weekly training goal.
- **Local-first data:** Stores everything offline in SQLite (Room) with full JSON backup and export support.
