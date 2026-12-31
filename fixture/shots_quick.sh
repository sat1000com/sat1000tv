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
("$ADB" logcat -v time > shots/logcat.txt 2>&1 &)
touch /tmp/urg0; adb shell am start -n $A; sleep 9; shot x0-home 1; go "index.php?p=cats"; shot x1-empty 6
rm -f /tmp/urg0; touch /tmp/urg1; go "index.php"; sleep 4; go "index.php?p=cats"; shot x2-notimer 8
rm -f /tmp/urg1; go "index.php"; sleep 4; go "index.php?p=cats"; shot x3-timer 8; shot x4-timer 8
sudo dmesg | tail -25 > shots/dmesg.txt; free -m > shots/mem.txt; ls -laR /tmp/android-runner > shots/crashdb.txt 2>&1; tail -c 300000 shots/logcat.txt > shots/l; mv shots/l shots/logcat.txt
