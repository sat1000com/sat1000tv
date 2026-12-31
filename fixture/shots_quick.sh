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
touch /tmp/photos; adb shell am start -n $A; sleep 9; go "index.php?p=ad&id=3"; shot a1 7; tapt "عرض تلقائي"; shot a2-auto 5; adb shell input swipe 200 600 900 600 200; sleep 2; shot a3-swiped 1; adb shell input tap 540 1050; shot a4-thumb 2
tapt "تكبير"; shot f1-full 3; adb shell "input tap 700 1000 & sleep 0.12; input tap 700 1000"; shot f2-dtap 2; adb shell input swipe 700 1100 300 1100 400; shot f3-pan 1; tapt "تصغير"; sleep 1; tapt "تصغير"; sleep 1; tapt "تصغير"; shot f4-out 1; tapt "تكبير"; shot f5-btn 1; tapt "تصغير"; sleep 1; adb shell input tap 80 1000; shot f6-next 2; adb shell input tap 540 1000; shot f7-nobars 2; adb shell input tap 540 1000; sleep 1; tapt "إغلاق"; shot f8-closed 3
adb shell wm size 720x1600; adb shell wm density 320; adb shell settings put system font_scale 1.5; adb shell am force-stop $P; sleep 2; go "index.php?p=ad&id=3"; shot c1-small 10; tapt "تكبير"; shot c2-full 3; adb shell input keyevent 4
go "index.php?p=lang&to=tr"; sleep 7; go "index.php?p=ad&id=3"; shot e1-tr 7; tapt "Yakınlaştır"; shot e2-trfull 3; adb shell input keyevent 4
adb shell settings put system font_scale 1.15; adb shell wm size 1200x1920; adb shell wm density 240; adb shell am force-stop $P; sleep 2; go "index.php?p=lang&to=ar"; sleep 8; go "index.php?p=ad&id=3"; shot t1-tablet 7; tapt "تكبير"; shot t2-full 3
adb logcat -d | grep -iE "FATAL" -A12 | tail -30 > shots/crash.txt
