# Tap Timer — Context & Verification

## Inputs
- `README.md`
- `app/build.gradle.kts`

## Process
1. `data/` persists `TimerSession(id, startedAtMillis, durationMillis, label)` via Room.
2. `audio/` plays a short synthesized chime on `USAGE_MEDIA` and optional vibration on timer start.
3. `overlay/` runs a `specialUse` Foreground Service managing a draggable `WindowManager` overlay with idle dot, running circular timer, and shrink-away animation.
4. `ui/` manages `SYSTEM_ALERT_WINDOW` / `POST_NOTIFICATIONS` permissions, overlay controls, and editable session history.

## Outputs
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`

## Check
```bash
./gradlew testDebugUnitTest assembleDebug
```
