T=$(mktemp -d); cp -r fixture/stub/* site/files/* $T/; rm -f /tmp/stub.db; cd $T; php -S 127.0.0.1:8097 >/dev/null 2>$T/err & sleep 1; B=http://127.0.0.1:8097; c(){ curl -s --noproxy '*' "$@"; }
ok(){ [ "$2" = "$3" ] && echo "ok  $1" || echo "FAIL $1: [$2] != [$3]"; }
V=$(head -c32 /dev/urandom|od -An -tx1|tr -d ' \n'); C=$(printf %s $V|sha256sum|cut -c1-64); J="-b $T/web -c $T/web"; A="-b $T/jar -c $T/jar"; loc='-o /dev/null -w %{redirect_url}'
ok ping "$(c $B/app-login.php?ping=1)" baladna-app-login-1
ok "plain site google unchanged" "$(c -c $T/n -b $T/n $loc "$B/oauth-google.php?code=1&state=1")" "$B/index.php?p=account"
ok "guest goes to google" "$(c $J $loc "$B/app-login.php?c=$C")" "$B/index.php?p=google"
ok "google start" "$(c $J $loc "$B/index.php?p=google")" https://accounts.google.com/x
ok "cancel returns to app page" "$(c $J $loc "$B/oauth-google.php?error=access_denied&state=1")" "$B/app-login.php"
c $J "$B/app-login.php" | grep -q "لم يكتمل" && echo "ok  cancel page"
c $J $loc "$B/app-login.php?c=$C" >/dev/null; ok "google return -> app page" "$(c $J $loc "$B/oauth-google.php?code=1&state=1")" "$B/app-login.php"
P=$(c $J "$B/app-login.php"); echo "$P" | grep -q 'http-equiv="refresh"' && echo "ok  auto return"; K=$(echo "$P"|grep -o 'auth?code=[a-f0-9]*'|head -1|cut -d= -f2)
W=$(printf 0%.0s $(seq 64)); ok "bad code" "$(c $A -d do=exchange -d code=$W -d v=$V $B/app-login.php|grep -c '"ok":false')" 1
ok "exchange" "$(c $A -d do=exchange -d code=$K -d v=$V $B/app-login.php)" '{"ok":true,"msg":"أيمن"}'; ok "app is logged in" "$(c $A $B/index.php)" "USER أيمن"
ok "code is single use" "$(c -d do=exchange -d code=$K -d v=$V $B/app-login.php|grep -c '"ok":false')" 1
P=$(c $J "$B/app-login.php?c=$C"); echo "$P"|grep -q refresh && echo "FAIL confirm needed" || echo "ok  already-signed-in asks first"; K=$(echo "$P"|grep -o 'auth?code=[a-f0-9]*'|head -1|cut -d= -f2)
ok "stolen code without secret" "$(c -d do=exchange -d code=$K -d v=$W $B/app-login.php|grep -c '"ok":false')" 1
ok "normal google later unaffected" "$(c $J $loc "$B/oauth-google.php?code=1&state=1")" "$B/index.php?p=account"
grep -iE "warning|fatal|notice" $T/err | head || true; pkill -f 127.0.0.1:8097
