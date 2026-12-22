# iTime — Android Time Planner

A polished Android planner with a lavender/purple interface, daily agenda, local reminders, and a personal profile.

## Features
- Create tasks with a date and time
- Local reminder notifications (allow notifications when Android asks)
- Mark tasks as completed
- Planner grouped by day
- Editable profile name
- Local persistent storage

## Build
Open the project in Android Studio with JDK 17 and Android SDK 35, or run:

```bash
gradle assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## GitHub Actions
Every push to `main` and manual workflow dispatch builds the Android debug APK. Download **iTime-Android-APK** from the completed workflow run's Artifacts section.
