# AGENTS.md - Saqr (app.mycar) for the owner's Jetour G700

Read this before touching anything. Details and evidence: `docs/CAR_NOTES.md`, `docs/PLAN.md` (Decisions), `docs/research_instrument_widgets.md`.

## IMPORTANT: the long bar = Android display 2

The long bar behind the steering wheel is ONE Android display (id 2, 4032x284 px, density 213, NO touch). It has three parts:

| Part | x (px) | What it shows | Rule |
|---|---|---|---|
| LEFT | ~0-1500 | READY, P R N D, speed, car image, fuel range km, EV range km, kW, ODO, ECO/HEV | **NEVER cover.** Drawn by the car's cluster layer UNDER Android; display 2 is transparent here. Any opaque window or full-width app on display 2 hides the driver's numbers. |
| MIDDLE | ~1500-3450 | 5 round widgets from `com.autolink.instrument` (clock, steering, tyres, battery %, compass) | **The only place Saqr puts an app.** Hide the widgets only while an app is shown: `am broadcast -a com.autolink.instrument.visible --ei status 2 -p com.autolink.instrument`; restore with `status 0`. In memory only, not persistent. |
| RIGHT | ~3602-4032 | Date / clock card | Optional; Saqr may draw its own while the clock is hidden. |

- A full-width app on display 2 is WRONG (tested 2026-11-27: it covered speed and ranges).
- "Send to the long bar" = the app confined to the middle (shell-created virtual display shown in a Saqr window on display 2 at x 1500-3450). If that is unavailable, do not move the app at all.
- **Owner-approved default (2026-11-27, live demo on the car): app area = x 2280-3450 (width 1170 = 3 widget slots), RIGHT-aligned to the end of the widget row.** Region numbers live in one place in code (`LongBarRegions`) and are user-adjustable in Settings; start may never go left of 1300. Alignment Left/Center/Right is a user setting. **Owner rule: the car's original widgets stay visible wherever the app is not** - draw the app in a Saqr overlay window above only its region instead of hiding all widgets (status=2 only as a fallback), plus a 'Show car info' toggle that restores the full original bar instantly.

## Long-bar implementation gotchas (verified on the car 2026-11-27)
- Overlay windows from a normal app on display 2 sit ABOVE the instrument widgets, but a window with FLAG_NOT_TOUCHABLE is capped at alpha 0.8 (Android anti-tapjacking) so widgets ghost through. Don't set NOT_TOUCHABLE on the strip window (display 2 has no touch anyway).
- Android's ICU regex rejects a bare `}` that JVM tests accept: escape every literal brace in shell-side regexes.
- Never complete a Deferred before assigning the state the awaiter reads (Main.immediate resumes inside complete()).
- Apps relaunch (and Google Maps loses its route) when moved to a display whose config differs in a way they don't declare. Google Maps (configChanges 0xc0004f83) does not handle density or touchscreen: the strip VD uses MAIN's density (240) and gets touchscreen=finger from a shell-created UHID multitouch device associated with the VD (kernel must bind hid-multitouch, check `logcat -b kernel`). Verified 2026-11-27: Maps navigation survives Main <-> strip round trips.
- Debug builds: `adb shell am broadcast -a app.mycar.DEBUG_STRIP -p app.mycar` runs the swipe-up path; logs under tag SAQR_GESTURE.

## Other screens
- 0 Main 2560x1440 (touch), 4 Rear 1920x480 (touch), 5 Roof 2880x1620 (touch). Display 3 exists in Android but has no visible screen on this car: hide it.
- Third-party apps can read only speed, gear, night mode, driver seat. No fuel, odometer, battery, temps, tyres.
- Sound per screen is impossible (car audio in legacy mode, no zones).

## Owner decisions that override defaults
- Move, not mirror. Two-finger swipe: UP = long bar middle, DOWN = Roof, LEFT = Rear, RIGHT = back to Main. Mirror only as an explicit choice.
- Floating button lives only outside Saqr, Thabthaba-style cluster, centre = Saqr mark. Long press never hides it.
- Driver side stays LEFT in Arabic.

## Car safety rules (owner's)
- Never touch system apps, flash, OTA/engineering menus, or driving functions.
- Check the car is not in use (`dumpsys media_session` PLAYING = 0) before anything visible.
- Agents other than the coordinator never run adb against the car.
- Connect: mDNS `Android.local`; on some boots only link-local works: `adb connect "[fe80::<car-id>%en0]:5555"`. After a car reboot run `scripts/shizuku-start.sh <serial>`.
