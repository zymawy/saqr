# Saqr - launcher for the Jetour G700

Saqr is an Android Automotive 14 app for the Jetour G700 head unit (Chery `cheryidcpro`, Autolink gen4). It draws a floating launcher over the car UI, moves apps between the car's screens, puts an app in the middle of the dashboard bar while keeping the driver's numbers visible, and records trips and fill-ups. It does not replace the car's launcher, system apps or settings.

![Saqr home on the main screen (design mockup)](mockup/shots/01-home.png)

## What it does

| Feature | How |
|---|---|
| Floating Saqr button over every app (Thabthaba-style cluster, glass ring, app bubbles, idle fade) | App overlay window |
| Two-finger swipe moves the app in front: up = dashboard bar, down = roof, left = rear, right = back to Main | Raw touch read by a shell helper (Shizuku) |
| App in the middle of the dashboard bar; speed, fuel and EV range, ODO and gear stay visible | Shell virtual display + overlay window on display 2 |
| Google Maps keeps its route when moved | Strip display at Main's density + virtual multitouch device |
| Bar zoom 100 / 150 / 200 % | Larger virtual display scaled into the bar |
| Close apps, Running apps, Close all | Shell force-stop; system apps, Shizuku and MicroG protected |
| Media buttons and 4 steering-wheel buttons (codes 501-504) | Shell media dispatch; wheel presses read from the car's input log |
| Install apps from USB, URL, or phone over a one-time QR link | PackageInstaller sessions |
| Trips, fuel log, cost, idle, service reminders | Speed and gear from the car, fill-ups entered by hand |
| English and Arabic, driver side kept on the left | Compose UI |

![Floating Saqr launcher](mockup/shots/01b-home-menu-open.png)

## Screens on this car

| Display | Size | Use |
|---|---|---|
| 0 Main | 2560x1440, touch | Saqr, apps |
| 2 Dashboard bar | 4032x284, no touch | Left: car's driver numbers (never covered). Middle: Saqr app area. Right: date |
| 4 Rear panel | 1920x480, touch | Apps |
| 5 Roof | 2880x1620, touch | Apps, Kids scene |

Full findings with evidence: [`docs/CAR_NOTES.md`](docs/CAR_NOTES.md). Rules every agent follows: [`AGENTS.md`](AGENTS.md).

## Enabling ADB on the G700

Saqr is installed over ADB, so the head unit's ADB mode has to be on once. These steps come from essa.qa's E Launcher guide, which has screenshots of each step: <https://essa.qa/elauncher/g700.php>.

**1. Open the Phone app and dial the engineering code** (`*#20240730#*` below firmware 00.03.36; the newer code changes every hour, use the guide's generator).

**2. In the hidden menu open 加密设置 (encryption settings), then 进入加密设置.**

**3. Enter the code for the car's current date and time.**

**4. Turn on ADB模式 (ADB mode).** Plug the USB cable in before enabling it; after replugging, toggle ADB mode off and on.

## Build and install

Requirements: JDK 17, Android SDK (platforms 34-36). Gradle comes from the wrapper.

```sh
./gradlew test :app:assembleDebug lint
# Connect to the car (mDNS name Android.local; on some boots only link-local works)
adb connect "[fe80::<car-id>%en0]:5555"
scripts/install.sh "<serial>"          # backup, install, permissions, accessibility (appends, never replaces)
scripts/install.sh "<serial>" --uninstall
```

Shizuku (official release, RikkaApps) gives Saqr's helper shell rights. Saqr starts it by itself after every boot through the car's local ADB; `scripts/shizuku-start.sh <serial>` does it from a Mac.

Debug builds accept `adb shell am broadcast -a app.mycar.DEBUG_STRIP -p app.mycar` (send to the bar; `--ez back true`, `--ez running true`, `--es close <pkg>`, `--es media NEXT`) for testing without touching the screen.

## Layout

```
app/        Compose UI, overlay, platform and shell layers (Kotlin)
core/       Pure Kotlin logic: screens, scenes, gestures, long-bar regions, close policy, wheel keys
cardata/    Pure Kotlin trip, fuel, cost, idle and service logic
mockup/     Clickable HTML mockup and screenshots
tools/      Car probe, bar demo, Google Maps build notes, playback POC
docs/       Plan, car notes, research, APK reviews
scripts/    probe.sh, install.sh, shizuku-start.sh
```

## Safety

Never touches system apps, flashing, OTA or engineering menus beyond enabling ADB, or driving functions. Checks the car is not in use before anything visible. Jetour, Chery and their logos are trademarks of their owners. Saqr is an independent project, not affiliated with or endorsed by them.

## License

MIT, see [`LICENSE`](LICENSE).
