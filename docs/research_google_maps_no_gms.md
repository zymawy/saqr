# Google Maps and Waze on a GMS-less AAOS 14 head unit (Jetour G700)

Date: 2026-11-27. Research only: nothing was downloaded or installed.
Target: Jetour G700, Chery/Autolink gen4, Qualcomm, Android Automotive 14, `user` build with
dev-keys, no `com.google.android.gms`, no Play Store, no root, ADB shell available.

## Bottom line

A no-root path exists and does not use signature spoofing. The current method is **MicroG-RE**
(a microG fork with its own package name, `app.revanced.android.gms`) plus a **Google Maps APK
patched with Morphe** so that Maps talks to MicroG-RE instead of `com.google.android.gms`. Both
are ordinary user apps and install with `adb install`. This is almost certainly what Gulf shops
sell as "Micro-G services" (inference, not confirmed: no web page from Thabthaba Store or any
other shop was found).

Two G700-specific risks remain untested and decide whether it works on this car:

1. **AAOS driving restrictions.** On a `user` AAOS build, the car service ignores the
   `distractionOptimized` flag of any sideloaded app unless its installer is in an OEM
   allowlist. If Chery enforces UX restrictions, a sideloaded Maps gets blocked while moving.
2. **Install policy.** Some Chinese head units block third-party installs or kill background
   apps (the BYD guides tell you to disable "Autostart" blocking for exactly this reason).

## Ranked paths

| Rank | Path | Root | Likely on G700 | Confidence |
|---|---|---|---|---|
| 1 | MicroG-RE + **Google Maps Automotive** patched (`google-maps-automotive-patches`) | No | Good, if UX restrictions are not enforced | Medium |
| 2 | MicroG-RE + **phone Google Maps** patched (`gmaps-patches`) | No | Good for maps; phone UI on a car screen, same DO risk | Medium |
| 3 | Phone Waze APK sideloaded, guest mode, no GMS | No | Unknown, conflicting reports | Low |
| 4 | Upstream microG (`com.google.android.gms`) + stock Maps | Needs spoofing | Will not work on this build | High (that it fails) |
| 5 | Grant signature spoofing via ADB / Shizuku | n/a | Not possible | High (that it fails) |
| 6 | Android Auto / phone projection (HUR, AA wireless) | No | Fallback if 1 and 2 fail | Medium |

## Findings

### 1. Stock Maps with upstream microG, no spoofing: does not work

- Upstream microG installs as `com.google.android.gms` and needs the ROM to report Google's
  signing certificate for it. The microG wiki lists only ROM-level routes: ROMs with spoofing
  built in (CalyxOS, /e/, iodeOS, LineageOS for microG, crDroid, etc.), Xposed/LSPosed modules
  (FakeGApps), or ROM patchers. None is a no-root method.
  [microG wiki: Signature Spoofing](https://github.com/microg/GmsCore/wiki/Signature-Spoofing).
  Confidence: high.
- Stock Google apps check the Play services signature before using it, so unpatched Maps with
  unspoofed microG fails. Confidence: high (well-known microG behavior, consistent with the wiki).

### 2. The working no-spoof route: MicroG-RE + Morphe-patched Maps

- **MicroG-RE** (MorpheApp fork of GmsCore). Package `app.revanced.android.gms`, signing cert
  SHA-256 `0B:6C:95:15:AF:B1:95:FA:C5:96:01:69:6B:A0:A7:90:7A:0B:21:7C:CF:72:0B:43:14:84:27:CC:F6:43:43:E7`
  (from the README, use it to verify the APK). APK variants include
  `microg-<ver>-icon-arm64-v8a.apk`. Latest release 7.4.0 (25 Nov 2026); the Maps patches are
  tested against **7.3.0**, so use 7.3.0 first.
  [MorpheApp/MicroG-RE](https://github.com/MorpheApp/MicroG-RE),
  [releases](https://github.com/MorpheApp/MicroG-RE/releases). Confidence: high.
- Why no spoofing is needed: the patched app is re-packaged (new package name) and rewired to
  call `app.revanced.android.gms` instead of `com.google.android.gms`; MicroG-RE then signs in
  to Google on its behalf. The same design as ReVanced's "GmsCore support" patch, whose fork
  states it lets patched Google apps run "without root".
  [ReVanced/GmsCore](https://github.com/ReVanced/GmsCore). Confidence: high.
- **Phone Maps patches**: [fangkampanat/gmaps-patches](https://github.com/fangkampanat/gmaps-patches)
  v1.5.0 (2 Nov 2026). Patched package `app.morphe.android.apps.maps`. Patches: "Google Maps for
  MicroG-RE", "Device certification fix" (skips the uncertified-device screen that closes Maps),
  "Navigation speech and TTS startup", optional PiP toggle and BYD audio routing. Accepts any
  Maps version; tested on 26.43.05.1002020710 on an Android 16 phone: sign-in, online maps,
  location, routing and voice passed. v1.4.1 notes it works without signing in. Confidence:
  medium (single-maintainer project, one tested device).
- **Automotive Maps patches**:
  [fangkampanat/google-maps-automotive-patches](https://github.com/fangkampanat/google-maps-automotive-patches)
  v0.2.0. Input: original **Google Maps (Android Automotive) 26.10.120003.E**, version code
  `1068833413`, ARM64. Output package `app.morphe.android.apps.maps.automotive`, coexists with
  phone Maps. Requirements: ARM64, Android 10+, 4 KiB memory pages, ADB. Tested only on a BYD
  Dolphin (DiLink 3, Android 10); Android 11+ untested. Includes "Send to car", head-unit TTS
  fallback, floating window, BYD-specific battery and volume patches (BYD-only, harmless or
  skippable elsewhere). Forks: [huy-lv](https://github.com/huy-lv/google-maps-automotive-patches)
  (Android 9 ecarx/Lynk & Co, testing in progress),
  [romanchukg-cloud](https://github.com/romanchukg-cloud/maps-automotive-for-byd-patches)
  (BYD DiLink 5, preview only, uses Maps Automotive 26.10.120001.E). Confidence: medium.
- Note: BYD DiLink is Android with a car skin, not AAOS. The G700 runs real AAOS 14, which is
  the platform Maps Automotive was built for, so the app fits better, but no G700 or Chery
  test report was found. Confidence that it runs: medium. That it was tested on AAOS 14: none.
- Patching tool: [Morphe Desktop](https://github.com/MorpheApp/morphe-desktop) (Java 21;
  1.19.0+ for phone patches, 2.2.0+ for automotive). Patching runs on a PC, not the car.

### 3. Signature spoofing via ADB on Android 14 without root: no

- `android.permission.FAKE_PACKAGE_SIGNATURE` exists only in ROMs carrying the microG patch; it
  is not in AOSP, and a dev-keys OEM `user` build will not have it unless Chery added it (very
  unlikely). Check on the car: `adb shell pm list permissions -g | grep -i -E "fake|spoof"`.
- The signature another app sees comes from `system_server`'s PackageManager. The shell uid
  (ADB) and Shizuku (runs as shell) cannot change it. FakeGApps needs Xposed/LSPosed, which needs
  root or a patched system. Confidence: high.
- dev-keys means test keys signed the build; it does not grant ADB extra powers. Platform-signed
  APKs (signed with the leaked AOSP test platform key) could get system permissions only if the
  build really uses the public test keys; that is a separate, riskier experiment and not needed
  for Maps. Confidence: medium.

### 4. Waze without GMS: unverified

- Waze uses its own map engine, so in theory it needs GMS less than Google Maps. Reports
  conflict: a 2020 Huawei executive said Waze "works 100%" on HMS phones
  ([Connecting Africa](https://connectingafrica.com/investment/huawei-s-path-forward-without-google)),
  while GSMArena's 2020 test installed it but it failed
  ([GSMArena](https://www.gsmarena.com/appgallery_review_can_new_huawei_and_honor_phones_work_without_google-news-41973.php)).
  No 2025-2026 test found. Confidence: low.
- Waze for AAOS is distributed only through Play on cars with Google built-in; Google's help page
  says without Play access "there's no way to download Waze to your car"
  ([Waze help](https://support.google.com/waze/answer/12400321?hl=en-GB)). So the only option is
  the phone APK, used as guest (Google sign-in needs GMS).
- No Morphe/ReVanced patch for Waze was found. If the shop has Waze working, it is probably the
  phone APK with MicroG-RE present, or plain phone Waze relying on Android `LocationManager`.
  Test on the car before trusting it.

### 5. What car-modding communities use

- GitHub/Telegram (Thai and Vietnamese BYD owners): the MicroG-RE + Morphe path above,
  distributed as `.mpp` patch bundles; ready-made APKs are shared via "BYD Files"
  (`tryy.cc/byd`, linked from the automotive README) and Telegram. Those prebuilt APKs are signed
  with someone else's key.
- Russian Chery owners (Drive2, 4PDA) mostly target Android Auto, Huawei GBox, or replacement
  boxes, not AAOS sideloading; one reports microG did not help with Android Auto.
  [Drive2 Tiggo 8](https://www.drive2.ru/l/669208957226589925/),
  [Drive2 Tiggo 7](https://www.drive2.ru/l/697968607996412683/).
- XDA, Jetour X70 Plus (GCC): Play Store does not work; users sideload Headunit Revived via ADB;
  one member claims no GPS module, unverified for the G700.
  [XDA thread](https://xdaforums.com/t/install-apk-not-xapk-on-jetour-x70-plus-2025-gcc-specs.4688693/).
- No Arabic forum, Thabthaba Store page or G700-specific guide was found by web search.
  Confidence in coverage: medium (Telegram is mostly not indexed).

### 6. AAOS driving restrictions (the main G700 risk)

AOSP Android 14 `CarPackageManagerService`: for non-system apps on non-debug builds, the
`distractionOptimized` manifest flag counts only if the installer is in the OEM array
`allowedAppInstallSources` (empty in AOSP). Code comment: "This prevents side-loaded apps to
fake DO." OEMs can also allowlist activities in `activityAllowlist`.
[AOSP source](https://android.googlesource.com/platform/packages/services/Car/+/refs/heads/android14-release/service/src/com/android/car/pm/CarPackageManagerService.java),
[AOSP driver distraction guidelines](https://source.android.com/docs/automotive/driver_distraction/guidelines).
Confidence: high for AOSP; unknown for Chery's build.

What to check over ADB before installing anything:

```
adb shell getprop ro.build.type                       # expect "user"
adb shell dumpsys car_service | grep -i -A5 -E "uxr|restriction|allowlist|installsource"
adb shell pm list packages | grep -i -E "gms|vending|maps|waze"
adb shell getconf PAGESIZE                            # must be 4096
adb shell getprop ro.product.cpu.abilist              # must include arm64-v8a
```

`adb install -i <installer> app.apk` sets the recorded installer. Whether a shell install may
name an installer that is not present, and whether Chery's allowlist contains anything, are
both unverified. If UX restrictions apply, it is cleaner to find what the shop's install looks
like than to guess.

## Recommended install order (rank 1)

1. Pre-checks above. Back up current package list: `adb shell pm list packages -f > before.txt`.
2. On a PC: Java 21 + Morphe Desktop 2.2.0+ from the official MorpheApp GitHub.
3. Get MicroG-RE **7.3.0** `microg-7.3.0-icon-arm64-v8a.apk` from the MorpheApp/MicroG-RE
   GitHub release only. Verify the cert: `apksigner verify --print-certs` must match the SHA-256
   above.
4. Get the original Maps Automotive `26.10.120003.E` (versionCode `1068833413`, arm64) and check
   it is signed by Google (`apksigner verify --print-certs`; APKMirror also verifies signatures).
5. In Morphe Desktop: add remote source
   `https://github.com/fangkampanat/google-maps-automotive-patches`, enable Expert mode, patch.
   Leave out BYD-only patches if they cause problems. Sign with your own key and keep it
   (updates need the same key).
6. `adb install microg-7.3.0-icon-arm64-v8a.apk`, open it, sign in to Google, grant location
   "Allow all the time", allow background activity.
7. Optional voice: patched Google TTS from
   [fangkampanat/google-tts-microg](https://github.com/fangkampanat/google-tts-microg).
8. `adb install` the patched Maps. Grant every permission; accept the "MicroG-RE needs a
   setting" prompt with "Always allow".
9. Test parked, then test in D at low speed for the UX-restriction block.
10. If rank 1 fails at runtime, repeat steps 5 and 8 with `gmaps-patches` and a phone Maps APK.

Rollback: `adb uninstall app.morphe.android.apps.maps.automotive` and
`adb uninstall app.revanced.android.gms`. Neither touches system apps (fits the car's
read-only-by-default rule; get explicit approval before each install).

## Security and legal notes

- **Trusted sources**: `github.com/MorpheApp/*` (MicroG-RE, Morphe Desktop), `github.com/microg`,
  `github.com/ReVanced`. The `fangkampanat` repos are a single developer with tens of stars:
  readable GPL-3.0 source, but small. Build the patched APK yourself from the `.mpp`; do not use
  prebuilt APKs from Telegram, "BYD Files" or shops: they are signed with an unknown key and can
  contain anything. The microG-RE app holds your Google session token.
- **Google account**: use a secondary Google account. Sign-in through microG forks uses
  reverse-engineered flows; Google can break it at any time (MicroG-RE 7.4.0 already shipped an
  auth-related fix). Account flags are possible but no ban reports were found.
- **Play Integrity**: MicroG-RE does not pass it. Maps does not require it for core use, but
  Maps does run a device-certification check (hence the "Device certification fix" patch).
  Expect Google to break patches with new Maps versions; pin a working version and do not
  auto-update.
- **Legal**: redistributing patched Google APKs violates Google's terms; the projects avoid this
  by shipping patches only. Patching for personal use is a terms-of-service matter, not a
  criminal one in most jurisdictions; check local rules. Phone Maps on a car screen is outside
  Google's supported use, and driver-distraction rules still apply.
- **What can break**: OTA updates from Chery may wipe user apps or add install blocks; Maps
  updates can break hooks; MicroG-RE location may stop if the head unit kills background apps;
  GPS source on the G700 is unverified (the X70 Plus thread claims no GPS module on that model).

## Open questions

- Does the G700 enforce UX restrictions on sideloaded apps, and what is in its
  `allowedAppInstallSources`?
- Is the shop's "Micro-G" the MicroG-RE package (`app.revanced.android.gms`)? A
  `pm list packages` on a shop-modded G700 would settle it.
- Does Waze work on the G700 without GMS?

## Sources

- https://github.com/microg/GmsCore/wiki/Signature-Spoofing
- https://github.com/MorpheApp/MicroG-RE and /releases
- https://github.com/MorpheApp/morphe-desktop
- https://github.com/ReVanced/GmsCore
- https://github.com/fangkampanat/gmaps-patches and /releases
- https://github.com/fangkampanat/google-maps-automotive-patches
- https://github.com/fangkampanat/google-tts-microg
- https://github.com/huy-lv/google-maps-automotive-patches
- https://github.com/romanchukg-cloud/maps-automotive-for-byd-patches
- https://android.googlesource.com/platform/packages/services/Car/+/refs/heads/android14-release/service/src/com/android/car/pm/CarPackageManagerService.java
- https://source.android.com/docs/automotive/driver_distraction/guidelines
- https://support.google.com/waze/answer/12400321?hl=en-GB
- https://connectingafrica.com/investment/huawei-s-path-forward-without-google
- https://www.gsmarena.com/appgallery_review_can_new_huawei_and_honor_phones_work_without_google-news-41973.php
- https://xdaforums.com/t/install-apk-not-xapk-on-jetour-x70-plus-2025-gcc-specs.4688693/
- https://www.drive2.ru/l/669208957226589925/
- https://www.drive2.ru/l/697968607996412683/
