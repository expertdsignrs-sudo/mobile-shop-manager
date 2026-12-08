#!/usr/bin/env bash
# Runs inside an Android emulator (see .github/workflows/upgrade-test.yml).
# Needs env: OLD_APK NEW_DEBUG_APK NEW_RELEASE_APK WORK
set -euo pipefail
PKG=com.mobileshop.manager
step() { echo; echo "=== $*"; }
code_of() { adb shell dumpsys package "$PKG" | grep -m1 -o 'versionCode=[0-9]*' | cut -d= -f2; }
pull_db() { # $1 = output prefix
  adb shell am force-stop "$PKG"; sleep 2
  for suffix in "" "-wal" "-shm"; do
    adb exec-out run-as "$PKG" cat "databases/mobile_shop.db$suffix" > "$1$suffix" 2>/dev/null || true
    [ -s "$1$suffix" ] || rm -f "$1$suffix"
  done
}
no_crash() {
  if grep -E "FATAL EXCEPTION|AndroidRuntime: " "$WORK/logcat.txt" | grep -q .; then
    echo "FAIL: the app crashed"; grep -B2 -A12 "FATAL EXCEPTION" "$WORK/logcat.txt" | head -40; exit 1
  fi
}

step "1. Install the OLD app (first public build)"
adb install "$OLD_APK"
OLD_CODE=$(code_of); echo "old versionCode=$OLD_CODE"
adb shell am start -n "$PKG/.MainActivity"; sleep 6
adb shell am force-stop "$PKG"

step "2. Put a real old-format shop database and settings in place (as if the shop had been using it)"
python3 tools/upgrade-test/make_old_db.py "$WORK/mobile_shop.db"
adb push "$WORK/mobile_shop.db" /data/local/tmp/mobile_shop.db
adb shell chmod 666 /data/local/tmp/mobile_shop.db
adb shell "run-as $PKG sh -c 'mkdir -p databases shared_prefs && cat /data/local/tmp/mobile_shop.db > databases/mobile_shop.db && rm -f databases/mobile_shop.db-wal databases/mobile_shop.db-shm'"
adb shell "run-as $PKG sh -c \"echo \\\"<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map><boolean name='setup_done' value='true' /></map>\\\" > shared_prefs/lock.xml\""
adb shell rm -f /data/local/tmp/mobile_shop.db

step "3. Update over the old app (adb install -r, NO uninstall)"
adb install -r "$NEW_DEBUG_APK"
NEW_CODE=$(code_of); echo "new versionCode=$NEW_CODE"
[ "$NEW_CODE" -gt "$OLD_CODE" ] || { echo "FAIL: version did not increase"; exit 1; }

step "4. Open the updated app (runs the real Room migrations 1 -> 7 on the old data)"
adb logcat -c
adb shell am start -n "$PKG/.MainActivity"; sleep 15
adb logcat -d > "$WORK/logcat.txt" || true
adb shell pidof "$PKG" > /dev/null || { echo "FAIL: app is not running after the update"; exit 1; }
no_crash

step "5. Check the data left behind"
pull_db "$WORK/after.db"
python3 tools/upgrade-test/verify_db.py "$WORK/after.db"

step "6. Install the signed RELEASE build over the debug build (same permanent key)"
adb install -r "$NEW_RELEASE_APK"
REL_CODE=$(code_of); echo "release versionCode=$REL_CODE"
[ "$REL_CODE" -gt "$NEW_CODE" ] || { echo "FAIL: release version did not increase"; exit 1; }
adb logcat -c
adb shell am start -n "$PKG/.MainActivity"; sleep 12
adb logcat -d > "$WORK/logcat2.txt" || true
cp "$WORK/logcat2.txt" "$WORK/logcat.txt"
adb shell pidof "$PKG" > /dev/null || { echo "FAIL: release app is not running"; exit 1; }
no_crash

step "7. A lower version must be refused (no downgrade)"
if adb install -r "$NEW_DEBUG_APK" 2>&1 | tee "$WORK/downgrade.txt" | grep -q "Success"; then
  echo "FAIL: Android accepted a downgrade"; exit 1
fi
grep -q "INSTALL_FAILED_VERSION_DOWNGRADE" "$WORK/downgrade.txt" && echo "PASS downgrade refused by Android"

echo; echo "ALL UPGRADE CHECKS PASSED"
