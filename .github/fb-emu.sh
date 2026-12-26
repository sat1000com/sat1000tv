set -x
P=com.kazzaz.sat1000; mkdir -p out
adb root; sleep 3; adb wait-for-device
adb install -r -g $(ls android/app/build/outputs/apk/full/release/*.apk) || exit 1
adb logcat -c
s(){ adb exec-out screencap -p > out/$1.png; }
adb shell am start -n $P/.HomeActivity; sleep 25; s 1home
adb shell am start -n $P/.FbActivity; sleep 8; s 2fb
K=$(adb shell cat /data/data/$P/shared_prefs/sat.xml | grep fbCode | grep -oE '[0-9]{6}' | head -1); echo "code=$K"
adb forward tcp:8877 tcp:8877; B=http://127.0.0.1:8877
curl -s -m5 $B/ | head -c 100; echo
curl -s -m5 -d "k=000000" $B/ping; echo; curl -s -m5 -d "k=$K" $B/ping; echo
curl -s -m5 -d "k=$K&u=https://evil.com/facebook.com" $B/play; echo
curl -s -m5 --data-urlencode "k=$K" --data-urlencode "u=شاهد https://www.facebook.com/cnn/videos/10155529876156509/" $B/play; echo
sleep 22; s 3play; curl -s -m5 -d "k=$K" $B/state; echo
curl -s -d "k=$K&c=toggle" $B/cmd; sleep 2; curl -s -d "k=$K" $B/state; echo
curl -s -d "k=$K&c=toggle" $B/cmd; curl -s -d "k=$K&c=fwd" $B/cmd; sleep 3; curl -s -d "k=$K" $B/state; echo
curl -s -d "k=$K&u=https://www.facebook.com/watch/?v%3D647537299265662" $B/play; echo; sleep 20; s 4second; curl -s -d "k=$K" $B/state; echo
curl -s -d "k=$K&u=https://www.facebook.com/radiokicksfm/videos/3676516585958356/" $B/play; echo; sleep 30; s 5web; curl -s -d "k=$K" $B/state; echo
curl -s -d "k=$K&c=stop" $B/cmd; sleep 4; s 6list
adb shell am start -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "https://www.facebook.com/cnn/videos/10155529876156509/" -n $P/.FbShareActivity; sleep 5; s 7share
adb shell input keyevent 4; adb shell input keyevent 3; sleep 3
curl -s -m5 -d "k=$K&u=https://fb.watch/abc" $B/play; echo
adb shell am force-stop $P; X=/data/data/$P/shared_prefs/sat.xml
adb shell "sed -i 's/<string name=\"fbCode\">\(.*\)<\/string>/&<string name=\"fbTvCode\">\1<\/string>/' $X"; adb shell grep fbTv $X
adb shell wm size 1080x2340; adb shell wm density 420; adb shell am start -n $P/.HomeActivity; sleep 12; s 8phone
adb shell am start -n $P/.FbActivity; sleep 5; s 9phonefb
adb shell am start -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "https://www.facebook.com/cnn/videos/10155529876156509/" -n $P/.FbShareActivity; sleep 7; s a_share; sleep 12; s b_played; curl -s -d "k=$K" $B/state; echo
adb logcat -d -b crash | tail -40; adb logcat -d | grep -E "AndroidRuntime|FATAL" | head -20
true
