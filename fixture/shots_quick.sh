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
touch /tmp/photos; adb shell am start -n $A; sleep 12; tapt "دولار أمريكي"; sleep 1; tapt "متابعة"; sleep 2; go "index.php?p=ad&id=3"; sleep 7; adb shell input swipe 500 1700 500 700 600; shot a1 2; adb shell input swipe 500 1600 500 700 600; shot a2 2; tapt "الوصف"; shot a3-desc 2; tapt "الموقع"; shot a4-loc 2
go "index.php?p=ad&id=5"; sleep 7; adb shell input swipe 500 1700 500 700 600; shot a5 2; adb shell input swipe 500 1600 500 900 600; shot a6 2
go "index.php?p=login"; sleep 5; adb shell input tap 540 1415; sleep 1; adb shell input text a@b.co; adb shell input keyevent 61; adb shell input text test1234; adb shell input keyevent 4; sleep 1; tapt "دخول" 0; sleep 4; go "index.php?p=ad&id=3"; sleep 7; adb shell input swipe 500 1500 500 900 500; shot b1-urg 2
tapt "★ 4.7"; sleep 3; tapt "أعجبني" 0 0; shot b3-faces 2; go "index.php?p=seller&id=9"; shot b2-seller 6
go "app:settings"; shot d1-set 4; adb shell input swipe 500 1700 500 500 500; shot d2-set 2; go "app:stats"; shot e1-app 5; adb shell input swipe 500 1700 500 700 500; shot e2-app 2; go "index.php"; sleep 3; go "app:stats"; sleep 4; tapt "زوار الويب"; shot e3-web 2; adb shell input swipe 500 1800 500 600 500; shot e4-web 2; adb shell input swipe 500 1800 500 600 500; shot e5-web 2
adb shell wm size 720x1600; adb shell wm density 320; adb shell settings put system font_scale 1.5; sleep 3; go "index.php?p=ad&id=3"; sleep 9; adb shell input swipe 350 1200 350 300 600; shot c1-small 2; go "index.php?p=lang&to=tr"; sleep 8; go "index.php?p=ad&id=3"; sleep 8; adb shell input swipe 350 1200 350 300 600; shot c2-small-tr 2
go "app:settings"; shot f1-tr-set 4; go "index.php?p=lang&to=ar"; sleep 7; go "app:settings"; shot f2-small-set 4; go "app:stats"; sleep 4; tapt "زوار الويب"; adb shell input swipe 350 1300 350 500 500; shot f3-small-web 2
adb logcat -d | grep -iE "FATAL" -A12 | tail -30 > shots/crash.txt
