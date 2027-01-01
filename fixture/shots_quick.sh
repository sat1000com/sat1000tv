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
touch /tmp/photos; adb shell am start -n $A; sleep 8; go "app:seen"; shot a0-guest 4
go "index.php?p=login"; sleep 5; tapt "تسجيل الدخول باستخدام Google"; sleep 6; adb shell am start -a android.intent.action.VIEW -d "baladna://auth?code=good" $P; sleep 9; go "index.php"; sleep 6; tapt "لاحقاً"
go "app:bell"; sleep 3; adb shell input tap 130 430; shot a1-bell-off 3; adb shell dumpsys activity services $P | grep -c "ServiceRecord.*BellService" > shots/bell-off.txt
go "index.php?p=account"; sleep 4; adb shell input swipe 500 1700 500 700 300; shot a2-menu 2
go "app:seen"; shot b1-top 4; tapt "آخر 7 أيام"; shot b2-week 3; tapt "آيفون 15 برو ماكس 256"; shot b3-viewers 4; adb shell input swipe 500 1700 500 700 300; shot b4-down 2
go "index.php?p=ad&id=3"; sleep 6; adb shell input tap 155 205; shot b5-tools 3; tapt "من شاهد الإعلان"; shot b6-from-tools 4
adb shell wm size 720x1600; adb shell wm density 320; adb shell settings put system font_scale 1.5; adb shell am force-stop $P; sleep 2; go "index.php"; sleep 9; tapt "لاحقاً"; go "app:seen"; shot c1-small 5; go "app:seen?ad=3"; shot c2-small 5; go "app:bell"; shot c3-small-bell 5
adb logcat -d | grep -iE "FATAL" -A12 | tail -30 > shots/crash.txt
