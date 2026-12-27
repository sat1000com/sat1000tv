T=$(mktemp -d); cp -r fixture/stub/* site/files/* $T/; rm -f /tmp/stub.db; cd $T; php -S 127.0.0.1:8097 >/dev/null 2>$T/err & php -S 127.0.0.1:8098 -t $T >/dev/null 2>&1 & sleep 1; B=http://127.0.0.1:8097; c(){ curl -s --noproxy '*' "$@"; }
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

# ---- فيسبوك ----
S(){ grep -o 'state=[a-f0-9]*' | cut -d= -f2; }; go(){ c $1 $loc "$B/oauth-facebook.php?go=1$2"; }; F="-b $T/f -c $T/f"; ADM="-b $T/web -c $T/web"
ok "fb off ping" "$(c "$B/oauth-facebook.php?ping")" baladna-fb-0
ok "setup needs admin" "$(c -o /dev/null -w %{http_code} "$B/oauth-facebook.php?setup=1")" 403
X=$(c $ADM "$B/oauth-facebook.php?setup=1"|grep -o '_csrf" value="[^"]*'|cut -d'"' -f3)
ok "setup without csrf" "$(c $ADM -o /dev/null -w %{http_code} -d app_id=1234567890 "$B/oauth-facebook.php?setup=1")" 419
P=$(c $ADM -d _csrf=$X -d app_id=1234567890 -d app_secret=abcdef0123456789abcdef0123456789 -d on=1 "$B/oauth-facebook.php?setup=1"); ok "setup saved" "$(echo "$P"|grep -c 'تم الحفظ ✅')" 1; ok "secret never shown" "$(echo "$P"|grep -c abcdef0123456789)" 0
ok "fb on ping" "$(c "$B/oauth-facebook.php?ping")" baladna-fb-1
ok "app -> fb" "$(c $F $loc "$B/app-login.php?c=$C&via=fb")" "$B/oauth-facebook.php?go=1"
L=$(go "$F"); echo "$L"|grep -q '^https://www.facebook.com/v25.0/dialog/oauth?client_id=1234567890&redirect_uri=http%3A%2F%2F127.0.0.1%3A8097%2Foauth-facebook.php&state=' && echo "ok  dialog url"
ok "wrong state refused" "$(c $F "$B/oauth-facebook.php?code=new&state=zz"|grep -c 'انتهت صلاحية')" 1
Q=$(go "$F"|S); ok "new member -> app page" "$(c $F $loc "$B/oauth-facebook.php?code=new&state=$Q")" "$B/app-login.php"
P=$(c $F "$B/app-login.php"); K=$(echo "$P"|grep -o 'auth?code=[a-f0-9]*'|head -1|cut -d= -f2); rm -f $T/jar; ok "app exchange" "$(c $A -d do=exchange -d code=$K -d v=$V $B/app-login.php)" '{"ok":true,"msg":"سامر"}'
rm -f $T/f; Q=$(go "$F"|S); ok "second login same member, browser" "$(c $F $loc "$B/oauth-facebook.php?code=new&state=$Q")" "$B/index.php?p=account"; ok "one account only" "$(sqlite3 /tmp/stub.db 'select count(*) from users' 2>/dev/null || php -r 'echo (new PDO("sqlite:/tmp/stub.db"))->query("select count(*) from users")->fetchColumn();')" 3
rm -f $T/f; c $F $loc "$B/app-login.php?c=$C&via=fb" >/dev/null; Q=$(go "$F"|S); P=$(c $F "$B/oauth-facebook.php?code=own&state=$Q"); ok "existing email is not taken over" "$(echo "$P"|grep -c 'لديك حساب عندنا') $(c $F $B/index.php)" "2 GUEST"
c $F $loc "$B/index.php?p=google" >/dev/null; ok "prove by google" "$(c $F $loc "$B/oauth-google.php?code=1&state=1")" "$B/app-login.php"; c $F "$B/app-login.php" | grep -q 'baladna://auth' && echo "ok  back to app"
rm -f $T/f; Q=$(go "$F"|S); c $F $loc "$B/oauth-facebook.php?code=own&state=$Q" >/dev/null; ok "now fb opens own account" "$(c $F $B/index.php)" "USER أيمن"
rm -f $T/f; Q=$(go "$F"|S); rm -f $T/f; sqlite3 /tmp/stub.db "delete from fb_accounts where fb_id=222" 2>/dev/null || php -r '(new PDO("sqlite:/tmp/stub.db"))->exec("delete from fb_accounts where fb_id=222");'; Q=$(go "$F"|S); c $F "$B/oauth-facebook.php?code=own&state=$Q" >/dev/null; c $F $loc "$B/index.php?p=google&code=1" >/dev/null; c $F "$B/oauth-facebook.php?go=1" | grep -q "تم الربط" && echo "ok  browser link after proof"; rm -f $T/f; Q=$(go "$F"|S)
ok "no email" "$(c $F "$B/oauth-facebook.php?code=nomail&state=$Q"|grep -c 'بلا بريد')" 2; Q=$(go "$F"|S); ok "bad code" "$(c $F "$B/oauth-facebook.php?code=bad&state=$Q"|grep -c 'لم يقبل')" 1
Q=$(go "$F"|S); ok "cancel" "$(c $F "$B/oauth-facebook.php?error=access_denied&state=$Q"|grep -c 'ألغيت')" 1
Q=$(go "$ADM" "&link=1"|S); ok "link taken fb refused" "$(c $ADM "$B/oauth-facebook.php?code=new&state=$Q"|grep -c 'بعضو آخر')" 1
ok "delete page" "$(c "$B/oauth-facebook.php?delete=1"|grep -c 'Data deletion')" 2
php -r '$d=new PDO("sqlite:/tmp/stub.db");$d->exec("CREATE TABLE IF NOT EXISTS ads(id,views,user_id,status);CREATE TABLE IF NOT EXISTS ratings(user_id,seller_id,stars,created_at);DELETE FROM ads;DELETE FROM ratings;INSERT INTO ads VALUES(5,120,1,\"active\"),(6,9,1,\"pending\");INSERT INTO ratings VALUES(2,1,5,0),(3,1,4,0)");try{$d->exec("ALTER TABLE users ADD COLUMN verified INT DEFAULT 0");}catch(Throwable $e){}$d->exec("UPDATE users SET verified=1 WHERE id=1");'
ok "cards data, hidden ads excluded" "$(c "$B/app-cards.php?ids=5,6,x,7')")" '{"5":{"v":120,"a":4.5,"n":2,"ok":true}}'; ok "cards empty" "$(c "$B/app-cards.php")" "{}"
pkill -f 127.0.0.1:8098
grep -iE "warning|fatal|notice" $T/err | head || true; pkill -f 127.0.0.1:8097
