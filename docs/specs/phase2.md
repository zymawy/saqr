# Phase 2 task specs (dispatch after mockup approval + probe results)

Shared rules for every worker:
- Kotlin, Jetpack Compose, minSdk 34, targetSdk 34, package `app.mycar`. One app module `:app` plus pure-Kotlin modules where logic is testable without Android.
- Read docs/PLAN.md, docs/RECOVERED.md, docs/CAR_NOTES.md (probe results) first. A feature CAR_NOTES marks blocked is not built.
- Source files <= 500 lines. No new dependency without saying why in the commit body.
- Never run adb against a car or device. Build and unit tests on the Mac only.
- Done = `./gradlew :app:assembleDebug testDebugUnitTest lint` passes, evidence pasted in worker_done.

## T0 skeleton (codex, runs first, alone)
Gradle wrapper (Gradle 8.x, AGP 8.x, Kotlin 2.x, version catalog), `:app` with Compose + Material3, `:core` (pure Kotlin) and `:cardata` (pure Kotlin). App opens one empty Compose screen. Manifest declares the permissions from RECOVERED.md plus `ACCESS_FINE_LOCATION`, `REQUEST_INSTALL_PACKAGES`, `QUERY_ALL_PACKAGES`, `android.car.permission.CAR_SPEED`, `CAR_ENERGY`, `CAR_INFO`, `CAR_POWERTRAIN`, `CAR_EXTERIOR_ENVIRONMENT`. Add `android.car` via `useLibrary("android.car")`.

## T1 screens, sound, apps (codex #1) - A3-A7, A9, A11, B1-B4
- `DisplayRegistry`: discover displays, map ids to user names (defaults from CAR_NOTES), observe hot changes.
- `Launcher.launch(component, displayId)` from RECOVERED.md, result type instead of toast.
- `MirrorService` generalised to any target display.
- Split screen only if CAR_NOTES says multi-window works.
- Audio: per-display speaker choice through CarAudioManager / AudioManager zone APIs that CAR_NOTES shows are reachable; otherwise ship the UI disabled with the reason.
- Scenes: data model + executor (list of launch/mirror/audio steps).
- App manager: PackageInstaller session install from file/URL, phone-to-car transfer over local HTTP with a one-time QR token, update check against GitHub/F-Droid release feeds, uninstall for non-system packages only.
- Unit tests for scene executor, registry mapping, token check, update version compare.

## T2 car data (codex #2) - C1-C9, A10 data
- `:cardata` pure Kotlin: `TripDetector` (ignition/gear/speed -> trip start/stop), `FuelEventDetector` (level jump -> fill-up, noise tolerant), `CostCalculator`, `IdleTracker`, `DrivingStyle` (harsh accel/brake thresholds as config), `ServiceReminders`, distance from integrated speed when odometer unreadable.
- `:app` side: `CarDataSource` over CarPropertyManager for properties CAR_NOTES lists as readable, logcat fallback adapter behind an interface, Room database, CSV export.
- Unit tests with recorded sample streams for every detector (edge cases: stop-and-go traffic, engine idling, sensor noise, refuel while ignition on).

## T3 UI (agy) - A1, A2, A8 UI, A10 widget, C screens, D
Port the approved mockup to Compose: radial menu overlay (TYPE_APPLICATION_OVERLAY), edge-swipe strip, AccessibilityService for Back/Home/Close and key filtering, home/greeting, dashboard screens, settings incl. system toggles (off by default, confirm + undo text). Screens consume interfaces from T1/T2 with fakes until merged. Baseline profile for smooth start.

## Reviews
T1 reviewed by agy or claude, T2 by codex #1, T3 by codex #2. Fresh context, findings with file:line.
