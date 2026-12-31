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
adb shell am start -n $A; sleep 9; go "index.php?p=login"; sleep 5; tapt "تسجيل الدخول باستخدام Google"; sleep 6; adb shell am start -a android.intent.action.VIEW -d "baladna://auth?code=good" $P; shot q0 9; go "index.php"; shot q1-ask 8; tapt "تحديث الآن"; shot q2-run 3; sleep 6; shot q3-done 1
go "index.php"; sleep 3; go "app:center"; sleep 5; adb shell input tap 160 1075; shot q4-back 2; tapt "نعم"; sleep 6; shot q5-returned 1
go "app:perms"; sleep 5; adb shell input tap 135 435; shot q6-on 4; go "app:perm?id=7"; sleep 5; tapt "عضو نشيط"; shot q7-rank 1; adb shell input swipe 500 1700 500 700 400; sleep 1; shot q8-low 1; adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb shell cat /sdcard/u.xml | grep -o 'text="[^"]*%[^"]*"[^>]*bounds="[^"]*"' | sed 's/ resource.* bounds/ bounds/' > shots/pct.txt; B=$(grep 200 shots/pct.txt | grep -o '\[[0-9]*,[0-9]*\]' | head -1 | tr -d '[]' | tr ',' ' '); adb shell input tap $(echo $B | awk '{print $1+30, $2+20}'); shot q9-pct 1; adb shell input swipe 500 1700 500 500 400; sleep 1; tapt "حفظ"; shot qa-saved 3; go "app:perm?id=7"; shot qb-again 5; go "index.php?p=account"; shot qc-account 4
adb logcat -d | grep -iE "FATAL" | tail > shots/crash.txt
