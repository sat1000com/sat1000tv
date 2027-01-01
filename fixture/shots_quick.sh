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
touch /tmp/photos; adb shell am start -n $A; sleep 16; adb shell input keyevent 4; sleep 1; go "index.php?p=lang&to=ar"; sleep 8; go "index.php?p=ad&id=3"; shot a1 7; adb shell input swipe 200 700 900 700 150; shot a2 3; adb shell input tap 540 600; shot a3-full 4; adb shell input keyevent 4; sleep 1; go "index.php?p=search"; shot a4-cards 7; go "app:seo"; shot a5-seo 5
go "index.php?p=theme&to=green"; sleep 2; adb shell wm size 1200x1920; adb shell wm density 240; sleep 3; go "index.php?p=ad&id=5"; shot b1-tab 8
adb logcat -d | grep -iE "FATAL" -A12 | tail -30 > shots/crash.txt
