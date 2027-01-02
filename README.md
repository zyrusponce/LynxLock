# LynxLock

Offline-first Android focus app. LynxLock blocks distracting apps during a study session and unlocks them only after you pass a closed-book assessment (80% or higher) on your own reviewer notes.

Built with Kotlin, Jetpack Compose, Material 3, Room, DataStore, and kotlinx.serialization. Dark theme only.

## Features

- Three modes: Normal Mode (no locks or blocked apps), Time Out Mode (timed cooldown lock, 15 minutes to overnight, unlocks at 00:00 and can be ended early), and Deep Focus Mode (strict timed lock with no early exit, snooze, or bypass until the timer finishes).
- Three question types: identification, fill in the blank, and scenario check (multiple choice). Passing needs 80% or higher with exact-count math.
- A failed attempt starts a 60-second monotonic mini re-lock with the missed items, then re-tests only those items.
- One Emergency Pass per rolling 7 days, guarded by a 60-second wait and a typed 20-word reason.
- Phone and SMS are always allowed, resolved from the system default dialer and SMS app.
- Reviewers, chunks, recall items, and session logs persist in Room. Active lock state persists in DataStore and survives process kills; a reboot guard clears stale locks.
- Real app blocking through an AccessibilityService that reads only the foreground package name, with a full-screen intercept overlay.
- A foreground service keeps Timeout, mini re-lock, and lock notifications on the monotonic clock.
- Export and import reviewers as versioned JSON (`schemaVersion = 1`).
- Seeds two sample reviewers: "BSIT — SQL Joins & Normalization" and "OS — Process Scheduling".

## Generate Quiz with AI (optional, online once)

Feed the Lynx can send clean note text to a Cloudflare Worker that holds the Groq API key. The Worker returns a strict JSON deck (title, chunks of 4–7 cards, each with 3 distractors and AI-written identification, fill-in-the-blank, and scenario questions). The review screen pre-fills the title and cards; after you tap **Save & Setup Lock-In**, the deck is stored in Room and all quizzes and lock-ins run offline.

Text is extracted on the phone first: TXT/MD, PDF (PDFBox), and images (ML Kit OCR). Notes must be 20–14,000 characters per generation.

The Worker `lynxlock-ai-proxy` is deployed at `https://lynxlock-ai-proxy.zyrusponce02.workers.dev` and holds the `GROQ_API_KEY` secret in Cloudflare. The URL is set in `gradle.properties`:

```properties
LYNXLOCK_AI_PROXY_URL=https://lynxlock-ai-proxy.zyrusponce02.workers.dev
```

To redeploy the Worker after a change:

```bash
cd worker/lynxlock-ai-proxy
npx wrangler login
npx wrangler secret put GROQ_API_KEY
npx wrangler deploy
```

See `worker/lynxlock-ai-proxy/README.md` for details. Without internet, only the Generate Quiz with AI button is disabled; manual `Term - Definition` entry still works.

## Setup

1. Install the debug APK.
2. Read the disclosure on first launch.
3. Go to Settings → Open accessibility settings and enable LynxLock.
4. Allow notifications on Android 13+ so the lock timer shows its ongoing notification.

## Build

Needs JDK 17 or newer and the Android SDK with platform 36.

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## CI

The GitHub Actions workflow (`.github/workflows/build.yml`) builds the debug APK on every push to `main`, on pull requests, and on manual dispatch. It uploads the APK as the `lynxlock-debug-apk` artifact.
