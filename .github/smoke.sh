# Starts the browser, opens a page, and fails if it crashes or the shield does not come up.
set -x
P=site.kazzaz.sitr
adb install x64.apk
adb logcat -c
adb shell am start -W -n $P/.MainActivity; sleep 25
adb shell am start -W -a android.intent.action.VIEW -d https://www.cnn.com/ $P; sleep 45
adb shell am start -W -a android.intent.action.VIEW -d 'https://www.youtube.com/watch?v=aqz-KE-bpKQ' $P; sleep 40
adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb shell cat /sdcard/u.xml | grep -oP '(text|content-desc)="\K[^"]+' | head -30
adb logcat -d -s Sitr:* AndroidRuntime:E GeckoSession:W | cut -c1-600 | tail -60
adb shell pidof $P || { echo "::error::app died"; exit 1; }
adb logcat -d -s Sitr:I | grep -q '"ready":true' || { echo "::error::shield not ready"; exit 1; }
