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
alive(){ echo "ALIVE $1: $(adb shell getprop sys.boot_completed 2>&1 | tr -d '\r') free=$(free -m | awk 'NR==2{print $7}')"; }
LOGIN; go "index.php?p=account"; sleep 9; tapt "لاحقاً"; shot b1-acc 2; alive acc; adb shell input swipe 500 1600 500 900 500; shot b2-acc2 2; alive sc1; adb shell input swipe 500 1600 500 900 500; shot b3-acc3 2; adb shell input swipe 500 1600 500 700 400; adb shell input swipe 500 1600 500 700 400; shot b5-acc4 2; alive sc2
go "app:rates"; sleep 4; adb shell input tap 540 520; sleep 2; tapt "دينار كويتي"; sleep 2; tapt "أحدده بنفسي"; sleep 1; tapt "حفظ سعر الصرف"; shot g4-saved 2; alive rates
go "index.php?p=seller&id=1"; shot h1-member 8; adb shell input swipe 500 1600 500 800 500; shot h2-member2 2; go "index.php?p=seller&id=8"; shot h3-other 7; alive member
touch /tmp/kill_sessions; go "index.php?p=favorites"; shot c1-killed 7; alive killed; go "index.php?p=account"; shot c2-still 6; alive still; echo "BACKS $(cat /tmp/stay_backs)"
go "index.php?p=profile"; sleep 7; alive prof; adb shell wm size 1200x1920; adb shell wm density 240; sleep 2; alive size; go "index.php?p=account"; shot d1-tab 8; alive tab; adb shell input swipe 500 1600 500 500 400; shot d2-tab2 2; go "index.php?p=profile"; shot d3-tabprof 8; go "index.php?p=seller&id=1"; shot d4-tabmember 7; alive tabprof
adb shell wm size 720x1600; adb shell wm density 320; adb shell settings put system font_scale 1.5; sleep 2; go "index.php?p=account"; shot e1-small 8; adb shell input swipe 300 1300 300 300 400; shot e2-small2 2; adb shell input swipe 300 1300 300 300 400; shot e3-small3 2; go "index.php?p=profile"; shot e4-smallprof 7; alive small
adb shell settings put system font_scale 1.0; go "index.php?p=lang&to=en"; sleep 9; go "index.php?p=account"; shot f1-en 7; go "index.php"; shot f2-home 5; alive en
sudo dmesg 2>/dev/null | tail -5
adb logcat -d | grep -iE "FATAL" -A12 | tail -30 > shots/crash.txt
