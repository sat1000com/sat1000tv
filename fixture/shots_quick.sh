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
adb root; sleep 4; adb wait-for-device; adb push fixture/pinch.sh /data/local/tmp/p.sh
touch /tmp/photos; adb shell am start -n $A; sleep 9; go "index.php?p=ad&id=3"; shot a1 7; adb shell input swipe 200 600 900 600 200; shot a2-right 2; adb shell input swipe 200 600 900 600 200; shot a3-right 2; adb shell input swipe 900 600 200 600 200; shot a4-left 2; adb shell input tap 250 1160; shot a5-thumb 2
tapt "عرض تلقائي"; sleep 1; adb shell input swipe 200 600 900 600 200; shot a6-autoswipe 2; shot a7-stays 5
(adb shell sh /data/local/tmp/p.sh 8400 hold > shots/pinch.txt 2>&1 &); shot b1-pinch 3; shot b2-released 5
adb shell input tap 540 600; shot c0-full 3; adb shell sh /data/local/tmp/p.sh 16000; shot c1-pinch 2; adb shell input swipe 300 1100 800 1100 300; shot c2-pan 1; for i in 1 2 3; do adb shell input swipe 200 1100 900 1100 200; sleep 1; done; shot c3-edge 1; for i in 1 2 3 4; do tapt "تصغير"; sleep 1; done; adb shell input swipe 200 1100 900 1100 200; shot c4-swipe 2
adb logcat -d | grep -iE "FATAL" -A12 | tail -30 > shots/crash.txt
