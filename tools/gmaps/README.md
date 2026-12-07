# Google Maps for the GMS-less head unit

Built 2026-11-27 on the Mac. Nothing here was installed or tested on the car.
Background and risks: [docs/research_google_maps_no_gms.md](../../docs/research_google_maps_no_gms.md).

Everything binary is in `out/` (gitignored). The keystore and its password never leave `out/`.

## Files in `out/`

| File | Package | Version (code) | Bytes | Signing cert SHA-256 |
|---|---|---|---|---|
| `microg/microg-7.3.0-icon-arm64-v8a.apk` | `app.revanced.android.gms` | 7.3.0 (255070304) | 45648640 | `0b6c9515...4343e7` (MorpheApp) |
| `microg/microg-7.4.0-icon-arm64-v8a.apk` | `app.revanced.android.gms` | 7.4.0 (255070319) | 45927168 | `0b6c9515...4343e7` (MorpheApp) |
| `maps-automotive-26.10.120003.E-patched-0.2.0-saqr.apk` | `app.morphe.android.apps.maps.automotive` | 26.10.120003.E (1068833413) | 72850278 | `c763eb58...29ae44` (ours) |
| `maps-phone-26.43.05-patched-1.5.0-saqr.apk` | `app.morphe.android.apps.maps` | 26.43.05.1002020710 (1068844719) | 163294741 | `c763eb58...29ae44` (ours) |
| `input/maps-automotive-26.10.120003.E-1068833413.apk` | `com.google.android.apps.maps` | 26.10.120003.E (1068833413) | 109141202 | `1975b2f1...2afa00` (Google) |
| `input/maps-phone-26.43.05.1002020710-1068844719.apk` | `com.google.android.apps.maps` | 26.43.05.1002020710 (1068844719) | 304397539 | `f0fd6c5b...60db83` (Google) |
| `morphe/morphe-desktop-2.4.0-all.jar` | | 2.4.0 | 48905913 | |
| `patches/automotive/patches-0.2.0.mpp` | | 0.2.0 | 1065887 | |
| `patches/phone/patches-1.5.0.mpp` | | 1.5.0 | 496722 | |
| `saqr-maps.keystore`, `KEYSTORE.txt` | | | | alias `saqr-maps`, RSA 4096, valid to 2056 |

Both patched APKs are arm64-v8a only (other ABIs stripped), min SDK 29, label "Maps".
`out/build/` holds the Morphe logs and result JSON of both runs.

## Full digests

Signing certificates (SHA-256):

- MorpheApp (MicroG-RE): `0b6c9515afb195fac59601696ba0a7907a0b217ccf720b43148427ccf64343e7`
- Ours (`saqr-maps.keystore`, `CN=Saqr Maps, O=MyCar`): `c763eb5812adfacd7bdca4c35da9861f00fdccb7257ec5bf337771604d29ae44`
- Google, Maps Automotive input: `1975b2f17177bc89a5dff31f9e64a6cae281a53dc1d1d59b1d147fe1c82afa00`
  (SHA-1 `58e1c4133f7441ec3d2c270270a14802da47ba0e`), rotated for SDK 33+ to
  `d22cc500299fb22873a01a010de1c82fbe4d061119b94814dd301dab50cb7678`
- Google, phone Maps input: `f0fd6c5b410f25cb25c3b53346c8972fae30f8ee7411df910480ad6b2d60db83`
  (SHA-1 `38918a453d07199354f8b19af05ec6562ced5788`), rotated for SDK 33+ to
  `7ce83c1b71f3d572fed04c8d40c5cb10ff75e6d87d9df6fbd53f0468c2905053`

File SHA-256:

```
c0007dd1c70e0e9532daffdd16a84670779abfeeaf3a62802e5af5bdb3798962  microg/microg-7.3.0-icon-arm64-v8a.apk
5587ec2b2fe8738ea92bd04a9e54588059d6e3558add0fe7e0c7e1c7ac908cc9  microg/microg-7.4.0-icon-arm64-v8a.apk
5c6f0b796e0956ce12eae33f438b41d5e0de2bf4a829c47dcb70c208a2a15e1d  maps-automotive-26.10.120003.E-patched-0.2.0-saqr.apk
faaa3cb910954e919ddd2788d34ca2841c847ed845cdb57ece9cb93962755a48  maps-phone-26.43.05-patched-1.5.0-saqr.apk
03ff2f0fffe542a210ac919b48f7ffd52bd6024c69f9f550c5b9bfc652c577df  input/maps-automotive-26.10.120003.E-1068833413.apk
81506a2c54fc9a8faca34c18af7619d9c9d26cbfbe799b66884a59ac17791004  input/maps-phone-26.43.05.1002020710-1068844719.apk
d5f75c05e6c84731dc18faa658810a3ed49ab32d60b756da8503432e78cf1477  morphe/morphe-desktop-2.4.0-all.jar
43b6dec60b64d2b891d9141a063f1a8fe504ca479ba1bc0e8aa0eae62601607c  patches/automotive/patches-0.2.0.mpp
2547c65893132563bbf8f3cf49a1e80ff769091b5d347af4f57052aa6be97d0f  patches/phone/patches-1.5.0.mpp
```

## What was verified, and against what

- **MicroG-RE**: downloaded with `gh release download` from `MorpheApp/MicroG-RE`. The cert of both
  APKs equals the fingerprint in that repo's README. The 7.4.0 file hash equals the asset digest
  GitHub lists. 7.4.0 is the latest release; 7.3.0 is the version both patch bundles were tested
  with. Same key, so 7.3.0 upgrades to 7.4.0 with `adb install -r`.
- **Morphe Desktop 2.4.0** and both **`.mpp` bundles**: from GitHub releases; hashes equal the
  release asset digests, and the `.mpp` hashes equal the ones in the release notes.
- **Maps Automotive input**: APKMirror, the single 26.10.120003.E variant (arm64-v8a + x86_64,
  version code 1068833413, the exact build the patch names). File hash equals the one on the
  APKMirror page. `apksigner verify` passes; the v3 lineage starts at `1975b2f1...`. That digest
  is Google's: it is the `signatures` value in the patch repo's `patches-list.json`, it is in
  Google's own AndroidX car host allowlist (`car/app/app/src/main/res/values/config.xml`), and
  its SHA-1 is `GOOGLE_LEGACY_KEY` in microG's `PackageUtils.java`.
- **Phone Maps input**: APKMirror, 26.43.05.1002020710 standalone APK (universal, nodpi), the
  version `gmaps-patches` 1.5.0 was tested on. File hash equals the APKMirror page. The lineage
  starts at `f0fd6c5b...`, the Google apps certificate (`GMS_PACKAGE_SIGNATURE_SHA1` in microG).

## How the patched APKs were built

Java 25 (Temurin). Run from `out/`. Morphe wrote unsigned APKs; `apksigner` signed them.

```sh
J=/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home/bin/java
BT=~/Library/Android/sdk/build-tools/36.1.0
M=morphe/morphe-desktop-2.4.0-all.jar

# Path 1: Maps Automotive, default patch set (all but "Android 9 (API 28)")
$J -jar $M patch -p patches/automotive/patches-0.2.0.mpp --unsigned --striplibs=arm64-v8a \
  -o build/maps-automotive-unsigned.apk input/maps-automotive-26.10.120003.E-1068833413.apk

# Path 2: phone Maps, default patch set
$J -jar $M patch -p patches/phone/patches-1.5.0.mpp --unsigned --striplibs=arm64-v8a \
  -o build/maps-phone-unsigned.apk input/maps-phone-26.43.05.1002020710-1068844719.apk

# Sign (password in KEYSTORE.txt). zipalign -c -p 4 passed on both, so no realign.
export PW='<from KEYSTORE.txt>'
cp build/maps-automotive-unsigned.apk maps-automotive-26.10.120003.E-patched-0.2.0-saqr.apk
$BT/apksigner sign --ks saqr-maps.keystore --ks-key-alias saqr-maps \
  --ks-pass env:PW --key-pass env:PW maps-automotive-26.10.120003.E-patched-0.2.0-saqr.apk
```

Applied, Path 1: 3D buildings, BYD GPS interval, BYD battery (EV), BYD location flicker fix,
BYD navigation volume, Floating Maps window, Home and Work shortcuts, Navigation speech, Send to
car, Google Maps Automotive for MicroG-RE. No failed patches. The BYD patches check
`Build.MANUFACTURER`/`BRAND`/`MODEL` for "BYD" at runtime, so they stay idle on the Jetour. To
leave one out, add `-d "<patch name>"` and rebuild.

Applied, Path 2: Google Maps for MicroG-RE, Device certification fix, Navigation speech and TTS
startup. No failed patches.

## Install order

`O=$REPO/tools/gmaps/out`. Get approval before each install.

```sh
# 0. Pre-checks. Expect arm64-v8a, 4096, and no gms/maps package.
adb shell getprop ro.product.cpu.abilist
adb shell getconf PAGESIZE
adb shell pm list packages | grep -i -E 'gms|maps'
adb shell pm list packages -f > before.txt

# 1. MicroG-RE 7.3.0 first (the tested version). -g grants runtime permissions.
adb install -g $O/microg/microg-7.3.0-icon-arm64-v8a.apk
adb shell dumpsys deviceidle whitelist +app.revanced.android.gms
adb shell monkey -p app.revanced.android.gms -c android.intent.category.LAUNCHER 1
#    On the screen: sign in (secondary Google account), set location to "Allow all the time",
#    turn on Cloud messaging, keep Device registration on.

# 2. Path 1: Maps Automotive
adb install -g $O/maps-automotive-26.10.120003.E-patched-0.2.0-saqr.apk
adb shell monkey -p app.morphe.android.apps.maps.automotive -c android.intent.category.LAUNCHER 1

# 3. Only if Path 1 fails at runtime: Path 2, phone Maps (installs beside Path 1)
adb install -g $O/maps-phone-26.43.05-patched-1.5.0-saqr.apk

# If MicroG-RE 7.3.0 cannot sign in: upgrade in place
adb install -r -g $O/microg/microg-7.4.0-icon-arm64-v8a.apk
```

Rollback:

```sh
adb uninstall app.morphe.android.apps.maps.automotive
adb uninstall app.morphe.android.apps.maps
adb uninstall app.revanced.android.gms
```

## Cautions

- **Do not give Maps ADB access.** The automotive patch contains an ADB client (`CarAdb.java`).
  Its "Do it now" button connects to `127.0.0.1:5555` and makes Android ask "Allow USB
  debugging?". Decline it. Step 1 above already whitelists MicroG-RE from the Mac, which is all
  that button does.
- **Network calls added by the automotive patch**: a daily update check to GitHub's API (on by
  default, Settings > Updates) and "Report Maps", which sends a report to the patch author's
  server only when you tap Send. The in-app APK update does not apply to our key.
- **Updates need `saqr-maps.keystore`.** Lose it and the next build needs an uninstall first
  (app data lost). Back up `out/saqr-maps.keystore` and `out/KEYSTORE.txt` somewhere private.
- Untested on the car: `-g`, the launcher commands, driving (UX restriction) behavior, GPS.
  The patch author tested only a BYD Dolphin on Android 10.
- Do not redistribute the patched APKs or the Google inputs.
