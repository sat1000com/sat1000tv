#!/usr/bin/env bash
# نشر ملفات التطبيق. لا يُحذف الإصدار أبداً، بل تُستبدل ملفاته، فيبقى رابط التحميل يعمل حتى لو فشل النشر
set -u
R="$1"; F=(Baladna.apk); [ -f Baladna.aab ] && F+=(Baladna.aab)
[ -s Baladna.apk ] && [ -s version.json ] || { echo "files missing"; exit 1; }
[ "$(sha256sum Baladna.apk | cut -d' ' -f1)" = "$(python3 -c 'import json;print(json.load(open("version.json"))["sha256"])')" ] || { echo "sha mismatch"; exit 1; }
if ! gh release view baladna-native -R "$R" >/dev/null 2>&1; then gh release create baladna-native --prerelease -t "بلدنا — تطبيق أصلي" -n "تطبيق أندرويد أصلي لموقع kazzaz.site" -R "$R" || exit 1; fi
ok=; for i in 1 2 3; do gh release upload baladna-native "${F[@]}" --clobber -R "$R" && { ok=1; break; }; sleep 8; done; [ -n "$ok" ] || exit 1
# ملف الوصف آخراً، فلا يُعرض تحديث قبل وصول ملفه
for i in 1 2 3; do gh release upload baladna-native version.json --clobber -R "$R" && exit 0; sleep 8; done; exit 1
