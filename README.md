TwinMindAssignment
==================

A production-ready voice recording app with transcription and summary generation. Built with Kotlin, Jetpack Compose, MVVM, Hilt, Room, WorkManager, and Coroutines/Flow.

## Features

### 1. Record Audio Robustly
- **Foreground service** with persistent notification (timer, status, pause/stop actions)
- **30-second audio chunks** with ~2-second overlap for speech continuity
- **Live updates on lock screen** - shows timer, status, and actions
- **Edge case handling:**
  - Phone calls - automatically pause/resume
  - Audio focus loss - pause when other apps take focus
  - Microphone source changes - Bluetooth/wired headset detection with notifications
  - Low storage detection - graceful stop before running out of space
  - Process death recovery - resumes transcription after app restart
  - Silent audio detection - warns if no audio detected after 10 seconds

### 2. Generate Transcript
- **Chunks transcribed as they're ready** (every 30 seconds)
- **Mock/OpenAI Whisper/Gemini support** (configurable via `ApiConfig`)
- **Room database** as single source of truth
- **Automatic retry** for failed transcriptions (retries ALL untranscribed chunks)
- **Chunks never lost** - preserved even if transcription fails

### 3. Generate Summary
- **Structured summary** with Title, Summary, Action Items, and Key Points
- **Simulated streaming** - UI updates progressively as summary is generated
- **Works in background** - continues even if app is killed (WorkManager)
- **Error handling** with specific messages and retry button

### 4. User Interface
- **Dashboard** - lists all recording sessions with status and timestamps
- **Recording screen** - prominent timer, status indicator, animated waveform, FAB controls
- **Summary screen** - displays streaming summary with 4 sections
- **100% Jetpack Compose** - modern, responsive UI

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

1. **Clone the repo:**
   ```bash
   git clone https://github.com/PhiNguyen357/TwinMindAssignment.git
   cd TwinMindAssignment
   ```

2. **Open in Android Studio** (Ladybug or latest)

3. **Build and run** on an emulator or device (Android 7.0+)

4. **Grant permissions** on first launch:
   - Microphone (required)
   - Notifications (Android 13+)

5. **Use the app:**
   - **Dashboard**: View all recording sessions or start a new recording
   - **Recording Screen**: Tap the FAB to start/stop recording
   - **Summary Screen**: View generated summaries with streaming updates

**By default, the app uses MOCK providers (no network, no API costs).**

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

```
app/src/main/java/com/example/twinmindassignment/
├── recording/
│   ├── RecordingService.kt          # Foreground service with edge case handling
│   ├── audio/AudioChunker.kt       # 30s chunks with 2s overlap
│   └── notifications/               # Persistent notifications with timer
├── data/db/
│   ├── entities/                    # Room entities (Session, Chunk, Transcript, Summary)
│   ├── dao/                         # DAOs with Flow observables
│   └── AppDatabase.kt               # Room database
├── work/
│   ├── TranscribeChunkWorker.kt    # Transcribe individual chunks
│   ├── RetryTranscriptionWorker.kt # Retry failed transcriptions
│   ├── FinalizeRecordingWorker.kt  # Process death recovery
│   └── GenerateSummaryWorker.kt     # Generate & stream summary
├── network/
│   ├── TranscriptionApi.kt          # Transcription API interface
│   ├── SummaryApi.kt               # Summary API interface
│   ├── openai/                      # OpenAI implementations
│   └── TranscriptionApiAdapter.kt   # Provider adapter pattern
├── ui/screens/
│   ├── DashboardScreen.kt           # List all sessions
│   ├── RecordingScreen.kt          # Recording UI with timer
│   └── SummaryScreen.kt             # Summary display with streaming
└── config/
    └── ApiConfig.kt                 # Provider toggles (MOCK/OPENAI/GEMINI)
```

Notes
-----

- **Mock by default** - The app uses MOCK providers for stable demo without API costs
- **Real APIs ready** - OpenAI Whisper and GPT implementations included, enabled via config
- **Reactive UI** - All data flows through Room → Flow → StateFlow → Compose
- **Background processing** - WorkManager ensures transcription/summary continue after app close
- **Edge cases handled** - Phone calls, audio focus, storage, process death, silence detection

Build & Release
---------------

### Debug Build (For Submission)
1. In Android Studio: **Build > Build Bundle(s) / APK(s) > Build APK(s)**
2. APK location: `app/build/outputs/apk/debug/app-debug.apk`

### Release Build (Optional)
- Enable minification in `build.gradle.kts`
- Add ProGuard keep rules for Hilt, Room, WorkManager
- Sign with keystore (see Android docs)

## Submission Deliverables

✅ **Android APK (Debug Build)** - Built and ready  
✅ **Public GitHub Repository** - [Repository Link](https://github.com/PhiNguyen357/TwinMindAssignment)  
✅ **Screen Recording** - Demonstrates full app flow

## Testing Checklist

- [x] Record audio for 30+ seconds
- [x] Receive phone call during recording (pauses automatically)
- [x] Navigate away and return (recording continues)
- [x] Stop recording and verify chunks saved
- [x] View transcript segments appearing as chunks finish
- [x] View summary with streaming updates
- [x] Kill app during summary generation (resumes on restart)

## License

This project is provided for assignment/demo purposes.

