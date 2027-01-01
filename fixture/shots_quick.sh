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
idle(){ adb shell dumpsys gfxinfo $P reset >/dev/null; sleep 6; echo "MEASURE $1 $(adb shell dumpsys gfxinfo $P | grep -E 'Total frames|Janky frames:|90th|GPU 90|Total GPU memory|Total attached' -A0 | tr -d '\r' | tr '\n' ' ') up=$(adb shell uptime | tr -d '\r' | sed 's/.*load/load/') mem=$(adb shell dumpsys meminfo $P | grep -E 'TOTAL PSS|Graphics:|GL mtrack|EGL' | tr -d '\r' | tr -s ' ' | tr '\n' ' ')"; adb shell cat /proc/meminfo | grep -E "MemAvail" ; }
sleep 20; tapt "Wait"; adb shell am start -n $A; sleep 12; go "index.php?p=lang&to=ar"; sleep 9; idle home; LOGIN; go "index.php?p=account"; sleep 9; tapt "لاحقاً"; sleep 2; idle account; go "index.php?p=ad&id=3"; sleep 6; idle ad; go "index.php?p=cats"; sleep 5; idle cats; go "index.php?p=seller&id=1"; sleep 7; idle member
go "index.php?p=profile"; sleep 7; shot p1 1; idle profile; adb shell input swipe 500 1600 500 700 400; idle profile2; shot p2 1; go "app:settings"; sleep 4; idle settings; go "index.php?p=profile"; sleep 6; idle profile3; for i in 1 2 3; do go "index.php?p=account"; sleep 5; go "index.php?p=profile"; sleep 5; done; idle profile9; shot p9 1
adb logcat -d | grep -iE "FATAL|ANR in|lowmemorykiller|OutOfMemory" | tail -30 > shots/crash.txt
