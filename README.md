# سِتر
متصفح أندرويد خاص مكتوب بـ Kotlin ومحرك Mozilla Gecko، بلا خدمات جوجل.

## تحويله إلى APK
**بالكمبيوتر:** افتح مجلد `android` في أحدث إصدار من Android Studio، ثم اختر Build Variant باسم `arm64Release`، ثم Build > Generate APKs.

**عبر GitHub:** ضع محتوى هذا المجلد في مستودع (يمكن أن يكون خاصاً). يبدأ البناء وحده، ثم تجد `Sitr-apk` في Actions داخل آخر تشغيل.
- `Sitr.apk` للهواتف الحديثة، و`Sitr-old-phones.apk` للهواتف القديمة ذات 32 بت.
- لتثبيت التحديثات فوق النسخة السابقة أضف إلى المستودع السرّين `KEYSTORE` و`KEY_PASS`. بدونهما يتغير التوقيع في كل بناء، فتضطر إلى حذف التطبيق قبل تثبيت الجديد.

## التحديث الأمني
يصدر المحرك إصداراً جديداً كل بضعة أسابيع. غيّر رقم `162.+` في `android/app/build.gradle.kts` إلى رقم إصدار Firefox الحالي ثم أعد البناء.

## المصادر
الدرع في `android/app/src/main/assets/sitr/`. قوائم المنع: StevenBlack/hosts (MIT)، EasyList وEasyPrivacy وListe AR، وuBlock filters وAdGuard (GPLv3). محرك المنع @ghostery/adblocker (MPL 2.0)، ومصدر `engine.js` و`engine.bin` في `filters/`. المحرك Mozilla GeckoView (MPL 2.0).
