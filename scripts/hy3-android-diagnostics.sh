#!/usr/bin/env bash
set -euo pipefail
id=com.wawahk.chinatravel.v121
adb install qa/app.apk
adb install qa/test.apk
adb shell -T "run-as $id mkdir -p files"
adb shell -T "run-as $id sh -c 'cat > files/hy3-diagnostic.gguf'" < /tmp/hy3.gguf
adb shell svc wifi disable
adb shell svc data disable
adb logcat -c
adb shell am instrument -w -r -e class com.wawahk.chinatravel.Hy3HeldoutTest "$id.test/androidx.test.runner.AndroidJUnitRunner" | tee /tmp/hy3-instrumentation.txt
adb logcat -d -s Hy3AndroidQA ChinaTravelTiming AndroidRuntime
grep -F 'OK (1 test)' /tmp/hy3-instrumentation.txt
