# Tap Timer

Android Kotlin + Jetpack Compose app providing a floating double-tap circular overlay timer and Room-backed session history.

## Where things live

| Path | What it holds |
|---|---|
| `app/src/main/java/com/taptimer/app/data/` | Room entities, DAO, database, and repository |
| `app/src/main/java/com/taptimer/app/audio/` | Programmatic chime synthesizer and haptic helper |
| `app/src/main/java/com/taptimer/app/overlay/` | `OverlayService` foreground service and custom circular timer view |
| `app/src/main/java/com/taptimer/app/ui/` | Jetpack Compose screens, ViewModel, and Material 3 theme |
| `CONTEXT.md` | Build, verification, and module boundaries |
