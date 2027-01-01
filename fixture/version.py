"""ملف وصف النسخة الذي يقرؤه التطبيق عند طلب التحديث"""
import re, json, hashlib, os
g = open('android/app/build.gradle.kts').read(); code = int(re.search(r'versionCode = (\d+)', g)[1]); name = re.search(r'versionName = "([^"]+)"', g)[1]
notes = open('android/notes.txt', encoding='utf8').read().strip(); ntr = open('android/notes_tr.txt', encoding='utf8').read().strip(); nen = open('android/notes_en.txt', encoding='utf8').read().strip(); H = lambda p: hashlib.sha256(open(p, 'rb').read()).hexdigest()
json.dump(dict(code=code, name=name, url='https://github.com/sat1000com/sat1000tv/releases/download/baladna-native/Baladna.apk', sha256=H('Baladna.apk'), notes=notes, notes_tr=ntr, notes_en=nen), open('version.json', 'w'), ensure_ascii=False)
# تجربة التحديث على المحاكي: نفس ملف التجربة يُقدَّم كأنه نسخة أحدث
d = 'android/app/build/outputs/apk/site/debug/'; f = d + [x for x in os.listdir(d) if x.endswith('.apk')][0]
json.dump(dict(code=code + 1, name='تجريبي', url='http://10.0.2.2:8080/upd/a.apk', sha256=H(f), notes=notes, notes_tr=ntr, notes_en=nen), open('/tmp/upd.json', 'w'), ensure_ascii=False); open('/tmp/upd.apk', 'wb').write(open(f, 'rb').read()); print(open('version.json').read())
