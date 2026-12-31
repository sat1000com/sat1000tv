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
adb shell am start -n $A; sleep 9; go "index.php?p=cats"; shot a1 6; adb shell input tap 700 650; shot a2-open 5
go "index.php?p=login"; sleep 5; tapt "تسجيل الدخول باستخدام Google"; sleep 6; adb shell am start -a android.intent.action.VIEW -d "baladna://auth?code=good" $P; sleep 9
go "index.php"; sleep 6; tapt "لاحقاً"; go "index.php?p=ad&id=3"; sleep 6; tapt "⚡ اجعله"; sleep 3; go "index.php?p=cats"; shot b1 2; shot b2 5; shot b3 25; shot b4 7; tapt "كيا سبورتاج"; shot b5-ad 5
adb shell wm size 720x1600; adb shell wm density 320; adb shell settings put system font_scale 1.5; adb shell am force-stop $P; sleep 2; go "index.php"; sleep 9; tapt "لاحقاً"; go "index.php?p=cats"; shot c1-small 6; shot c2-small 7
touch /tmp/urg0; go "index.php"; sleep 4; go "index.php?p=cats"; shot d1-empty 7; rm -f /tmp/urg0
touch /tmp/trfull; go "index.php?p=lang&to=tr"; sleep 8; tapt "Sonra"; go "index.php?p=cats"; shot e1-tr 8; rm -f /tmp/trfull
adb shell settings put system font_scale 1.15; adb shell wm size 1200x1920; adb shell wm density 240; adb shell am force-stop $P; sleep 2; go "index.php?p=lang&to=ar"; sleep 9; tapt "لاحقاً"; go "index.php?p=cats"; shot f1-tablet 7
adb logcat -d | grep -iE "FATAL" -A12 | tail -30 > shots/crash.txt
