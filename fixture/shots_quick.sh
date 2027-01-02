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
LOGIN(){ go "index.php?p=login&mail=1"; sleep 5; adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null; python3 - <<'P'
import re,subprocess,time
s=open('/tmp/u.xml',encoding='utf8').read(); e=[list(map(int,re.findall(r'\d+',b))) for b in re.findall(r'class="android.widget.EditText"[^>]*bounds="([^"]*)"',s)]
b=e[0]; subprocess.run(['adb','shell','input','tap',str((b[0]+b[2])//2),str((b[1]+b[3])//2)])
P
sleep 2; adb shell input text a@b.co; adb shell input keyevent 61; sleep 1; adb shell input text test1234; sleep 1; adb shell input keyevent 66; sleep 1; adb shell input keyevent 4; sleep 2; tapt "دخول" 0; sleep 4; }
sleep 25; tapt "Wait"; sleep 2; tapt "Close app"; adb shell am start -n $A; sleep 12; tapt "Wait"; sleep 1; go "index.php?p=lang&to=ar"; sleep 9; echo 2 > /tmp/gate; adb shell am force-stop $P; adb shell am start -n $A; sleep 9; go "index.php?p=ad&id=3"; sleep 5; go "index.php?p=ad&id=5"; sleep 5; go "index.php?p=ad&id=3"; shot a1-again 4; go "index.php?p=ad&id=7"; shot a2-gate 5; go "index.php?p=login"; shot a3-login 5
alive(){ echo "ALIVE $1: $(adb shell getprop sys.boot_completed 2>&1 | tr -d '\r') free=$(free -m | awk 'NR==2{print $7}')"; }
adb shell pm grant $P android.permission.RECORD_AUDIO; adb shell settings put system font_scale 1.0
later(){ go "index.php?p=account"; sleep 8; tapt "لاحقاً"; sleep 1; }
sz(){ adb shell input keyevent 3; adb shell am force-stop $P; sleep 2; adb shell wm size reset; sleep 2; adb shell wm size $2; adb shell wm density $3; adb shell settings put system font_scale $4; sleep 3; }
down(){ adb shell input swipe 300 1100 300 400 300; }
# LOGIN; go "index.php"; sleep 4; sz p 720x1600 320 1.3; go "index.php?p=theme&to=green"; sleep 8; later; n=0; for u in "index.php" "index.php?p=account" "index.php?p=seller&id=1" "index.php?p=seller&id=9" "index.php?p=ad&id=3" "index.php?p=search" "index.php?p=search&cat=3" "index.php?p=messages" "index.php?p=post" "index.php?p=my-ads" "index.php?p=feed" "index.php?p=profile" "app:smart" "app:regions" "app:center" "app:perms" "app:perm?id=7" "app:bell" "app:members" "app:gate" "app:land" "app:seen" "app:mood"; do n=$((n+1)); k=$(printf %02d $n); go "$u"; shot r$k-1 6; down; shot r$k-2 1; done; alive r
# for z in "a 640x1136 320 1.3" "c 1768x2208 420 1.0" "e 1920x1200 240 1.0" "f 2400x1080 420 1.0"; do sz $z; N=${z%% *}; later; go "app:settings"; shot $N-set 5; go "index.php?p=account"; shot $N-acc 7; adb shell input swipe 300 900 300 200 300; shot $N-acc2 1; go "app:mood"; shot $N-mood 6; done
# adb shell pm clear $P; adb shell am start -n $A; sleep 20; sz p 720x1600 320 1.3; go "index.php?p=login"; shot p-login 6; for z in "a 640x1136 320 1.3" "c 1768x2208 420 1.0" "e 1920x1200 240 1.0" "f 2400x1080 420 1.0"; do sz $z; N=${z%% *}; go "index.php?p=login"; shot $N-login 6; done; alive end
# for z in "p 720x1600 320 1.3" "a 640x1136 320 1.3" "f 2400x1080 420 1.0" "e 1920x1200 240 1.0"; do sz $z; N=${z%% *}; go "index.php?p=login"; shot $N-login 8; done
sz p 720x1600 320 1.0; LOGIN
# for z in "p 720x1600 320 1.3" "e 1920x1200 240 1.0" "f 2400x1080 420 1.0"; do sz $z; N=${z%% *}; later; go "app:settings"; shot $N-set 5; go "index.php?p=account"; shot $N-acc 7; adb shell input swipe 300 900 300 200 300; shot $N-acc2 1; go "app:mood"; shot $N-mood 6; adb shell input swipe 300 900 300 100 300; adb shell input swipe 300 900 300 100 300; shot $N-mood2 1; done; alive end
S(){ for c in 1 91 83 98; do go "index.php?p=cats&id=$c"; shot $1-$c 6; done; }; dn(){ for k in 1 2; do adb shell input swipe 300 $1 300 $2 300; done; }
sz t 1200x1920 320 1.0; later; sleep 6; tapt "لاحقاً"; sleep 1; S t; dn 1500 400; shot t-98b 1; go "index.php?p=cats&id=91"; sleep 4; dn 1500 400; shot t-91b 1; go "index.php?p=cats&id=71"; shot t-71 4; go "index.php?p=cats&id=2"; shot t-2 4
sz p 720x1600 320 1.3; later; S p; go "index.php?p=theme&to=green"; sleep 8; go "index.php?p=cats&id=1"; shot p-green 6; go "index.php?p=theme&to=gold"; sleep 8; go "index.php?p=cats&id=1"; shot p-gold 6; go "index.php?p=theme&to=crimson"; sleep 7
sz m 1080x2400 420 1.0; S m; sz a 640x1136 320 1.3; S a; go "index.php?p=lang&to=tr"; sleep 9; go "index.php?p=cats&id=1"; shot a-tr 6; sz f 2400x1080 420 1.0; go "index.php?p=cats&id=1"; shot f-tr 7; go "index.php?p=lang&to=ar"; sleep 8; go "index.php?p=cats&id=1"; shot f-1 6; sz e 1920x1200 240 1.0; go "index.php?p=cats&id=1"; shot e-1 8; alive end
adb logcat -d | grep -iE "FATAL" -A12 | tail -30 > shots/crash.txt
