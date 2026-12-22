#!/usr/bin/env bash
# DEMO BUILD ONLY: opens the demo app on an emulator and saves real screenshots into $OUT.
set -u
PKG=com.mobileshop.manager.debug
OUT="${OUT:-shots}"; mkdir -p "$OUT"
adb install -r -g "$APK" >/dev/null || exit 1
adb shell settings put global window_animation_scale 0; adb shell settings put global transition_animation_scale 0; adb shell settings put global animator_duration_scale 0
adb shell wm size 1080x2340 >/dev/null; adb shell wm density 440 >/dev/null
adb shell am start -n "$PKG/com.mobileshop.manager.MainActivity" >/dev/null; sleep 12

tap_text() {  # tap the first element whose text or content-desc equals $1
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml "$OUT/ui.xml" >/dev/null 2>&1
  python3 - "$1" "$OUT/ui.xml" <<'PY' > "$OUT/xy.txt"
import re,sys,html
t=sys.argv[1]; x=open(sys.argv[2],encoding='utf8').read()
for m in re.finditer(r'<node [^>]*>',x):
    n=m.group(0)
    tx=re.search(r' text="([^"]*)"',n); cd=re.search(r' content-desc="([^"]*)"',n)
    if tx: tx=type('M',(),{'group':lambda self,i,v=html.unescape(tx.group(1)):v})()
    if cd: cd=type('M',(),{'group':lambda self,i,v=html.unescape(cd.group(1)):v})()
    if (tx and tx.group(1)==t) or (cd and cd.group(1)==t):
        b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n)
        a=list(map(int,b.groups())); print((a[0]+a[2])//2,(a[1]+a[3])//2); break
PY
  read -r X Y < "$OUT/xy.txt" || true
  if [ -n "${X:-}" ] && [ -n "${Y:-}" ]; then adb shell input tap "$X" "$Y"; echo "tapped $1"; else echo "NOT FOUND: $1"; cp "$OUT/ui.xml" "$OUT/missing_$(echo "$1" | tr -c 'A-Za-z0-9' _).xml"; fi
  X=; Y=
}
shot() { sleep 3; adb exec-out screencap -p > "$OUT/$1.png"; echo "saved $1"; }

shot 1-home
tap_text "Stock"; shot 2-stock
tap_text "Sales"; shot 3-sales
tap_text "Reports"; tap_text "Monthly"; shot 4-reports
tap_text "Home"; sleep 2; adb shell input swipe 540 1500 540 500 300; sleep 1; tap_text "Accounts & ledgers"; shot 5-accounts
tap_text "Customers"; shot 5c-customers
tap_text "Usman Ali"; shot 5b-ledger
adb shell input keyevent KEYCODE_BACK
adb shell input keyevent KEYCODE_BACK; sleep 1; tap_text "Day close"; shot 6-dayclose
adb shell input keyevent KEYCODE_BACK; sleep 1; tap_text "Stock"; sleep 2
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$OUT/stock_ui.xml" >/dev/null 2>&1
# Dark mode + larger text variants
adb shell cmd uimode night yes; sleep 2
adb shell am force-stop "$PKG"
adb shell "run-as $PKG sh -c 'mkdir -p shared_prefs; printf \"<?xml version=\\\"1.0\\\" encoding=\\\"utf-8\\\" standalone=\\\"yes\\\" ?><map><boolean name=\\\"large_text\\\" value=\\\"false\\\" /></map>\" > shared_prefs/ui_prefs.xml'" || true
adb shell am start -n "$PKG/com.mobileshop.manager.MainActivity" >/dev/null; sleep 10
shot 7-dark-home
tap_text "Stock"; shot 8-dark-stock
tap_text "Sales"; shot 9-dark-sales
adb shell am force-stop "$PKG"
adb shell "run-as $PKG sh -c 'printf \"<?xml version=\\\"1.0\\\" encoding=\\\"utf-8\\\" standalone=\\\"yes\\\" ?><map><boolean name=\\\"large_text\\\" value=\\\"true\\\" /></map>\" > shared_prefs/ui_prefs.xml'" || true
adb shell cmd uimode night no; sleep 2
adb shell am start -n "$PKG/com.mobileshop.manager.MainActivity" >/dev/null; sleep 10
shot 10-large-home
tap_text "Stock"; shot 11-large-stock
adb logcat -d -s AndroidRuntime:E | tail -30 > "$OUT/crash.txt"
