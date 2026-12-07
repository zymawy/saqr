#!/usr/bin/env bash
# Phase 0 car probe. READ-ONLY: only dumpsys/getprop/pm query/settings get/getevent.
# Nothing here writes to the car. Usage: scripts/probe.sh [serial]   -> probe/<timestamp>/
set -euo pipefail
S=${1:+-s $1}
A="adb $S shell"
OUT="probe/$(date +%Y%m%d_%H%M%S)"; mkdir -p "$OUT"
run() { echo "== $1"; $A "$2" > "$OUT/$1.txt" 2>&1 || echo "  (failed, see $OUT/$1.txt)"; }

adb $S get-state >/dev/null   # fail fast if no car

run displays        "dumpsys display"
run window_displays "dumpsys window displays"
run occupant_zones  "dumpsys car_service --services CarOccupantZoneService"
run audio           "dumpsys car_service --services CarAudioService"
run audio_policy    "dumpsys audio"
run car_props       "dumpsys car_service --services CarPropertyService"
run ux_restrict     "dumpsys car_service --services CarUxRestrictionsManagerService"
run input           "dumpsys input"
run a11y_settings   "settings get secure enabled_accessibility_services; settings get secure accessibility_enabled"
run a11y_dump       "dumpsys accessibility"
run multiwindow     "settings get global enable_freeform_support; settings get global force_resizable_activities; getprop | grep -i -E 'multiwindow|freeform|split'"
run installer       "pm list packages -f | grep -i -E 'packageinstaller|installer'; dumpsys package com.android.packageinstaller | head -80"
run speech          "pm query-services -a android.speech.RecognitionService"
run wallpaper       "dumpsys wallpaper"
run location        "dumpsys location | head -120"
run packages_3p     "pm list packages -3 --show-versioncode"

# Property names we want for the dashboard (speed, fuel, odometer, battery, tires, pitch/roll ...)
grep -o -i -E '(PERF_VEHICLE_SPEED|FUEL_LEVEL|FUEL_LEVEL_LOW|RANGE_REMAINING|PERF_ODOMETER|GEAR_SELECTION|CURRENT_GEAR|IGNITION_STATE|ENGINE_COOLANT_TEMP|ENGINE_OIL_LEVEL|ENV_OUTSIDE_TEMPERATURE|HVAC_TEMPERATURE_CURRENT|EV_BATTERY_LEVEL|EV_CHARGE[A-Z_]*|INFO_FUEL_TYPE|INFO_EV_[A-Z_]*|TIRE_PRESSURE|PARKING_BRAKE_ON|NIGHT_MODE|VEHICLE_CURB_WEIGHT)' \
  "$OUT/car_props.txt" | sort | uniq -c > "$OUT/props_found.txt" || true

echo
echo "Wheel keys: press each steering wheel button now (15 s). Logging raw events, read-only."
timeout 15 $A "getevent -lt" > "$OUT/getevent.txt" 2>&1 || true

echo "Done -> $OUT"
