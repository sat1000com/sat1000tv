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
echo 3 > /tmp/enter; adb shell am start -n $A; sleep 8; go "app:bell"; shot a0-guest 3; adb shell dumpsys activity services $P | grep -c BellService > shots/svc-guest.txt
go "index.php?p=login"; sleep 5; tapt "تسجيل الدخول باستخدام Google"; sleep 6; adb shell am start -a android.intent.action.VIEW -d "baladna://auth?code=good" $P; sleep 9; go "index.php"; sleep 6; tapt "لاحقاً"
go "app:bell"; shot a1-screen 5; adb shell dumpsys activity services $P > shots/svc.txt; echo 4 > /tmp/enter; shot a2-enter 13; adb shell dumpsys notification --noredact > shots/n1.txt; adb shell input keyevent 3; sleep 2; echo 7 > /tmp/enter; shot a3-home-many 13; adb shell cmd statusbar expand-notifications; shot a4-shade 3; adb shell cmd statusbar collapse
adb shell am kill $P; adb shell input keyevent 223; sleep 3; echo 8 > /tmp/enter; sleep 30; adb shell dumpsys notification --noredact > shots/n2.txt; adb shell dumpsys audio | grep -A25 -i "playback activity\|players:" | head -60 > shots/audio.txt; adb shell input keyevent 224; adb shell wm dismiss-keyguard; sleep 2
go "app:bell"; sleep 3; tapt "فقاعة"; sleep 2; tapt "جرّب التنبيه الآن"; shot b1-test 2; adb shell dumpsys notification --noredact > shots/n3.txt; adb shell input swipe 500 1700 500 500 300; shot b2-down 2
go "app:bell"; adb shell input swipe 500 600 500 1900 300; sleep 9; adb shell dumpsys deviceidle whitelist | grep -c baladna > shots/w.txt; tapt "السماح بالعمل في الخلفية"; shot b3-battery 3; adb shell input keyevent 4; sleep 2
adb shell input tap 130 250; adb shell uiautomator dump /sdcard/u.xml; adb pull /sdcard/u.xml shots/bell.xml
adb shell cmd statusbar expand-notifications; sleep 2; tapt "إيقاف"; shot c1-off 3; adb shell cmd statusbar collapse; adb shell dumpsys activity services $P > shots/svc2.txt; shot c2-screen 2
adb shell logcat -d | grep -iE "FATAL|ForegroundService|BellService|baladna:bell" -A8 | tail -60 > shots/crash.txt
