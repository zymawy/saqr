#!/usr/bin/env bash
# Install Saqr on the G700 head unit and grant what it needs.
# Usage: scripts/install.sh <serial> [apk]      Undo: scripts/install.sh <serial> --uninstall
# Touches only our own packages (app.mycar, app.carscreens). Never system apps.
set -euo pipefail
S="${1:?serial, e.g. [ipv6]:5555}"; shift
A=(adb -s "$S")
PKG=app.mycar
A11Y="$PKG/app.mycar.platform.NavigationAccessibilityService"

if [[ "${1:-}" == "--uninstall" ]]; then
  cur=$("${A[@]}" shell settings get secure enabled_accessibility_services | tr -d '\r')
  new=$(echo "$cur" | tr ':' '\n' | grep -v "^$A11Y$" | paste -sd: -)
  "${A[@]}" shell settings put secure enabled_accessibility_services "${new:-null}"
  "${A[@]}" uninstall "$PKG" || true
  echo "Saqr removed; accessibility list restored to: ${new:-null}"; exit 0
fi

APK="${1:-app/build/outputs/apk/debug/app-debug.apk}"
[[ -f "$APK" ]] || { echo "missing $APK (run ./gradlew :app:assembleDebug)"; exit 1; }

[[ -n "${SKIP_BACKUP:-}" ]] || { command -v car >/dev/null && car backup || echo "warn: car backup unavailable"; }

"${A[@]}" install -r -g "$APK"
"${A[@]}" shell appops set "$PKG" SYSTEM_ALERT_WINDOW allow
"${A[@]}" shell appops set "$PKG" PROJECT_MEDIA allow || true
"${A[@]}" shell appops set "$PKG" REQUEST_INSTALL_PACKAGES allow || true
"${A[@]}" shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS || true
"${A[@]}" shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION || true
for p in CAR_SPEED CAR_POWERTRAIN CAR_INFO CAR_ENERGY CAR_EXTERIOR_ENVIRONMENT; do
  "${A[@]}" shell pm grant "$PKG" "android.car.permission.$p" 2>/dev/null || true
done

# Append (never replace) our accessibility service: the car's iFlytek service must stay enabled.
cur=$("${A[@]}" shell settings get secure enabled_accessibility_services | tr -d '\r')
if [[ "$cur" != *"$A11Y"* ]]; then
  new=$([[ -z "$cur" || "$cur" == "null" ]] && echo "$A11Y" || echo "$cur:$A11Y")
  "${A[@]}" shell settings put secure enabled_accessibility_services "$new"
  "${A[@]}" shell settings put secure accessibility_enabled 1
fi
echo "accessibility services: $("${A[@]}" shell settings get secure enabled_accessibility_services)"
"${A[@]}" shell am start -n "$PKG/.MainActivity" --display 0 >/dev/null
echo "Saqr installed and opened on Main."
