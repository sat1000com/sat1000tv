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
ok(){ [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; }
up(){ ok && return; pkill -9 -f qemu-system; sleep 3; ("$ANDROID_HOME/emulator/emulator" -port 5554 -avd test -no-window -gpu swiftshader_indirect -no-snapshot -noaudio -no-boot-anim >/tmp/emu.log 2>&1 &); for i in $(seq 1 40); do sleep 4; ok && break; done; sleep 15; adb install -r android/app/build/outputs/apk/site/debug/*.apk; adb shell settings put global hide_error_dialogs 1; adb shell am start -n $A; sleep 12; go "index.php?p=lang&to=ar"; sleep 8; }
sleep 15; up; adb shell am start -n $A; sleep 10; go "index.php?p=lang&to=ar"; sleep 8
say(){ sleep 2; adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; if ok; then echo "RESULT $1 alive"; else echo "RESULT $1 DEAD"; tail -3 /tmp/emu.log; fi; }
up; go "app:lab?n=10"; sleep 8; say lab10; up; go "app:lab?n=11"; sleep 8; say lab11
up; LOGIN; sleep 20; say login-only; go "app:settings"; sleep 9; say login-settings; up; go "app:lab?n=8"; sleep 8; say login-lab8; go "index.php?p=notifications"; sleep 9; say login-notif
up; go "index.php?p=account"; sleep 10; say account; up; go "index.php?p=login"; sleep 10; say loginpage; up; go "index.php?p=profile"; sleep 12; say profile; up; go "index.php?p=seller&id=1"; sleep 10; say member; up; go "index.php?p=my-ads"; sleep 9; say myads
up; adb shell input keyevent 3; LOGIN; adb shell am force-stop $P; adb shell am start -n $A; sleep 20; say cold-home; go "index.php?p=account"; sleep 2; adb exec-out screencap -p > shots/acc-2s.png; sleep 3; adb exec-out screencap -p > shots/acc-5s.png; say account2
