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
adb shell pm grant $P android.permission.ACCESS_COARSE_LOCATION; adb shell pm grant $P android.permission.POST_NOTIFICATIONS; adb emu geo fix 28.98 40.21
adb shell am start -n $A; sleep 10; go "index.php?p=lang&to=tr"; sleep 9; go "index.php"; shot home 7; adb shell input swipe 500 1600 500 700 300; adb shell input swipe 500 1600 500 700 300; adb shell input swipe 500 1600 500 1000 300; shot home2 3
go "app:regions"; shot regions 6; go "app:smart?t=%C4%B0stanbul%20kiral%C4%B1k%20daire%2020%20bin%20alt%C4%B1"; shot smart 7; go "index.php?p=search&city=%C4%B0stanbul&max=20000"; shot results 7; go "index.php?p=ad&id=3"; shot ad 7; adb shell input swipe 500 1700 500 400 300; shot ad2 3
go "index.php?p=login"; shot login 5; tapt "Google ile giriş yap"; sleep 5; adb shell am start -a android.intent.action.VIEW -d "baladna://auth?code=good" $P; sleep 6
go "index.php?p=account"; shot account0 6; adb shell input swipe 500 1800 500 1300 600; shot account 2
go "index.php?p=profile"; shot prof 6; tapt "Fotoğrafını değiştir"; sleep 4; tapt "Karakter"; shot people 4; adb shell input keyevent 4
go "index.php?p=chat&id=1"; shot chat 5; go "index.php?p=ad&id=3"; sleep 6; tapt "★ 4.7"; shot soc 3; tapt "Beğen"; shot faces 2; tapt "😮"; sleep 2; tapt "Puanla"; shot stars 2
go "index.php?p=ad&id=3"; sleep 6; tapt "⚡ 3 gün"; shot urgon 3; go "index.php?p=cats"; shot quick 7; tapt "Acil"; shot urg 5; go "index.php?p=seller&id=9"; shot seller 6
go "index.php?p=post&cat=5"; shot post 6; tapt "Devam"; shot postcat 3; tapt "Devam"; shot postdet 3; adb shell input swipe 500 1600 500 900 300; adb shell input swipe 500 1600 500 700 300; shot postdet2 2; for i in 1 2 3 4; do adb shell input swipe 500 700 500 1700 200; done; adb shell input tap 400 1690; sleep 1; adb shell input text 920000; adb shell input keyevent 4; sleep 1; shot postprice 1; tapt "Devam"; shot place 4; tapt "📍"; shot place2 14
go "index.php?p=theme&to=gold"; sleep 1; go "index.php"; shot gold 6; go "index.php?p=theme&to=green"; sleep 1; go "index.php"; shot green 6; go "index.php?p=theme&to=crimson"; sleep 2; go "index.php?p=lang&to=ar"; shot arhome 9
adb logcat -d | grep -iE "FATAL" | tail > shots/crash.txt; tail -5 /tmp/php.log
