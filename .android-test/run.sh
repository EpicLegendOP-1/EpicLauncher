#!/bin/bash
adb root; sleep 3; adb wait-for-device
adb logcat -G 16M; adb logcat -c
adb install -r dist/*.apk || exit 1
python3 .android-test/first.py
adb logcat -d > shots/logcat.txt
adb pull /sdcard/Android/data/com.epicstudios.epicclient/files shots/files >/dev/null 2>&1
rm -rf shots/files/.minecraft/assets shots/files/.minecraft/libraries shots/files/.minecraft/versions/*/*.jar
tail -c 6000 "$(find shots/files -name latestlog.txt | head -1)" 2>/dev/null
find shots/files -type f | grep -v resourcepacks | head -60
pip install -q pillow; python3 .android-test/pics.py
exit 0
