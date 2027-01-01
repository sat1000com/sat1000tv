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
LOGIN(){ go "index.php?p=login"; sleep 5; adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null; python3 - <<'P'
import re,subprocess,time
s=open('/tmp/u.xml',encoding='utf8').read(); e=[list(map(int,re.findall(r'\d+',b))) for b in re.findall(r'class="android.widget.EditText"[^>]*bounds="([^"]*)"',s)]
b=e[0]; subprocess.run(['adb','shell','input','tap',str((b[0]+b[2])//2),str((b[1]+b[3])//2)])
P
sleep 2; adb shell input text a@b.co; adb shell input keyevent 61; sleep 1; adb shell input text test1234; sleep 1; adb shell input keyevent 66; sleep 1; adb shell input keyevent 4; sleep 2; tapt "دخول" 0; sleep 4; }
sleep 25; tapt "Wait"; sleep 2; tapt "Close app"; adb shell am start -n $A; sleep 12; tapt "Wait"; sleep 1; go "index.php?p=lang&to=ar"; sleep 9; echo 2 > /tmp/gate; adb shell am force-stop $P; adb shell am start -n $A; sleep 9; go "index.php?p=ad&id=3"; sleep 5; go "index.php?p=ad&id=5"; sleep 5; go "index.php?p=ad&id=3"; shot a1-again 4; go "index.php?p=ad&id=7"; shot a2-gate 5; go "index.php?p=login"; shot a3-login 5
LOGIN; shot a4-after 3; go "index.php?p=account"; shot b1-acc 7; adb shell input swipe 500 1600 500 700 400; shot b2-acc2 2; adb shell input swipe 500 1600 500 600 400; adb shell input swipe 500 1600 500 600 400; shot b3-acc3 2; go "app:gate"; shot b4-gateset 4
go "app:rates"; shot g1-rates 5; adb shell input tap 540 520; shot g2-drop 3; tapt "دينار كويتي"; sleep 2; tapt "أحدده بنفسي"; shot g3-kwd 2; tapt "حفظ سعر الصرف"; shot g4-saved 2; go "index.php?p=profile"; shot p1-prof 8; adb shell input tap 300 1500; sleep 1; adb shell input swipe 500 1600 500 700 400; shot p2-prof2 2; for i in 1 2 3; do adb shell input swipe 500 1600 500 500 300; done; shot p3-prof3 2; tapt "حفظ ومتابعة التغييرات"; shot p4-saved 5
touch /tmp/kill_sessions; go "index.php?p=favorites"; shot c1-killed 7; go "index.php?p=account"; shot c2-still 6; echo "BACKS $(cat /tmp/stay_backs)"; ls -la /tmp/stay_key
adb shell wm size 1200x1920; adb shell wm density 240; sleep 2; go "index.php?p=account"; shot d1-tab 8; adb shell input swipe 500 1600 500 500 400; shot d2-tab2 2; go "index.php?p=profile"; shot d3-tabprof 8
adb shell wm size 720x1600; adb shell wm density 320; adb shell settings put system font_scale 1.5; sleep 2; go "index.php?p=account"; shot e1-small 8; adb shell input swipe 300 1300 300 300 400; shot e2-small2 2; adb shell input swipe 300 1300 300 300 400; shot e3-small3 2; go "index.php?p=profile"; shot e4-smallprof 7
adb shell settings put system font_scale 1.0; go "index.php?p=lang&to=en"; sleep 9; go "index.php?p=account"; shot f1-en 7; go "index.php"; shot f2-home 5
adb logcat -d | grep -iE "FATAL" -A12 | tail -30 > shots/crash.txt
