# Tap Timer

Lightweight Android floating overlay timer triggered by a double-tap.

## Features
- **Invisible Edge Hotzone**: Completely invisible strip along the right screen edge (`SYSTEM_ALERT_WINDOW`) so nothing clutters your screen.
- **Double-Tap to Start**: Pops up a large centered circular `MM:SS` timer with a pulsing/rotating ring, plays a short crisp chime, and records the start timestamp.
- **Double-Tap to Stop**: Double-tap the centered circle to stop counting, save `(startedAtMillis, durationMillis)` to local Room storage, and shrink smoothly away.
- **Session History**: View recorded sessions with date, start time, duration, and editable labels/tags.

## Build
```bash
./gradlew testDebugUnitTest assembleDebug
```
