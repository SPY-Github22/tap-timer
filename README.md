# Tap Timer

Lightweight Android floating overlay timer triggered by a double-tap.

## Features
- **Floating Draggable Dot**: Translucent mini handle (`SYSTEM_ALERT_WINDOW`) that stays out of the way over any app.
- **Double-Tap to Start**: Expands into a compact circular `MM:SS` timer with a pulsing/rotating ring, plays a short crisp chime, and records the start timestamp.
- **Double-Tap to Stop**: Stops counting, saves `(startedAtMillis, durationMillis)` to local Room storage, and shrinks smoothly away.
- **Session History**: View recorded sessions with date, start time, duration, and editable labels/tags.

## Build
```bash
./gradlew testDebugUnitTest assembleDebug
```
