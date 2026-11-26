<img src="assets/icon.svg" width="64" height="64" alt="Kova">

# Kova — Workouts and progress on Android

A native Android workout log built with Kotlin, Jetpack Compose, Material 3, and Room.

## Features

- Create custom training days like Push, Pull, and Legs. Choose a daily exercise target.
- Complete all required exercises, then pick optional exercises to reach your goal.
- Record weight, sets, reps, bodyweight, or added weight. Refer to your last workout and adjust by 2.5 kg or one rep.
- Start a floating rest timer after each set, choose a preset, or adjust the countdown by 15 seconds. Get a vibration or sound when time is up.
- Compare estimated one-rep max, peak weight, volume, and reps on interactive charts. Track personal records and plateaus.
- Review your weekly training goal, streaks, and session details in a Monday-to-Sunday calendar.
- Store data locally in Room and export a complete JSON backup. The project includes a foundation for Google Drive sync using `appDataFolder`.

## Build an APK

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :app:assembleRelease
```

The release APK is written to `app/build/outputs/apk/release/app-release.apk`. Debug builds use `app/build/outputs/apk/debug/app-debug.apk`.
