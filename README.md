TwinMindAssignment
==================

A minimal voice recording app with transcription and summary generation built with Kotlin, Jetpack Compose, MVVM, Hilt, Room, WorkManager, and Coroutines/Flow.

Features
--------

- Foreground audio recording service with 30s chunking and ~2s overlap
- Robust handling: audio focus, calls, low storage, silence detection
- Transcription pipeline (mock by default), chunks processed as they’re ready
- Summary generation (mock by default) from transcript stored in Room
- Clean Compose UI: single Recording screen with in‑app timer, status, and a Summary screen

Tech Stack
---------

- UI: Jetpack Compose
- Arch: MVVM + Repository
- DI: Hilt
- DB: Room
- Background: Foreground Service + WorkManager
- Async: Kotlin Coroutines + Flow

Requirements
------------

- Android Studio Ladybug / latest
- minSdk 24, targetSdk 35

Getting Started
---------------

1. Clone the repo and open in Android Studio.
2. Build and run on an emulator or device (Android 7.0+).
3. On first launch, grant microphone (and notifications on Android 13+) permissions.
4. Press the round FAB to start/stop recording.
5. Tap “Go to Summary” to see the generated summary for the session.

By default, the app uses MOCK providers (no network, no cost).

Switching to Real APIs (Optional)
---------------------------------

- Open `app/src/main/java/com/example/twinmindassignment/config/ApiConfig.kt`
- Set:
  - `TRANSCRIPTION_PROVIDER = Provider.OPENAI`
  - `SUMMARY_PROVIDER = Provider.OPENAI`
- Add your API key securely (see below). Beware of rate limits. The app includes throttling and staggered enqueues, but 429s may still occur on free tiers.

API Keys (Security)
-------------------

DO NOT commit API keys. Use one of these approaches:

- local.properties (recommended during development)
- CI environment variables + BuildConfig
- Secrets manager/Keystore for production

This repo’s `.gitignore` excludes:
- `local.properties`
- `API_SETUP.md` (if you keep instructions or keys there)

Project Structure
-----------------

- `recording/` – Foreground service, audio chunker, notifications
- `data/db/` – Room entities, DAOs, database
- `work/` – WorkManager workers: transcribe, retry, finalize, generate summary
- `network/` – API definitions and adapters (mock + OpenAI-ready)
- `ui/screens/` – Compose screens + ViewModels
- `config/ApiConfig.kt` – Provider toggles and API endpoints

Notes
-----

- The app intentionally uses MOCK providers for a stable demo.
- Real API calls are implemented behind adapters and can be enabled by config.
- Summary and transcript are persisted in Room; UI observes via Flow.

Build & Release
---------------

- Debug: Build > Rebuild Project, then Run
- Release (optional): enable minify and add keep rules for Hilt/Room/WorkManager

License
-------

This project is provided for assignment/demo purposes.

