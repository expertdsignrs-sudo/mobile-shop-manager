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
adb shell input swipe 540 1700 540 900 300; sleep 1
adb shell input swipe 540 1700 540 900 300; sleep 1
shot 1b-home-scrolled
tap_text "Instalments"; shot 7-instalments
tap_text "Ahmed Raza"; shot 8-plan-late
adb shell input swipe 540 1700 540 700 300; shot 8b-plan-schedule
adb shell input keyevent KEYCODE_BACK; sleep 1
tap_text "Kashif Mehmood"; shot 9-plan-due-today
adb shell input keyevent KEYCODE_BACK; sleep 1
tap_text "New instalment sale"; shot 10-new-sale
adb shell input swipe 540 1700 540 700 300; shot 10b-new-sale-lower
adb logcat -d -s AndroidRuntime:E | tail -30 > "$OUT/crash.txt"
