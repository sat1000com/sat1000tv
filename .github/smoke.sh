# Starts the browser, opens a page and a YouTube video, and fails if it crashes or the shield does not come up.
set -x
P=site.kazzaz.sitr
adb install x64.apk
adb logcat -c
adb shell am start -W -n $P/.MainActivity; sleep 20
adb shell am start -W -a android.intent.action.VIEW -d https://www.cnn.com/ $P; sleep 30
adb shell am start -W -a android.intent.action.VIEW -d 'https://www.youtube.com/watch?v=aqz-KE-bpKQ' $P
ui() { adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb shell cat /sdcard/u.xml | grep -oP '(text|content-desc)="\K[^"]+' | grep -v '^ *$' | head -${1:-14}; }
tap() { adb shell uiautomator dump /sdcard/u.xml >/dev/null; B=$(adb shell cat /sdcard/u.xml | grep -oP "(text|content-desc)=\"$1\"[^>]*bounds=\"\K[^\"]+" | head -1); echo "TAP $1 $B"; [ -n "$B" ] && adb shell input tap $(echo $B | tr '[],' '   ' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}'); }
sleep 20; tap "القائمة"; sleep 4; tap "المواقع المحظورة"; sleep 4; echo BLOCKED; ui 60
adb shell screencap -p /sdcard/s.png; adb pull /sdcard/s.png . ; python3 -c "import zlib,struct;d=open('s.png','rb').read();print('SCREENSHOT bytes',len(d))"
adb shell input keyevent 4; sleep 3; tap "القائمة"; sleep 4; tap "تقرير المواقع"; sleep 4; echo REPORT; ui 40
tap "cnn.com"; sleep 4; echo EXPLAIN; ui 70
adb logcat -d -s Sitr:* AndroidRuntime:E | cut -c1-600 | tail -40
adb shell pidof $P || { echo "::error::app died"; exit 1; }
adb logcat -d -s Sitr:I | grep -q 'shield ready' || { echo "::error::shield not ready"; exit 1; }
