# Plan: your G700 app (v2)

Date: 2026-11-27. Status: Phase 0 (no car needed) and the mockup start now. Nothing on the car is touched until you OK each command.

## Goal
An app that makes the car feel like yours. It installs and manages apps, moves them across screens, controls where sound plays, records every trip and every riyal spent, and shows it on a home that you set up. It runs on top of the stock car UI. The car's launcher, system apps and drive functions stay as they are.

## What I already know about this car (from the 11-12 backup)
- Head unit: Chery `cheryidcpro`, Autolink gen4, Qualcomm, Android Automotive 14, build 2025-12-04, Gulf SKU (`ww`).
- Screens:

  | id | Size | Today |
  |---|---|---|
  | 0 | 2560x1440 | Main |
  | 2, 3 | 4032x284 each | Long thin strips. Probably the dash bar, to confirm on the car |
  | 4 | 1920x480 | Rear panel |
  | 5 | 2880x1620 | Roof |
  | 1 | not listed | Probably the cluster, which is private. To confirm |

- Factory apps worth using: a dashcam/DVR (`com.hikvision.cheryautomobile`), a surround camera service, a second-row HVAC app, a Pilgrimage app, a T-Box (connected car) service, Huawei car video.

## Features

### A. Home and control (daily use)
| # | Feature | Car check needed |
|---|---|---|
| A1 | Radial floating menu: Back, Home, Close, pinned apps, send to screen | AccessibilityService allowed? |
| A2 | Edge swipe opens your app grid | - |
| A3 | Move any app to Main / Rear / Roof / strips, one tap or drag | Strips 2-3: can apps run there? |
| A4 | Mirror main to any screen | - |
| A5 | Split screen, two apps | Multi-window allowed? |
| A6 | Maps on the cluster / dash strip | Cluster id and access |
| A7 | **Sound control:** pick which speakers each screen's app plays from (e.g. roof cartoon in rear speakers only, driver keeps navigation) | Audio zones exposed to apps? |
| A8 | Steering wheel keys mapped to your actions | Key events visible? |
| A10 | **Cluster pack:** map, engine temp, cabin + outside temp, battery and range on the cluster screen | Cluster access + car properties |
| A11 | **Voice commands:** open app X on screen Y, start scene, read trip cost | On-device speech recognizer available? |
| A9 | **Scenes:** one tap sets several things. "Kids": cartoon on roof, sound to rear. "Trip": maps on strip, music main | - |

### B. App manager
| # | Feature | Car check needed |
|---|---|---|
| B1 | Install APKs from a USB stick, a URL, or your phone (scan a QR on the car, send from phone over Wi-Fi) | Installer session API allowed? |
| B2 | Update check for installed apps (GitHub / F-Droid releases) | - |
| B3 | Uninstall, clear data, permissions, for sideloaded apps only, never system apps | - |
| B4 | Backup and restore your apps + settings to USB | - |

### C. My car dashboard (records, stays on the car)
| # | Records | Source |
|---|---|---|
| C1 | **Trips**, auto start/stop with ignition: distance, time, avg/max speed, idle time, route map, elevation gain | Car speed, gear, ignition, GPS |
| C2 | **Fuel log:** detects a fill-up from the fuel level jump, asks the price once, you set the default SAR/L for 91/95 | Fuel level |
| C3 | **Cost:** per trip, week, month, cost per 100 km | C1 + C2 |
| C4 | **Idle tracker:** time and fuel burned parked with the engine on (A/C in summer heat) | Speed + fuel |
| C5 | **Health:** tire pressures, coolant, outside temp, 12V battery, warning history | Car properties, logcat fallback |
| C6 | **Service reminders** by km or date, your own intervals (oil, tires, filters) | Odometer |
| C7 | **Driving style:** harsh acceleration and braking counts per trip | Speed changes |
| C8 | **Off-road page:** pitch, roll, altitude, 4WD mode, if the car exposes them | Car properties |
| C9 | Export to CSV; phone sync later | - |

Note: if the G700 here is the plug-in hybrid version, C1-C3 also track electric vs fuel km and charging sessions. Phase 0 checks for battery properties.

### D. Personal
- Name your car. Its name and your own photo of it on the home and the menu.
- Greeting on start, with outside temp and fuel range.
- Theme colour, menu side (left/right), icon size, everything configurable.
- **System toggles, off by default, you switch them on:** brightness, clock sync, ADAS voice mute, pedestrian alert sound. Each one asks for confirmation and shows how to undo. I'd still advise leaving ADAS mute and pedestrian sound off: those are safety features, and the pedestrian sound is for people outside the car.

### Ideas after v1
Dashcam clip viewer (factory DVR app), iPhone companion, Qibla and prayer times on the strip, microG for Google Maps/Waze.

## Matches the Thabthaba quote (2026-11-27)
Their paid G700 package: Dashboard app (install/update apps, voice commands, cluster + rear control), YouTube, Waze, Google Maps, OsmAnd/Organic Maps, cluster pack (map, engine temp, cabin/outside temp, battery/range), rear screen send + mirroring. All covered above (A3-A11, B1-B2). Their Hydra TV is resold TOD/Shahid/Netflix content, out of scope.

## Decisions
- 2026-11-27: app name is **Saqr / صقر** (app title, icon label, default car nickname). Package id stays app.mycar.
- 2026-11-27: radial menu has two styles, user-selectable in Settings: **Compact** (default; Thabthaba-like cluster: Back/Home/Close/Brightness ring around the center button, pinned apps in one horizontal row, glass translucent circles, no labels, still >=64dp) and **Labeled** (current vertical arc with text pills).
- 2026-11-27: floating button can be hidden/shown. Hide: long-press button (confirm sheet shows how to restore), Hide item in menu, optional idle auto-fade to a thin edge tab. Show (user picks in Settings, default = corner double-tap + edge swipe): double-tap an invisible ~48px corner hotspot (corner selectable), edge swipe, steering-wheel key (if probe allows), Saqr notification action (always on). Optional auto-hide: full-screen video, or speed above a user threshold. A whole-screen tap listener is not possible without blocking touches.
- 2026-11-27: **Gesture send** (like Thabthaba): two-finger swipe on Main moves the foreground app: up -> Driver strip (display 2), down -> back to Main, left/right -> Rear/Roof; all mappable in Settings. Via our AccessibilityService observing touchscreen motion events (API 34 observed sources, non-blocking). Fallback if the car blocks it: two-finger tap on the Saqr button / wheel key.
- 2026-11-27: Kids scene = cartoons on the **Roof** (display 5) only; no audio step (car has no audio zones).
- 2026-11-27: the floating button lives ONLY outside Saqr, as the system overlay over the car home and all apps (Thabthaba-style). No in-app floating button; Saqr pages use a top nav bar.
- 2026-11-27: Gestures: two-finger UP=Driver strip, DOWN=Roof, LEFT=Rear, RIGHT=back to Main. Mirror only as an explicit choice (launcher item + Move screens), like Car Screens.
- 2026-11-27: **Move, not mirror.** Sending an app to another screen moves it (live via Shizuku) and frees Main. Mirror is a secondary option in Move screens only.
- 2026-11-27: driver side stays LEFT in every language (left-hand-drive car). Arabic flips text and reading order only; the floating menu, edge swipe, and Driver/Passenger A/C positions do not move.

## UX bar
- Touch targets at least 64 dp. Labels or clear icons everywhere.
- Spring animations. On the car, 0 frames over 16 ms when the menu opens or closes, and under 300 ms from tap to app on screen (`dumpsys gfxinfo`, read-only).
- Dashboard cards readable at a glance. Detail views only when parked.
- A clickable mockup at the main screen's real size (2560x1440) is approved by you before any Kotlin.

## Who does what
You talk only to me. I hand parts to two other AI coding agents and check their work.

| Agent | Builds | Touches the car? |
|---|---|---|
| **Me (Claude)** | Coordinator: plan, merges, review, every adb command, reports to you | Yes, the only one |
| **agy** | Everything you see: mockup, menu, edge swipe, home, dashboard screens, settings (A1, A2, D, C screens) | No |
| **codex #1** | Screens and sound: A3-A9, B1-B4 | No |
| **codex #2** | Car data: trip engine, fuel/cost logic, health, local database (C1-C9 logic) | No |

Each agent works on its own branch. A different agent reviews it before merge. Nobody approves their own work.

## Phases
**Phase 0 - groundwork (me, starting now)**
1. New repo `MyCar`.
2. Recover the old Car Screens logic by decompiling our own APK backup (`app.carscreens` 0.5.3).
3. When the car is connected, read-only probes: cluster and strip displays, AccessibilityService, multi-window, audio zones, wheel keys, readable car properties (speed, fuel, odometer, gear, tires, battery, pitch/roll), installer session API.
4. Results go to `docs/CAR_NOTES.md`. Anything the car blocks is marked with the evidence, and I tell you.

**Phase 1 - design (agy, starting now)**
Clickable mockup: home with the radial menu, app grid, screen mover, sound control, trip dashboard, settings. **Gate: you approve the look.**

**Phase 2 - build (after Phase 0 + 1, parallel)**
agy UI, codex #1 screens/sound/apps, codex #2 car data. Done means it builds, tests pass, lint is clean, files are under 500 lines.

**Phase 3 - integrate (me)**
Merge, cross reviews, security pass (overlay, accessibility and install permissions are powerful), one signed APK.

**Phase 4 - on the car (me, with you)**
Car parked, nothing playing. Backup first. I show each install and grant command, you OK it. Test every feature on every screen, then screenshots and frame numbers.

## Risks
- **HIGH: the car may block parts.** Audio zones, cluster, split screen, accessibility, wheel keys and the installer can all be locked. Phase 0 checks each one before build time goes in. A blocked feature comes back to you with the evidence and a fallback.
- **HIGH: car data permissions.** Odometer, tires and engine data are often system-only on Android Automotive. Fallbacks: compute distance from speed, read logcat (needs the `READ_LOGS` grant, which needs your OK).
- **MEDIUM: new signing key.** The old source and key are gone, so the old Car Screens is uninstalled before v2 goes on.
- **MEDIUM: firmware updates** can remove sideloaded apps. The repo plus B4 backup covers reinstalling.
- **LOW: ADB stays on.** A dealer can see it.

## Still open
- App name: you pick in settings, the car's name is shown. Repo codename `MyCar` until you choose.
