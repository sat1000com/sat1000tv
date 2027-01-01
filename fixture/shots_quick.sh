set -x; P=site.kazzaz.app.test; A=$P/site.kazzaz.app.MainActivity; mkdir -p shots
ADB=$(which adb); adb(){ timeout 60 "$ADB" "$@"; }
adb shell getprop | grep -iE 'hwui|vulkan|renderengine|ro.hardware.egl'; adb shell setprop debug.hwui.renderer skiagl; adb install -r android/app/build/outputs/apk/site/debug/*.apk; adb logcat -c
fr(){ adb shell dumpsys gfxinfo $P reset >/dev/null; sleep 3; echo "FRAMES $1: $(adb shell dumpsys gfxinfo $P | grep -E 'Total frames' | tr -d '\r')"; }
shot(){ sleep "${2:-4}"; fr $1; adb exec-out screencap -p > shots/$1.png; }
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
adb shell pm grant $P android.permission.RECORD_AUDIO; LOGIN; go "index.php?p=account"; sleep 6; tapt "لاحقاً"
sz(){ N=$1; adb shell wm size $2; adb shell wm density $3; adb shell settings put system font_scale $4; sleep 3; go "index.php"; shot $N-home 5; go "app:mood"; shot $N-mood 5; go "index.php?p=ad&id=3"; shot $N-ad 5; go "index.php?p=account"; shot $N-acc 6; go "app:member?id=13"; shot $N-edit 6; go "index.php?p=seller&id=7"; shot $N-seller 5; go "app:mood"; sleep 3; tapt "🎙"; shot $N-write 2; adb shell input keyevent 4; sleep 1; alive $N; }
sz a 640x1136 320 1.3; sz c 1768x2208 420 1.0; sz e 1920x1200 240 1.0; sz f 2400x1080 420 1.0; go "index.php"; shot f-home2 6; go "index.php?p=post"; shot f-post 7; go "index.php?p=messages"; shot f-msgs 6; go "index.php?p=profile"; shot f-prof 7; go "index.php?p=chat&id=1"; shot f-chat 6; adb shell wm size 1920x1200; adb shell wm density 240; go "index.php?p=post"; shot e-post 7; go "index.php?p=search"; shot e-find 7; go "index.php?p=messages"; shot e-msgs 5
adb logcat -d | grep -iE "FATAL" -A12 | tail -30 > shots/crash.txt
