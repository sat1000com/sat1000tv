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
echo 3 > /tmp/enter; adb shell am start -n $A; sleep 8; go "index.php?p=login"; sleep 5; tapt "تسجيل الدخول باستخدام Google"; sleep 6; adb shell am start -a android.intent.action.VIEW -d "baladna://auth?code=good" $P; sleep 9; go "index.php"; sleep 6; tapt "لاحقاً"
go "app:bell"; shot a1 5; tapt "اختر من أصوات هاتفي"; shot a2-picker 5; adb shell uiautomator dump /sdcard/u.xml; adb pull /sdcard/u.xml shots/pick.xml; tapt "Pixel Sounds"; sleep 3; adb shell input tap 480 1075; shot a3-picked 3; adb shell input tap 1009 212; sleep 2; shot a3b 1; adb shell input keyevent 4; shot a4-back 2; go "app:bell"; sleep 3
echo 4 > /tmp/enter; shot a5-enter 13; adb shell dumpsys notification --noredact | grep -oE "mId='enter[^}]{0,260}" > shots/ch.txt
adb shell am force-stop $P; sleep 2; go "app:bell"; shot a6-after 7; tapt "جرس"; sleep 1; tapt "جرّب التنبيه الآن"; shot a7-bell3 2; adb shell dumpsys notification --noredact | grep -oE "mId='enter[^}]{0,260}" > shots/ch2.txt
adb shell wm size 720x1600; adb shell wm density 320; adb shell settings put system font_scale 1.5; adb shell am force-stop $P; sleep 2; go "index.php"; sleep 9; tapt "لاحقاً"; go "app:bell"; sleep 3; adb shell input swipe 350 1200 350 700 300; shot c1-small 3
adb logcat -d | grep -iE "FATAL" -A12 | tail -30 > shots/crash.txt
