V=$1; P=site.kazzaz.app.test; A=$P/site.kazzaz.app.MainActivity; mkdir -p shots; ADB=$(which adb); adb(){ timeout 40 "$ADB" "$@"; }
adb install -r android/app/build/outputs/apk/site/debug/*.apk; adb shell settings put global hide_error_dialogs 1; adb shell am start -n $A; sleep 30
"$ADB" logcat > shots/log-$V.txt 2>/dev/null &
go(){ adb shell "am start -n $A --es go '$1' --es lab '$V'" >/dev/null; }
go "index.php?p=lang&to=ar"; sleep 9
for i in 1 2 3; do go "app:mood"; sleep 7; adb shell dumpsys gfxinfo $P reset >/dev/null; sleep 3; echo "LAB $V mood$i $(adb shell dumpsys gfxinfo $P 2>&1 | grep -E 'Total frames|GPU memory|Total GPU' | tr -d '\r' | tr '\n' ' ')"; adb exec-out screencap -p > shots/$V-$i.png; adb shell input swipe 500 1600 500 700 400; sleep 3; echo "LAB $V scrolled$i $(adb shell getprop sys.boot_completed 2>&1 | tail -1)"; go "index.php"; sleep 5; done
echo "LAB $V END $(adb shell getprop sys.boot_completed 2>&1 | tail -1)"; kill %1; tail -c 300000 shots/log-$V.txt > /tmp/l; mv /tmp/l shots/log-$V.txt
