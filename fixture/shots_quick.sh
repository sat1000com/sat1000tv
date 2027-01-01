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
touch /tmp/photos; adb shell am start -n $A; sleep 16; tapt "اعرضها كما كتبها البائع"; sleep 1; go "index.php?site=all"; sleep 5; adb shell input swipe 500 1700 500 500 250; adb shell input swipe 500 1700 500 500 250; adb shell input swipe 500 1700 500 500 250; shot a1-ar-cards 3; go "index.php?p=ad&id=3"; shot a2-ar-ad 6
adb shell pm clear $P; adb shell am start -n $A; sleep 14; go "index.php?p=lang&to=en"; sleep 8; tapt "Show as the seller wrote"; sleep 2; shot b1-home 3; adb shell input swipe 500 1700 500 500 250; adb shell input swipe 500 1700 500 500 250; shot b2-cards 3; go "index.php?p=cats"; shot b3-cats 7; go "index.php?p=ad&id=3"; shot b4-ad 7; adb shell input swipe 500 1700 500 500 500; shot b5-ad2 2; go "app:smart"; sleep 3; adb shell input tap 500 400; adb shell input text "apartment%sfor%srent%sin%sAleppo"; shot b6-smart 3; adb shell input keyevent 4; go "app:settings"; shot b7-set 3; go "index.php?p=login"; shot b8-login 5; go "index.php?p=search"; shot b9-list 6
go "index.php?p=login"; sleep 4; adb shell input tap 540 1415; sleep 1; adb shell input text a@b.co; adb shell input keyevent 61; adb shell input text test1234; adb shell input keyevent 4; sleep 1; adb shell input tap 540 1850; sleep 5; go "index.php?p=account"; shot c1-acc 6; for i in 1 2 3; do adb shell input swipe 500 1700 500 700 250; done; shot c2-manage 2; go "app:lang"; shot c3-words 5; adb shell input tap 500 1500; shot c4-edit 2; adb shell input keyevent 4; adb shell input keyevent 4; go "index.php?p=post&cat=5"; shot c5-post 6; go "index.php?p=messages"; shot c6-msg 5
go "index.php?p=lang&to=ar"; sleep 8; go "app:lang"; shot d1-ar-words 5
adb shell wm size 720x1600; adb shell wm density 320; adb shell settings put system font_scale 1.5; go "index.php?p=lang&to=en"; sleep 9; go "index.php"; shot e1-small-home 6; go "index.php?p=ad&id=3"; shot e2-small-ad 7; go "index.php?p=cats"; shot e3-small-cats 7
adb logcat -d | grep -iE "FATAL" -A12 | tail -30 > shots/crash.txt
