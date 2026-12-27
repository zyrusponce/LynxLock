# LynxLock

Offline-first Android focus app. LynxLock blocks distracting apps during a study session and unlocks them only after you pass a closed-book assessment (80% or higher) on your own reviewer notes.

Built with Kotlin, Jetpack Compose, and Material 3. Dark theme only.

## Features

- Three lock-in modes: Normal (free exit), Timeout (locked switch with a 15–30 minute timer), and Deep Focus (locked until you pass).
- Three question types: define from memory, fill in the blank, and scenario check.
- Passing needs 80% or higher. A failed attempt starts a 60-second mini re-lock with the missed items.
- One Emergency Pass per week, guarded by a 60-second wait and a typed reason.
- Phone and SMS are always allowed.
- Export and import reviewers as JSON.
- Seeds two sample reviewers: "BSIT — SQL Joins & Normalization" and "OS — Process Scheduling".

## Status

This build is a frontend app with in-memory state and mock data. The accessibility service that blocks other apps is not implemented, so the block screen is available only from Settings → Blocked-app intercept → Preview. The Emergency Pass can be used from that preview screen. Its weekly reset is not implemented, so the Settings card is marked "Not in this build".

## Build

Needs JDK 17 or newer and the Android SDK with platform 36.

```bash
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## CI

The GitHub Actions workflow (`.github/workflows/build.yml`) builds the debug APK on every push to `main`, on pull requests, and on manual dispatch. It uploads the APK as the `lynxlock-debug-apk` artifact.
