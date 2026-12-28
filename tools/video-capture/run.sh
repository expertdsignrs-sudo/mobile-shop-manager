#!/usr/bin/env bash
set -x
pip install -q uiautomator2 2>/dev/null || pip install -q --break-system-packages uiautomator2
adb root; sleep 5; adb wait-for-device
adb shell settings put global auto_time 0
adb shell cmd uimode night yes
adb shell settings put secure show_ime_with_hard_keyboard 1
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1000
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false
python3 tools/video-capture/capture.py
