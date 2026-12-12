# SAT 1000 TV

## المحتويات
- admin/index.html : لوحة التحكم. افتحها في المتصفح، عدّل كل شيء، ثم صدّر config.json
- android/ : مشروع التطبيق (Kotlin + ExoPlayer)
- .github/workflows/build.yml : بناء APK تلقائياً على GitHub

## الخطوات
1. ارفع config.json إلى: https://kazzaz.site/sat1000/config.json
   (أو غيّر الرابط من إعدادات التطبيق)
2. بناء APK بطريقتين:
   - GitHub: ارفع المجلد كاملاً إلى مستودع جديد ← تبويب Actions ← Build APK ← حمّل الملف من Artifacts
   - Android Studio: افتح مجلد android ← Build ← Build APK
3. ثبّت APK على الجوال أو الشاشة أو جهاز Android TV

## ملاحظات
- المؤشر: زر OK = تشغيل، ضغطة مطوّلة = إضافة للمفضلة (أو ضغطة مطوّلة باللمس)
- أي تعديل في لوحة التحكم يظهر في التطبيق عند «تحديث السيرفرات» دون إعادة بناء
- لاستخدام مفتاح توقيع خاص للنشر غيّر signingConfig في app/build.gradle.kts

## نشر التحديث على بلدنا (kazzaz.site/sat1000/)
ارفع إلى مجلد sat1000 في الاستضافة:
- website/index.html  ← صفحة التحميل (kazzaz.site/sat1000/)
- SAT1000TV.apk       ← الملف الناتج من GitHub Actions (artifact: upload-to-kazzaz)
- config.json         ← من لوحة التحكم، مع «أحدث إصدار» = 1.1
عند كل تحديث: ارفع رقم versionCode و versionName في app/build.gradle.kts، ابنِ APK، استبدل الملف، وغيّر «أحدث إصدار» في لوحة التحكم.
