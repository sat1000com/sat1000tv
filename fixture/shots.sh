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
adb shell am start -n $A; sleep 10; adb shell wm size 1200x1920; adb shell wm density 320; adb shell settings put system font_scale 1.15; sleep 5; go "index.php"; shot 23-tablet-crimson 6; adb shell input swipe 500 1500 500 500 300; shot 24-tablet-2 2; for i in 1 2; do adb shell input swipe 500 1500 500 600 250; done; shot 24-tablet-ads 3; go "index.php?p=cats"; shot 24-tablet-cats 4
adb shell am force-stop $P; adb shell wm size reset; adb shell wm density reset; adb shell settings put system font_scale 1.0; sleep 4
adb shell am start -n $A; shot 01-home 12; go "index.php?p=turkey"; shot 01b-locked 2
adb shell input swipe 500 1700 500 500 300; shot 02-home2 2
go "app:smart?t=%D8%B4%D9%82%D8%A9%20%D9%84%D9%84%D8%A5%D9%8A%D8%AC%D8%A7%D8%B1%20%D9%81%D9%8A%20%D8%A5%D8%B3%D8%B7%D9%86%D8%A8%D9%88%D9%84%20%D8%A3%D9%82%D9%84%20%D9%85%D9%86%2020%20%D8%A3%D9%84%D9%81"; shot 03-smart
tapt "ابحث"; shot 04-search; tapt "تصفية"; shot 05-filter 3; adb shell input keyevent 4
go "index.php?p=ad&id=6"; sleep 4; go "index.php?p=ad&id=7"; sleep 4; go "app:recent"; shot 06b-recent 4; go "index.php?p=ad&id=3"; shot 06-ad; adb shell input swipe 500 1700 500 400 300; shot 07-ad2 2
tapt "حسابي"; tapt "دخول"; shot 08-login
tapt "تسجيل الدخول باستخدام Google"; sleep 5; adb shell dumpsys activity activities | grep -m1 -i resumed; adb shell am start -a android.intent.action.VIEW -d "baladna://auth?code=bad" $P; shot 08b-bad 3
adb shell am start -n $A --es go "index.php?p=login"; sleep 3; tapt "تسجيل الدخول باستخدام Google"; sleep 4; adb shell am start -a android.intent.action.VIEW -d "baladna://auth?code=good" $P; shot 08c-google 4
adb shell input swipe 500 1800 500 300 200; shot 08d-mid 1; adb shell input swipe 500 1800 500 100 120; adb shell input swipe 500 1800 500 100 120; adb shell input swipe 500 1800 500 100 120; sleep 2; tapt "تسجيل الخروج"; shot 08d-ask 2; tapt "نعم"; shot 08d-out 4; go "index.php?p=login"; sleep 3
adb shell input tap 540 1415; sleep 1; adb shell input text a@b.co; adb shell input keyevent 61; adb shell input text test1234; adb shell input keyevent 4; sleep 1; shot 09-login2 1; tapt "دخول" 0; sleep 1
sleep 3; go "index.php?p=my-ads"; shot 09b-myads 4; tapt "حذف نهائي"; sleep 2; tapt "نعم"; shot 09c-deleted 4; go "app:recent"; shot 09d-recent 4; tapt "الرئيسية"; sleep 2; for i in 1 2 3 4 5; do adb shell input swipe 500 1700 500 300 200; done; shot 09e-home 3; curl -s "http://127.0.0.1:8080/__del?id=7"; go "app:recent"; shot 09f-recent 5; curl -s "http://127.0.0.1:8080/__del?id=0"
adb shell uiautomator dump /sdcard/u.xml; shot 10-after 3
go "index.php?p=account"; shot 11-account; go "index.php?p=messages"; shot 12-messages; go "index.php?p=chat&id=1"; shot 13-chat
adb shell input tap 650 2105; shot 13c-tap 2; adb shell input text Hello; adb shell input keyevent 4; shot 13d-typed 2; adb shell input tap 95 2110; shot 13b-sent; go "index.php?p=search&cat=3"; shot 14a-empty; adb shell pm grant $P android.permission.ACCESS_COARSE_LOCATION; adb emu geo fix 37.13 36.20; adb shell input tap 540 2080; shot 14-post 5; tapt "مثال: تويوتا"; adb shell input text Hyundai_Tucson; adb shell input keyevent 4; adb shell input swipe 500 1500 500 900 300; sleep 1; tapt "مثال: 650000"; adb shell input text 650000; adb shell input keyevent 4; sleep 1; tapt "🤝"; tapt "📍 حدّد"; shot 14b-gps 18; adb shell input swipe 500 700 500 1900 200; sleep 1; tapt "هيونداي"; sleep 1; tapt "كيا"; shot 14c-changed 4; adb shell input swipe 500 1700 500 500 300; shot 15-post2 2
for i in 1 2 3; do adb shell input swipe 500 1500 500 500 200; done; sleep 2; shot 15b-bottom 1; tapt "الوصف" 0 200; sleep 1; adb shell input text Very_good_car_2019; adb shell input keyevent 4; sleep 1; for i in 1 2 3; do adb shell input swipe 500 1500 500 500 200; done; sleep 2; shot 15c-filled 1; tapt "نشر الإعلان"; shot 15c-published 5
go "index.php?p=feed"; shot 16-feed; go "index.php?p=cats&id=2"; shot 17-cats; go "index.php?p=page"; shot 18-page
tapt "الرئيسية"; sleep 2; go "index.php"; sleep 4; for i in 1 2 3; do adb shell input swipe 500 1600 500 700 250; done; shot 48-cards 3; tapt "المفضلة"; sleep 2; shot 49-fav 2; tapt "مركبات"; shot 50-filter 4; go "index.php?p=lang&to=tr"; shot 40-tr-home 9; adb shell input swipe 500 1700 500 500 300; shot 41-tr-home2 2; go "index.php?p=cats&id=2"; shot 42-tr-cat 5; go "index.php?p=search&cat=3"; shot 43-tr-empty 5; go "index.php?p=account"; shot 44-tr-account 6; go "app:settings"; shot 45-tr-settings 3; go "app:smart"; shot 46-tr-smart 4; go "index.php?p=post&cat=3"; shot 47-tr-post 5; go "index.php?p=lang&to=ar"; sleep 6
go "index.php?p=theme&to=gold"; sleep 1; go "index.php"; shot 19-gold; go "index.php?p=theme&to=crimson"; shot 20-crimson; go "index.php?p=theme&to=green"; go "index.php?p=cats"; shot 21-allcats; go "app:settings"; shot 22-settings; tapt "تحديث التطبيق"; shot 28-upd-ask 3; adb shell appops set $P REQUEST_INSTALL_PACKAGES allow; tapt "تحديث الآن"; shot 29-upd-load 7; tapt "Update"; shot 29b-upd-done 9; adb shell dumpsys package $P | grep -m1 versionCode; go "app:settings"; shot 30-upd-after 2; adb shell input keyevent 3; shot 31-launcher 2; adb shell input swipe 500 1900 500 500 200; shot 32-drawer 3
adb shell wm size reset; adb shell wm density reset; adb shell settings put system font_scale 1.3; sleep 2; go "app:settings"; shot 25-bigfont-settings 4; go "index.php?p=account"; sleep 3; shot 26-bigfont-account 3; adb shell input swipe 500 1800 500 100 200; adb shell input swipe 500 1800 500 100 200; shot 27-bigfont-account2 2; adb shell settings put system font_scale 1.0
sleep 1; adb logcat -d -b crash > shots/crash.txt; adb logcat -d | grep -iE "AndroidRuntime|FATAL" | tail -40 >> shots/crash.txt; cat shots/crash.txt; tail -30 /tmp/php.log
