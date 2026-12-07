# Recovered from Car Screens 0.5.3

Source: a local backup of our own earlier APK `app.carscreens` (sha256 `25b833ca…b2b76`), decompiled with jadx. Original was Kotlin, about 1,190 lines, minSdk 30, targetSdk 34.

## What it did and how (proven working on the car on 2026-11-12)

| Piece | Mechanism |
|---|---|
| Launch app on a screen | `Intent(MAIN).addCategory(LAUNCHER).setComponent(c).addFlags(FLAG_ACTIVITY_NEW_TASK)` + `ActivityOptions.makeBasic().setLaunchDisplayId(id)`. Failure is a `RuntimeException`, caught and shown as a toast |
| Screen list | `DisplayManager.getDisplays()`, labelled Main (0), Rear (4), Roof (5) |
| App list | Launcher-category activities from `PackageManager`, sorted by label |
| Floating button | `FloatingButtonService`, `TYPE_APPLICATION_OVERLAY` view via `WindowManager`; tap opens MainActivity on display 0 |
| Mirror to Roof | `MirrorService` (foreground, type mediaProjection). `MediaProjectionManager.createScreenCaptureIntent()` once, then `createVirtualDisplay("CarScreensMirror", w, h, 240, flags=16, surface)` into a `SurfaceView` added on display 5 via `createDisplayContext(roof).createWindowContext(TYPE_APPLICATION_OVERLAY=2038)`. Resizes on `surfaceChanged` |
| Boot start | `BootReceiver` on `BOOT_COMPLETED` restarts the floating button |
| Crash safety | `CrashGuard` |

## Permissions it used
`SYSTEM_ALERT_WINDOW` (granted from the Mac with appops), `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `FOREGROUND_SERVICE_MEDIA_PROJECTION`, `RECEIVE_BOOT_COMPLETED`, `POST_NOTIFICATIONS`.

## Carry over to MyCar
- The launch call and the overlay-window-on-another-display trick are the base for A3, A4, A6.
- The mirror needs the screen-capture consent once per session. Keep that, make targets any display, not only 5.
- Hardcoded ids (4, 5) move to a discovered display map with your own names.
