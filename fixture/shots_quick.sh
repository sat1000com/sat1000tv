set -x; P=site.kazzaz.app.test; A=$P/site.kazzaz.app.MainActivity; mkdir -p shots
ADB=$(which adb); adb(){ timeout 60 "$ADB" "$@"; }
adb install -r android/app/build/outputs/apk/site/debug/*.apk; adb logcat -c
shot(){ sleep "${2:-4}"; adb exec-out screencap -p > shots/$1.png; }
go(){ adb shell "am start -n $A --es go '$1'"; }
tapt(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null; python3 - "$1" "${2:-0}" "${3:-0}" <<'P'
import re,sys,subprocess,html
s=html.unescape(open('/tmp/u.xml',encoding='utf8').read().replace('&quot;','').replace('&lt;','').replace('&gt;','').replace('&amp;','+')); l=[m for m in re.finditer(r'<node [^>]*>',s) if 'text="'+sys.argv[1] in m[0] or 'content-desc="'+sys.argv[1] in m[0]]
if not l: print('NOTFOUND',sys.argv[1]); sys.exit()
b=list(map(int,re.findall(r'\d+',re.search(r'bounds="([^"]*)"',l[int(sys.argv[2])][0])[1]))); subprocess.run(['adb','shell','input','tap',str((b[0]+b[2])//2),str((b[1]+b[3])//2+int(sys.argv[3]))])
P
}
adb shell settings put global hide_error_dialogs 1
adb shell pm grant $P android.permission.ACCESS_COARSE_LOCATION; adb shell pm grant $P android.permission.POST_NOTIFICATIONS
touch /tmp/photos; adb shell am start -n $A; sleep 9; go "index.php?p=ad&id=3"; sleep 7
adb shell input swipe 200 600 900 600 600; shot a1-off-slow 2; go "index.php?p=ad&id=3"; sleep 5
for k in window_animation_scale transition_animation_scale animator_duration_scale; do adb shell settings put global $k 1; done; adb shell am force-stop $P; sleep 2; adb shell am start -n $A; sleep 8; go "index.php?p=ad&id=3"; sleep 7
adb shell input swipe 200 600 900 600 200; shot b1-right 2; adb shell input swipe 200 600 900 600 600; shot b2-right 2; adb shell input swipe 900 600 200 600 200; shot b3-left 2
tapt "عرض تلقائي"; sleep 1; adb shell input swipe 200 600 900 600 200; shot b4-autoswipe 2; shot b5-stays 5
adb shell input tap 540 600; sleep 3; adb shell input swipe 200 1100 900 1100 200; shot c1-full 2; adb shell input swipe 900 1100 200 1100 200; shot c2-fullback 2; adb shell input tap 80 1000; shot c3-tapleft 2; adb shell "input tap 300 1100 & sleep 0.12; input tap 300 1100"; shot c4-zoomleft 2; adb shell input swipe 300 1100 700 1100 400; shot c5-pan 1; tapt "إغلاق"; sleep 2; go "index.php?p=lang&to=tr"; sleep 7; go "index.php?p=ad&id=3"; sleep 6; adb shell input swipe 900 600 200 600 200; shot d1-tr 2
adb shell input keyevent 4; go "index.php?p=lang&to=ar"; sleep 7; go "index.php"; shot e1-home 7; adb shell input swipe 250 580 850 580 200; shot e2-banner 2; adb shell uiautomator dump /sdcard/u.xml; adb pull /sdcard/u.xml shots/home.xml
adb logcat -d | grep -iE "FATAL" -A12 | tail -30 > shots/crash.txt
