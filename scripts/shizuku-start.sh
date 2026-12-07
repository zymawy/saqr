#!/usr/bin/env bash
# Start the Shizuku helper on the car after a reboot. Usage: scripts/shizuku-start.sh <serial>
set -euo pipefail
S="${1:?serial}"
P=$(adb -s "$S" shell pm path moe.shizuku.privileged.api | sed 's/package://; s#/base.apk##' | tr -d '\r')
adb -s "$S" shell "$P/lib/arm64/libshizuku.so"
