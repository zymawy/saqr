# G700 car notes (probe 2026-11-27 18:17, read-only)

Raw output: `probe/20261127_181705/` (gitignored). Head unit `cheryidcpro`, Android Automotive 14 user build, Qualcomm hypervisor (QVM virtio input devices). Reached over Wi-Fi ADB at IPv6 (link-local) (mDNS `Android.local`; IPv4 <car-ipv4> port 5555 blocked).

## Verdict per feature

| Feature | Verdict | Evidence |
|---|---|---|
| A3 apps on Main 0 / Rear 4 / Roof 5 | **Works** (proven 11-12) | Car Screens did it |
| A3/A6 apps on display 2 (4032x284, the long bar behind the steering wheel) | **Works on the LEFT section (driver, behind the wheel, ~0-1300 px)**: only a small READY/P R N D/HEV overlay sits on top there. The centre/right is covered by the car's widgets (clock, incline, tires, battery %, compass). This left section is the 'cluster map' area in Thabthaba's photo | launch test 18:21 + owner's photo IMG_1856 |
| Display 3 (4032x284) | **No physical screen on this car.** Android renders to it (screencap shows the app) but the owner saw nothing on any screen with Fennec open there (18:3x). A video output reserved for an option this trim lacks. Hide it from the screen list | owner check in the car |
| A4 mirror | **Works** to Roof (proven); others same mechanism | Car Screens |
| A6 maps on the cluster | **No Android cluster display.** Only ids 0, 2, 3, 4, 5 exist; the instrument cluster runs outside Android (hypervisor side). Thabthaba's "cluster" is probably display 2 or 3 | `dumpsys display` |
| A7 sound per speaker / per screen | **Blocked for apps.** CarAudioService runs in *legacy mode* (no audio zones), occupant zones have no audio zone mapping | `audio.txt`, `occupant_zones.txt` |
| A1 Back/Home via AccessibilityService | **Possible, but enabling it needs `settings put secure enabled_accessibility_services`** (or a Settings UI page, if the car exposes one). The car already runs iFlytek's accessibility service | `a11y_settings.txt` |
| A5 split screen | **Unknown.** freeform/resizable globals are unset (null); needs an in-app test | `multiwindow.txt` |
| A8 wheel keys | **Arrive via CarInputService, not /dev/input** (getevent sees nothing). Owner test 18:34: 4 buttons logged as `KEYCODE_nullptr` (vendor, unmapped); a roller sends bursts of vendor codes 503 / 504 (504 burst coincided with volume step 5->6). System apps (InputManager listeners in autolink processes) consume them. Whether an AccessibilityService with filterKeyEvents sees them: **test at Saqr install** (log every keyCode) | logcat InputService/InputManager, `mNumKeyEventsDispatched` 20->60 |
| A11 voice commands | **No system speech recognizer** for apps. Needs an offline engine bundled in the app (e.g. Vosk, Arabic + English models) | `speech.txt` |
| B1 installer | System PackageInstaller present; session install from our app to be tested | `installer.txt` |
| D wallpaper | ImageWallpaper active on displays 0 and 5; WallpaperManager should work. Whether the Autolink launcher shows it: test | `wallpaper.txt` |
| C car data via CarPropertyManager | **Only 4 properties readable by a third-party app:** PERF_VEHICLE_SPEED, GEAR_SELECTION, NIGHT_MODE, INFO_DRIVER_SEAT. Fuel level, odometer, EV battery, coolant, outside temp, tires are NOT exposed (vendor props 0x214xxxxx need OEM permissions). Granted CAR_SPEED/CAR_ENERGY, rest ignored | app probe `app.saqr.probe` 18:22, installed then uninstalled |
| C fallbacks | Distance + route + altitude from GPS and integrated speed. Fuel and cost from fill-ups the user logs (liters + price at the pump). Logcat re-tested with the car READY (18:3x): no fuel/battery/odometer/temperature lines. Logcat fallback dropped | - |
| UX restrictions | Parked/idling: none. Moving: full restrictions (0xff), so heavy screens must hide/limit while driving on display 0 | `ux_restrict.txt` |

## Long bar: target = the MIDDLE (owner, 2026-11-27)
- Owner: the long bar behind the wheel is several screen areas; apps sent there (two-finger up) must land in the **middle** one, like Thabthaba's video (Google Maps navigating across most of the bar, car widgets gone, only the small car picture at the right end).
- Evidence so far: Android exposes the whole bar as ONE display (id 2, 4032x284, `dumpsys display`, `dumpsys input` viewport). Fennec launched there on 18:21 was visible on the left section; the centre/right was covered by `com.autolink.instrument` widgets (clock, incline, tires, battery %, compass).
- Open question: how the middle becomes free. Hypotheses, in test order:
  1. The instrument hides its widgets when a real app task is MOVED there (am display move-stack), not launched.
  2. A car setting (instrument / dash display style) turns the widgets off.
  3. The app must draw its content offset into the middle region (layout inside the 4032-wide window).
- Test on next car session (before building more): move Organic Maps live to display 2, screencap display 2 (physical id 4630946780669082115), photo from the seat; check `dumpsys window` for instrument windows on display 2 and their visibility; look at car Settings > display/instrument options (read-only, photo).
- **Test 1 result (2026-11-27 22:1x): FAIL.** Fennec moved live to display 2 with `am display move-stack 942 2` (works, app keeps running), but `com.autolink.instrument` keeps its window ABOVE the app (`dumpsys window`: Window #0 instrument, #1 fennec); clock/steering/tyres/battery/compass widgets still cover the centre. Next: decompiled ALNaviService (`docs/research_instrument_widgets.md`) to find what hides them.
- Connection note: on some boots the car has only a link-local IPv6; connect with `adb connect "[fe80::<car-id>%en0]:5555"`.
- Saqr default until confirmed: Driver strip = display 2, whole width; content placement decided by the test.

## Long bar layout, confirmed by owner photos IMG_1865-1868 (2026-11-27)
| Part | Content | Rule |
|---|---|---|
| LEFT ~0-1500 px | READY, P R N D, speed km/h, car image, fuel range (628 km), EV range (20 km), kW, ODO, ECO/HEV, door/4WD | MUST stay visible. Drawn by the cluster layer UNDER Android (Android's display 2 is transparent there: screencap shows black). Any opaque app on display 2 covers it. |
| MIDDLE ~1500-3450 px | 5 round widgets (clock, steering, tyres, battery %, compass) from com.autolink.instrument | App target. Widgets hidden only while an app is shown (broadcast status=2, restore 0). |
| RIGHT 3600-4032 px | date (clock/weather card) | optional; Saqr may draw its own |
| Separate small panel beyond the bar | mountain art | not display 2 |
Consequence: a full-width task on display 2 is WRONG (test 22:1x covered the driving numbers). The app must be confined to the middle region: shell-created virtual display (via Shizuku, like scrcpy --new-display) sized ~1950x284, task moved there, rendered by a Saqr overlay window on display 2 at x 1500-3450.

## Long bar app area: owner-approved default
Live demo 2026-11-27 (`tools/bardemo`, translucent activity on display 2, content placed in the region, widgets hidden with status=2): the driver saw the map with the driving numbers intact, then chose **x 2280-3450, width 1170, right-aligned**. The translucent full-screen window + content-in-region approach works on this car.

## Verified 2026-11-27/28 (on the car)
- Wheel: 4 buttons send vendor codes 501, 502, 503, 504 via CarInputService to car apps only; third-party apps never get them. Saqr reads them from the car log (`InputManager onKeyEvent keyCode = N Action = 0`, 3 identical lines per press, de-duplicated to one) through its shell helper. Verified one event per press.
- Media: `cmd media_session dispatch next|previous|play-pause` from shell controls the active session (SmartTube skipped to the next video).
- Shizuku autostart: Saqr connects to the car's own adbd on 127.0.0.1:5555 (survives reboot) and starts Shizuku; the car auto-accepts the debugging prompt (approved in 0.4 s). Cold-boot test still to do.
- Long-bar middle strip: Google Maps navigation survives Main <-> strip round trips (no relaunch) with the strip VD at density 240 + UHID multitouch (kernel binds hid-multitouch, config shows `finger`). Bar zoom 150% default gives more map.
- Close apps: force-stop via the shell works; Shizuku/MicroG/system/Saqr protected.

## Touch
Touch input exists only for displays 0 (Main), 4 (Rear), 5 (Roof) (`dumpsys input` viewports of the three QVM virtio touchscreens). Display 2 (long bar) has NO touch and is owned by `com.autolink.instrument`: anything Saqr shows there is display-only, controlled from Main or the wheel.

## Car facts seen on display 2
Plug-in hybrid: battery 30% shown with 'Save/Charge'. The car itself reads tire pressures (3.0/3.0/2.9/2.5 bar), incline angle and compass heading, so these exist in the vehicle bus; whether apps may read them is the app-probe test.

## Installed third-party packages
app.carscreens (10), com.plexapp.android, org.mozilla.fennec_fdroid, org.smarttube.stable.
