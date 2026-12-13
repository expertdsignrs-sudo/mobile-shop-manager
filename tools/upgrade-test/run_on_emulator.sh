#!/usr/bin/env bash
# Runs inside an Android emulator (see .github/workflows/upgrade-test.yml).
# Needs env: OLD_APK BRIDGE_APK ROTATED_APK LEGACY_AGAIN_APK ROTATION_MIN_SDK WORK
#  OLD_APK          the first public build (signed with the original key)
#  BRIDGE_APK       new code, signed with the original key only (the transition release)
#  ROTATED_APK      newer build signed with a NEW key + lineage (original key for old Android, new key from ROTATION_MIN_SDK)
#  LEGACY_AGAIN_APK an even newer build signed with the ORIGINAL key only (what someone holding the public old key could make)
set -euo pipefail
PKG=com.mobileshop.manager
step() { echo; echo "=== $*"; }
code_of() { adb shell dumpsys package "$PKG" | grep -m1 -o 'versionCode=[0-9]*' | cut -d= -f2; }
adb root >/dev/null 2>&1 || true; adb wait-for-device

pull_db() { # $1 = output prefix
  adb shell am force-stop "$PKG"; sleep 2
  for suffix in "" "-wal" "-shm"; do
    # The release build is not debuggable, so run-as is refused. The google_apis emulator image allows adb root.
    adb exec-out "cat /data/data/$PKG/databases/mobile_shop.db$suffix 2>/dev/null" > "$1$suffix" || true
    [ -s "$1$suffix" ] || rm -f "$1$suffix"
  done
}
no_crash() {
  if grep -E "FATAL EXCEPTION|Process: $PKG" "$WORK/logcat.txt" | grep -q .; then
    echo "FAIL: the app crashed"
    grep -E "FATAL EXCEPTION|Process: $PKG" "$WORK/logcat.txt" | head -20
    grep -A15 "FATAL EXCEPTION" "$WORK/logcat.txt" | head -40
    exit 1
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

step "3. Update over the old app with the bridge build (original key, adb install -r, NO uninstall)"
adb install -r "$BRIDGE_APK"
NEW_CODE=$(code_of); echo "bridge versionCode=$NEW_CODE"
[ "$NEW_CODE" -gt "$OLD_CODE" ] || { echo "FAIL: version did not increase"; exit 1; }

step "4. Open the updated app (runs the real Room migrations 1 -> 7 on the old data)"
adb logcat -c || { sleep 3; adb logcat -c || true; }
adb shell am start -n "$PKG/.MainActivity"; sleep 15
adb shell pidof "$PKG" > /dev/null || { echo "INFO: no process yet (the emulator can stop a package right after an install); starting once more"; adb shell am start -n "$PKG/.MainActivity"; sleep 15; }
adb logcat -d > "$WORK/logcat.txt" || true
adb shell pidof "$PKG" > /dev/null || { echo "FAIL: app is not running after the update"; grep -iE "mobileshop|AndroidRuntime|FATAL|Process .* died" "$WORK/logcat.txt" | tail -30; exit 1; }
no_crash

step "5. Check the data left behind"
pull_db "$WORK/after.db"
python3 tools/upgrade-test/verify_db.py "$WORK/after.db"

SDK=$(adb shell getprop ro.build.version.sdk | tr -d '\r')
echo "emulator Android API level: $SDK"

step "6. Update to the ROTATED build (new key + lineage) over the bridge build"
adb install -r "$ROTATED_APK" 2>&1 | tee "$WORK/rotated.txt"
grep -q "Success" "$WORK/rotated.txt" || { echo "FAIL: Android refused the key-rotated update"; exit 1; }
ROT_CODE=$(code_of); echo "rotated versionCode=$ROT_CODE"
[ "$ROT_CODE" -gt "$NEW_CODE" ] || { echo "FAIL: rotated version did not increase"; exit 1; }
adb logcat -c || { sleep 3; adb logcat -c || true; }
adb shell am start -n "$PKG/.MainActivity"; sleep 12
adb logcat -d > "$WORK/logcat2.txt" || true
cp "$WORK/logcat2.txt" "$WORK/logcat.txt"
adb shell pidof "$PKG" > /dev/null || { echo "FAIL: rotated app is not running"; grep -iE "mobileshop|AndroidRuntime|FATAL|Process .* died" "$WORK/logcat.txt" | tail -30; exit 1; }
no_crash
pull_db "$WORK/after2.db"
python3 tools/upgrade-test/verify_db.py "$WORK/after2.db"
echo "PASS: shop data survived the key rotation"

step "7. An update signed ONLY with the original (public) key"
adb install -r "$LEGACY_AGAIN_APK" 2>&1 | tee "$WORK/legacy_again.txt" || true
if [ "$SDK" -ge "$ROTATION_MIN_SDK" ]; then
  if grep -q "Success" "$WORK/legacy_again.txt"; then
    echo "FAIL: Android $SDK accepted an update signed only with the old key after rotation"; exit 1
  fi
  grep -q "INSTALL_FAILED_UPDATE_INCOMPATIBLE\|INSTALL_PARSE_FAILED" "$WORK/legacy_again.txt" \
    && echo "PASS: Android $SDK refuses the old key once the app has rotated"
else
  # Android below the rotation level cannot know about the rotation: it keeps trusting the original key.
  grep -q "Success" "$WORK/legacy_again.txt" \
    && echo "INFO: Android $SDK accepted an old-key-only update. This is the known remaining risk on old phones (docs/KEY_ROTATION.md)." \
    || echo "INFO: Android $SDK refused it too."
fi

step "8. A lower version must be refused (no downgrade)"
if adb install -r "$BRIDGE_APK" 2>&1 | tee "$WORK/downgrade.txt" | grep -q "Success"; then
  echo "FAIL: Android accepted a downgrade"; exit 1
fi
grep -q "INSTALL_FAILED_VERSION_DOWNGRADE\|INSTALL_FAILED_UPDATE_INCOMPATIBLE" "$WORK/downgrade.txt" && echo "PASS: downgrade refused by Android"

echo; echo "ALL UPGRADE CHECKS PASSED"
