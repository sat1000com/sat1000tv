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
sleep 30; tap "القائمة"; sleep 4; tap "فتح هذا الفيديو من يوتيوب مباشرة"; sleep 4; tap "فتح مباشرة"; sleep 40; echo "UI direct"; ui 40
adb shell dumpsys audio | grep -iE "state:started" | head -5
adb shell input tap 540 500; sleep 15; ui 25; adb shell dumpsys audio | grep -iE "state:started" | head -5
adb logcat -d -s Sitr:* AndroidRuntime:E | cut -c1-600 | tail -40
adb shell pidof $P || { echo "::error::app died"; exit 1; }
adb logcat -d -s Sitr:I | grep -q 'shield ready' || { echo "::error::shield not ready"; exit 1; }
