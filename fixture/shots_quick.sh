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
touch /tmp/photos; adb shell cmd overlay enable com.android.internal.systemui.navbar.threebutton; sleep 3
adb uninstall $P; curl -sL -o /tmp/old.apk https://github.com/sat1000com/sat1000tv/releases/download/baladna-native/Baladna.apk; adb install /tmp/old.apk; adb shell monkey -p $P -c android.intent.category.LAUNCHER 1; sleep 12; shot a0-old-ask 1; adb uninstall $P; adb install -r android/app/build/outputs/apk/site/debug/*.apk
adb shell am start -n $A; sleep 12; shot a1-ask 1; tapt "ليرة تركية"; sleep 1; tapt "متابعة"; sleep 2; go "index.php?p=ad&id=3"; sleep 7; adb shell input tap 540 800; shot a2-gal 4; adb shell input swipe 200 1100 900 1100 150; shot a3-next 2; tapt "تكبير"; shot a4-zoom 2; adb shell input keyevent 4; shot a5-back 3; adb shell input keyevent 4; shot a6-back2 3
go "index.php?p=ad&id=3"; sleep 5; adb shell input tap 540 800; sleep 3; tapt "إغلاق"; shot a7-closed 2
adb shell cmd overlay disable com.android.internal.systemui.navbar.threebutton; sleep 3; adb shell input tap 540 800; shot b1-gesture 4
adb shell pm clear $P; adb shell cmd overlay enable com.android.internal.systemui.navbar.threebutton; adb shell wm size 720x1600; adb shell wm density 320; adb shell settings put system font_scale 1.5; adb shell am start -n $A; sleep 12; shot c1-small-ask 1; adb shell input keyevent 4; shot c2-after-back 2; go "index.php?p=ad&id=3"; sleep 7; adb shell input tap 360 550; shot c3-small-gal 4
adb logcat -d | grep -iE "FATAL" -A12 | tail -30 > shots/crash.txt
