#!/bin/bash
adb root; sleep 3; adb wait-for-device
adb logcat -G 16M; adb logcat -c
[ $TEST = release ] && cp apk/release/*.apk apk/
adb install -r $(ls -t apk/*.apk | head -1) || exit 1
pip install -q pillow
python3 -u .android-test/$TEST.py
adb logcat -d > shots/logcat.txt
adb pull /sdcard/Android/data/com.epicstudios.epicclient/files shots/files >/dev/null 2>&1
rm -rf shots/files/assets shots/files/libraries shots/files/.minecraft/assets shots/files/.minecraft/libraries
for f in $(find shots/files -name 'latestlog.txt' -o -name latestcrash.txt -o -path '*crash-reports*.txt'); do echo "== $f"; case $f in *crash-reports*) head -c 6000 "$f";; *) tail -c 9000 "$f";; esac; done
echo "== crash"; adb logcat -b crash -d | tail -90; adb shell "ls -t /data/tombstones | head"; adb logcat -d | grep -a -i "lowmemorykiller\|epicclient.*died\|has died\|am_kill\|Fatal signal" | tail -15; echo "== why"; adb logcat -d | grep -a "ANR in\|ANR \|am_anr\|Killing\|Input dispatching\|exit info\|:game" | tail -20; adb shell dumpsys activity exit-info com.epicstudios.epicclient | head -60; for f in $(adb shell ls /data/anr); do echo "ANRFILE $f"; adb shell cat /data/anr/$f > /tmp/anr; grep -a -A45 '"main" prio' /tmp/anr | head -60; grep -a -B2 -A3 "Load:\|CPU usage" /tmp/anr | head -20; done; echo "== logcat"; grep -a "EpicTest\|Unpack\|AsyncAsset\|EpicGame\|EpicMods\|FATAL\|AndroidRuntime\|DEBUG   :" shots/logcat.txt | grep -v "AndroidRuntime:" | tail -40
pip install -q pillow; python3 .android-test/pics.py
exit 0
