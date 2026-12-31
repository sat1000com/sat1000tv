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
adb shell am start -n $A; sleep 9; go "index.php?p=ad&id=6"; sleep 4; go "index.php?p=ad&id=7"; sleep 4; go "app:recent"; sleep 4; go "index.php?p=ad&id=3"; shot a1 5
adb shell input swipe 500 1700 500 400 300; shot a2-down 3; adb shell input swipe 500 700 500 1900 300; shot a3-up 3
for n in 1 2 3 4 5 6; do adb shell input swipe 500 1500 500 1100 300; sleep 1; shot s$n 1; done; for n in 1 2 3; do adb shell input swipe 500 700 500 1900 200; sleep 1; adb shell input swipe 500 1700 500 400 200; sleep 1; done; shot z-alive 1
touch /tmp/photos; go "index.php?p=ad&id=3"; sleep 6; for n in 1 2 3 4; do adb shell input swipe 500 1700 500 400 300; sleep 1; adb shell input swipe 500 700 500 1900 300; sleep 1; done; shot z2-alive 1
adb logcat -d | grep -iE "FATAL" -A12 | tail -30 > shots/crash.txt
