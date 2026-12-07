#!/usr/bin/env bash
set -euo pipefail
id=com.wawahk.chinatravel.v121
dir=no_backup/direct-th-zh
trap 'adb logcat -d -s ChinaTravelTiming ChinaTravelBench ChinaTravelQA AndroidRuntime || true' EXIT
file=hymt3-bae6e5911036.gguf
adb shell 'getprop ro.product.cpu.abi; getconf _NPROCESSORS_ONLN; grep -m1 "^flags" /proc/cpuinfo' || true
adb install qa/app.apk
adb install qa/test.apk
adb shell svc wifi disable
adb shell svc data disable
adb shell am instrument -w -r -e class com.wawahk.chinatravel.FastConversationTest "$id.test/androidx.test.runner.AndroidJUnitRunner" | tee release/fast-conversation-instrumentation.txt
grep -Fx 'OK (1 test)' release/fast-conversation-instrumentation.txt
! grep -E 'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed' release/fast-conversation-instrumentation.txt
adb logcat -d -s ChinaTravelQA:I | tee release/fast-conversation.txt
grep -F 'CHINA_TRAVEL_FAST_CONVERSATION=PASS' release/fast-conversation.txt
adb shell run-as "$id" mkdir -p "$dir"
adb shell -T "run-as $id sh -c 'cat > $dir/$file'" < /tmp/verified.gguf
adb shell run-as "$id" wc -c "$dir/$file" | grep -F '1348432160 '
adb shell svc wifi disable
adb shell svc data disable
adb shell am instrument -w -r -e class com.wawahk.chinatravel.DirectRouteTest "$id.test/androidx.test.runner.AndroidJUnitRunner" | tee release/android-offline-inference.txt
grep -F 'OK (1 test)' release/android-offline-inference.txt
adb logcat -d -s ChinaTravelQA:I | tee release/restroom-terms.txt
grep -F 'CHINA_TRAVEL_RESTROOM_AND_TOILET_TERMS=PASS' release/restroom-terms.txt
adb shell am instrument -w -r -e class com.wawahk.chinatravel.DirectQualityBenchTest "$id.test/androidx.test.runner.AndroidJUnitRunner" | tee release/hymt-quality-test.txt
adb logcat -d -s ChinaTravelBench:I > release/hymt-quality-log.txt
cat release/hymt-quality-log.txt

adb shell pm grant "$id" android.permission.RECORD_AUDIO
adb shell am instrument -w -r -e class com.wawahk.chinatravel.SpeechFastPathTest "$id.test/androidx.test.runner.AndroidJUnitRunner" | tee release/android-speech-flow.txt
grep -Fx 'OK (1 test)' release/android-speech-flow.txt
! grep -E 'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed' release/android-speech-flow.txt
adb logcat -d -s ChinaTravelQA:I | tee release/speech-flow-log.txt
grep -F 'CHINA_TRAVEL_MANUAL_AND_AUTO_SPEECH_TRANSLATE=PASS' release/speech-flow-log.txt

adb logcat -d -s ChinaTravelTiming:I | tee release/offline-model-timing.txt
grep -E 'reused=[1-9][0-9]+' release/offline-model-timing.txt
