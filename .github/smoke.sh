# Starts the browser, opens a page and a YouTube video, and fails if it crashes or the shield does not come up.
set -x
P=site.kazzaz.sitr
for h in inv.nadeko.net invidious.nerdvpn.de yt.chocolatemoo53.com invidious.tiekoetter.com; do
  curl -sL -m 25 -A "Mozilla/5.0 (Android 14; Mobile; rv:162.0) Gecko/162.0 Firefox/162.0" -o p.html -w "PROBE $h %{http_code}\n" "https://$h/watch?v=aqz-KE-bpKQ&local=true"
  grep -oiP '<title>[^<]*|<source src="[^"]{0,60}' p.html | head -3
done
adb install x64.apk
adb logcat -c
adb shell am start -W -n $P/.MainActivity; sleep 20
adb shell am start -W -a android.intent.action.VIEW -d https://www.cnn.com/ $P; sleep 30
adb shell am start -W -a android.intent.action.VIEW -d 'https://www.youtube.com/watch?v=aqz-KE-bpKQ' $P
ui() { adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb shell cat /sdcard/u.xml | grep -oP '(text|content-desc)="\K[^"]+' | grep -v '^ *$' | head -${1:-14}; }
for i in 1 2 3 4 5; do sleep 22; echo "UI $i"; ui; done
ui 60
adb logcat -d -s Sitr:* AndroidRuntime:E | cut -c1-600 | tail -40
adb shell pidof $P || { echo "::error::app died"; exit 1; }
adb logcat -d -s Sitr:I | grep -q 'shield ready' || { echo "::error::shield not ready"; exit 1; }
