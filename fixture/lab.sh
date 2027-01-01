V=$1; P=site.kazzaz.app.test; A=$P/site.kazzaz.app.MainActivity; mkdir -p shots; ADB=$(which adb); adb(){ timeout 40 "$ADB" "$@"; }
adb install -r android/app/build/outputs/apk/site/debug/*.apk; adb shell settings put global hide_error_dialogs 1; adb shell am start -n $A; sleep 30
"$ADB" logcat > shots/log-$V.txt 2>/dev/null &
go(){ adb shell "am start -n $A --es go '$1' --es lab '$V'" >/dev/null; }
tapt(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null; python3 - "$1" "${2:-0}" "${3:-0}" <<'P'
import re,sys,subprocess,html
s=html.unescape(open('/tmp/u.xml',encoding='utf8').read().replace('&quot;','').replace('&lt;','').replace('&gt;','').replace('&amp;','+')); l=[m for m in re.finditer(r'<node [^>]*>',s) if 'text="'+sys.argv[1] in m[0] or 'content-desc="'+sys.argv[1] in m[0]]
if not l: print('NOTFOUND',sys.argv[1]); sys.exit()
b=list(map(int,re.findall(r'\d+',re.search(r'bounds="([^"]*)"',l[int(sys.argv[2])][0])[1]))); subprocess.run(['adb','shell','input','tap',str((b[0]+b[2])//2),str((b[1]+b[3])//2+int(sys.argv[3]))])
P
}
LOGIN(){ go "index.php?p=login"; sleep 5; adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null; python3 - <<'P'
import re,subprocess,time
s=open('/tmp/u.xml',encoding='utf8').read(); e=[list(map(int,re.findall(r'\d+',b))) for b in re.findall(r'class="android.widget.EditText"[^>]*bounds="([^"]*)"',s)]
b=e[0]; subprocess.run(['adb','shell','input','tap',str((b[0]+b[2])//2),str((b[1]+b[3])//2)])
P
sleep 2; adb shell input text a@b.co; adb shell input keyevent 61; sleep 1; adb shell input text test1234; sleep 1; adb shell input keyevent 66; sleep 1; adb shell input keyevent 4; sleep 2; tapt "دخول" 0; sleep 4; }
go "index.php?p=lang&to=ar"; sleep 9
for i in 1 2 3; do go "app:mood"; sleep 7; adb shell dumpsys gfxinfo $P reset >/dev/null; sleep 3; echo "LAB $V mood$i $(adb shell dumpsys gfxinfo $P 2>&1 | grep -E 'Total frames|GPU memory|Total GPU' | tr -d '\r' | tr '\n' ' ')"; adb exec-out screencap -p > shots/$V-$i.png; adb shell input swipe 500 1600 500 700 400; sleep 3; echo "LAB $V scrolled$i $(adb shell getprop sys.boot_completed 2>&1 | tail -1)"; go "index.php"; sleep 5; done
LOGIN >/dev/null 2>&1; for i in 1 2 3; do go "index.php?p=account"; sleep 9; adb exec-out screencap -p > shots/$V-acc$i.png; adb shell input swipe 500 1600 500 700 400; sleep 2; go "index.php?p=profile"; sleep 6; go "app:mood"; sleep 6; adb exec-out screencap -p > shots/$V-in$i.png; echo "LAB $V account$i $(adb shell getprop sys.boot_completed 2>&1 | tail -1)"; done
echo "LAB $V END $(adb shell getprop sys.boot_completed 2>&1 | tail -1)"; kill %1; [ "$(adb shell getprop sys.boot_completed 2>/dev/null)" = 1 ] || tail -25 shots/log-$V.txt | cut -c1-220 | sed "s/^/LOGC /"
