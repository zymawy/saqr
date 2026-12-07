# Installing Saqr on a Jetour G700

> **Use at your own risk.** Everything below changes how you use your car's head unit. You do it on your own decision and at your own risk. Saqr and its author (zymawy) accept no responsibility for any damage, lost data, warranty problems or other loss. Only do this while parked. Read the [Disclaimer](../README.md#disclaimer) first.

This guide takes a G700 from stock to Saqr running: turn on ADB once, then install Saqr from a computer.

## Thanks to essa.qa

The ADB setup in part 1 was worked out and first published by **Essa** in the E Launcher G700 guide: <https://essa.qa/elauncher/g700.php>. Thank you, Essa. The guide also has screenshots of every step and a code generator, so use it while it is online. This copy, written in Saqr's own words, keeps the steps available if that page ever goes away.

## What you need

- A laptop (macOS, Linux or Windows) with the Android platform tools (`adb`) installed.
- A **USB-A to USB-A** cable. With no USB-A port, use a USB-C OTG adapter.
- The car switched on, parked, with the head unit fully started.
- About 5 minutes.

## Part 1 - Turn on ADB (one time)

1. **Find your head unit's software version** in the car's settings (system / about). The steps differ for versions below and from **00.03.36**.
2. **Open the Phone app and dial the engineering code.**
   - Below 00.03.36: dial `*#20240730#*`.
   - 00.03.36 or newer: the code changes every hour and depends on the car's date and time. Get the current one from essa.qa's guide or its generator.
3. **A hidden menu opens, in Chinese.** Scroll down to **加密设置** (encryption settings, under **ENC开关**), tap it, then tap **进入加密设置**.
4. **Enter the unlock code.** This code is also tied to the car's date, time and software version. Take it from essa.qa's guide, with the car's clock set the way the guide says. If you see "wrong code", check that you picked the code for your version and that the car's clock matches.
5. **Plug in the USB cable first**, then turn on **ADB模式** (ADB mode).

Things to know:

- Every time you unplug and plug the cable back in, turn ADB mode off and on again.
- Apps you install this way do not show in the car's own app menu. Saqr gives you access to them.
- Once Saqr is set up, later installs can go over Wi-Fi ADB, so you rarely need the cable again.

## Part 2 - Build and install Saqr

Requirements on the computer: JDK 17 and the Android SDK (platforms 34-36). Gradle comes with the repository.

```sh
git clone https://github.com/zymawy/saqr.git
cd saqr
./gradlew test :app:assembleDebug

# Check that the car is visible over USB
adb devices

# Or over Wi-Fi once ADB is on (mDNS name Android.local; on some boots only a link-local IPv6 address works)
adb connect "[fe80::<car-id>%en0]:5555"

# Install Saqr and grant what it needs. Use the serial shown by `adb devices`.
scripts/install.sh "<serial>"
```

`install.sh` backs up first (if the `car` helper is present), installs Saqr, grants its permissions, and **adds** Saqr's accessibility service without removing the car's own services.

### Shizuku

Saqr uses [Shizuku](https://github.com/RikkaApps/Shizuku) (official release) for its shell helper: the two-finger swipe, the dashboard-bar app, and media and steering-wheel keys. Install the official Shizuku APK with `adb install`; Saqr then starts it by itself after every boot. From a computer you can also run:

```sh
scripts/shizuku-start.sh "<serial>"
```

## Undo

```sh
scripts/install.sh "<serial>" --uninstall
```

This removes Saqr and takes only Saqr's accessibility service out of the list. To turn ADB off, open the same hidden menu and switch **ADB模式** off.

## Troubleshooting

| Problem | Try |
|---|---|
| The hidden menu does not open | Check the software version and dial the matching code. |
| "Wrong code" on the unlock screen | The code depends on the car's date, time and version. Use the code for your version with the car's clock set as the guide says. |
| `adb devices` shows nothing | Unplug, turn ADB mode off, plug in, turn ADB mode on. Check it is a USB-A to USB-A cable. |
| `adb connect` fails over Wi-Fi | Use the link-local IPv6 address with `%en0` (your network interface), or reconnect with the cable. |
| Two-finger swipe does nothing | Shizuku is not running: run `scripts/shizuku-start.sh "<serial>"`. |
