# Starts the browser, opens a page and a YouTube video, and fails if it crashes or the shield does not come up.
set -x
P=site.kazzaz.sitr
adb install x64.apk
adb logcat -c
adb shell am start -W -n $P/.MainActivity; sleep 20
adb shell am start -W -a android.intent.action.VIEW -d https://www.cnn.com/ $P; sleep 30
ui() { timeout 40 adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb shell cat /sdcard/u.xml | grep -oP '(text|content-desc)="\K[^"]+' | grep -v '^ *$' | head -${1:-14}; }
tap() { timeout 40 adb shell uiautomator dump /sdcard/u.xml >/dev/null; B=$(adb shell cat /sdcard/u.xml | grep -oP "(text|content-desc)=\"$1\"[^>]*bounds=\"\K[^\"]+" | head -1); echo "TAP $1 $B"; [ -n "$B" ] && adb shell input tap $(echo $B | tr '[],' '   ' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}'); }
head -c 200000 /dev/zero > .github/t/v.mp4
setsid nohup timeout 420 python3 -m http.server 8000 -d .github/t </dev/null >/dev/null 2>&1 &
WEB=$!; trap "kill $WEB" EXIT
adb shell am start -W -a android.intent.action.VIEW -d http://10.0.2.2:8000/ $P; sleep 25; echo TESTPAGE; ui 20
tap "POPLINK"; sleep 8; echo AFTERPOPUP; ui 20
tap "القائمة"; sleep 4; tap "عرض على التلفاز"; sleep 4; echo TV; ui 12
adb shell input keyevent 4; sleep 3
tap "الدرع"; sleep 3; echo SHIELD; ui 12; adb shell input keyevent 4; sleep 2
adb shell am start -W -a android.intent.action.VIEW -d https://www.hurriyet.com.tr/ $P; sleep 35
tap "القائمة"; sleep 4; tap "المواقع المحظورة"; sleep 4; echo BLOCKED; ui 60; adb shell input keyevent 4; sleep 2
adb shell am start -W -a android.intent.action.VIEW -d https://m.facebook.com/ $P; sleep 30; echo FACEBOOK; ui 15
adb logcat -d -s Sitr:* AndroidRuntime:E | cut -c1-600 | tail -40
adb shell pidof $P || { echo "::error::app died"; exit 1; }
adb logcat -d -s Sitr:I | grep -q 'shield ready' || { echo "::error::shield not ready"; exit 1; }
