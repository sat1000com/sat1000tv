package site.kazzaz.adhan

import android.content.Context
import java.util.Locale

/** اللغات: العربية، التركية، الإنجليزية، الألمانية — تُختار تلقائياً حسب لغة الجهاز ومنطقته */
object I18n {
    val LANGS = listOf("auto", "ar", "tr", "en", "de")
    val LANG_NAMES = listOf("🌐 تلقائي حسب الجهاز", "🇸🇦 العربية", "🇹🇷 Türkçe", "🇬🇧 English", "🇩🇪 Deutsch")
    var lang = "ar"
    fun init(c: Context) {
        val set = Times.p(c).getString("lang", "auto")!!
        lang = if (set != "auto") set else { val l = Locale.getDefault().language; val cn = Locale.getDefault().country
            when { l == "ar" -> "ar"; l == "tr" || cn == "TR" -> "tr"; l == "de" || cn in listOf("DE", "AT", "CH") -> "de"; l == "en" -> "en"; else -> "en" } }
    }
    val rtl get() = lang == "ar"
    val locale get() = Locale(lang)
    private val D: List<Pair<String, Array<String>>> = listOf(
        "المساعد يعتمد على الذكاء الاصطناعي وقد يخطئ. للفتاوى الشخصية اسأل عالماً موثوقاً." to arrayOf("Asistan yapay zekâ kullanır ve hata yapabilir. Kişisel fetvalar için güvenilir bir âlime danışın.", "The assistant uses AI and may make mistakes. For personal rulings, ask a trusted scholar.", "Der Assistent nutzt KI und kann sich irren. Für persönliche Fatwas frag einen vertrauenswürdigen Gelehrten."),
        "ضع الجوال بشكل مستوٍ وأبعده عن المعادن. عندما يصبح السهم أخضر فأنت باتجاه القبلة." to arrayOf("Telefonu düz tutun ve metallerden uzak tutun. Ok yeşil olduğunda kıbleye dönüksünüz.", "Hold the phone flat, away from metal. When the arrow turns green you are facing the Qibla.", "Halte das Handy flach und fern von Metall. Wird der Pfeil grün, zeigst du zur Qibla."),
        "تعذّر جلب المواقيت — تأكد من الإنترنت ثم اضغط على اسم المدينة" to arrayOf("Vakitler alınamadı — interneti kontrol edip şehir adına dokunun", "Could not load times — check internet, then tap the city name", "Zeiten konnten nicht geladen werden — Internet prüfen und auf den Stadtnamen tippen"),
        "السلام عليكم 🌙 أنا مساعد أذان بلدنا. كيف أقدر أساعدك اليوم؟" to arrayOf("Esselamu aleyküm 🌙 Ben Baladna Ezan asistanıyım. Bugün nasıl yardımcı olabilirim?", "Assalamu alaikum 🌙 I'm the Baladna Adhan assistant. How can I help you today?", "Assalamu alaikum 🌙 Ich bin der Baladna-Adhan-Assistent. Wie kann ich dir heute helfen?"),
        "اسألني عن الأذكار والصلاة والسيرة ومعاني الآيات" to arrayOf("Zikirler, namaz, siyer ve ayetlerin anlamları hakkında sor", "Ask me about adhkar, prayer, the Seerah and the meanings of verses", "Frag mich zu Adhkar, Gebet, Sira und der Bedeutung von Versen"),
        "⏳ صوت الأذان لم يُنزّل بعد (يحتاج إنترنت)" to arrayOf("⏳ Ezan sesi henüz inmedi (internet gerekli)", "⏳ Adhan sound not downloaded yet (needs internet)", "⏳ Adhan-Ton noch nicht geladen (Internet nötig)"),
        "تشغيل الأذكار صوتياً تلقائياً بعد الأذان" to arrayOf("Ezandan sonra zikirleri otomatik çal", "Play adhkar automatically after the adhan", "Adhkar nach dem Adhan automatisch abspielen"),
        "ستظهر هنا الأذكار التي تضيفها الإدارة" to arrayOf("Yönetimin eklediği zikirler burada görünecek", "Adhkar added by the admin will appear here", "Vom Admin hinzugefügte Adhkar erscheinen hier"),
        "وقد يختلف يوماً حسب رؤية الهلال" to arrayOf("hilalin görülmesine göre bir gün değişebilir", "may differ by a day depending on moon sighting", "kann je nach Mondsichtung um einen Tag abweichen"),
        "✔ صوت الأذان محفوظ على الجهاز" to arrayOf("✔ Ezan sesi cihazda kayıtlı", "✔ Adhan sound saved on device", "✔ Adhan-Ton auf dem Gerät gespeichert"),
        "اشرح لي سورة الفاتحة باختصار" to arrayOf("Fatiha suresini kısaca açıkla", "Briefly explain Surah Al-Fatiha", "Erkläre kurz die Sura Al-Fatiha"),
        "ما الذي يُقال بعد الأذان؟" to arrayOf("Ezandan sonra ne söylenir?", "What is said after the adhan?", "Was sagt man nach dem Adhan?"),
        "حسب التوقيت المحلي لمدينة" to arrayOf("Yerel saate göre:", "Local time in", "Ortszeit in"),
        "جهازك لا يحتوي على بوصلة" to arrayOf("Cihazınızda pusula yok", "Your device has no compass", "Dein Gerät hat keinen Kompass"),
        "جاري تحميل المواقيت..." to arrayOf("Vakitler yükleniyor...", "Loading prayer times...", "Gebetszeiten werden geladen..."),
        "الشؤون الدينية التركية" to arrayOf("Diyanet İşleri", "Turkey Diyanet", "Diyanet (Türkei)"),
        "رابطة العالم الإسلامي" to arrayOf("Dünya İslam Birliği", "Muslim World League", "Islamische Weltliga"),
        "الهيئة المصرية العامة" to arrayOf("Mısır Genel Kurumu", "Egyptian Authority", "Ägyptische Behörde"),
        "تحديد موقعي تلقائياً" to arrayOf("Konumumu otomatik bul", "Detect my location", "Meinen Standort ermitteln"),
        "عدد الأذكار المحفوظة" to arrayOf("Kayıtlı zikir sayısı", "Saved adhkar", "Gespeicherte Adhkar"),
        "أمريكا الشمالية ISNA" to arrayOf("Kuzey Amerika ISNA", "North America ISNA", "Nordamerika ISNA"),
        "علّمني أذكار الصباح" to arrayOf("Bana sabah zikirlerini öğret", "Teach me the morning adhkar", "Bring mir die Morgen-Adhkar bei"),
        "كيف أخشع في الصلاة؟" to arrayOf("Namazda huşu nasıl olur?", "How can I focus in prayer?", "Wie werde ich im Gebet andächtig?"),
        "اختيار مدينة يدوياً" to arrayOf("Şehri elle seç", "Choose a city", "Stadt auswählen"),
        "جاري تحديد موقعك..." to arrayOf("Konumunuz bulunuyor...", "Finding your location...", "Standort wird ermittelt..."),
        "ما فضل صلاة الفجر؟" to arrayOf("Sabah namazının fazileti nedir?", "What is the virtue of Fajr prayer?", "Was ist der Vorzug des Fadschr-Gebets?"),
        "التنبيهات لكل صلاة" to arrayOf("Her vakit için uyarılar", "Alerts per prayer", "Hinweise je Gebet"),
        "الأذكار بعد الأذان" to arrayOf("Ezandan sonra zikirler", "Adhkar after the adhan", "Adhkar nach dem Adhan"),
        "حان الآن موعد أذان" to arrayOf("Ezan vakti:", "It is time for the adhan of", "Zeit für den Adhan:"),
        "تلقائي حسب الجهاز" to arrayOf("Otomatik (cihaz)", "Automatic (device)", "Automatisch (Gerät)"),
        "متبقي على الشروق" to arrayOf("Güneşin doğuşuna kalan", "Until sunrise", "Bis Sonnenaufgang"),
        "تحقق من الإنترنت" to arrayOf("İnterneti kontrol edin", "Check your internet", "Internet prüfen"),
        "أذكار بعد الصلاة" to arrayOf("Namaz sonrası zikirler", "Adhkar after prayer", "Adhkar nach dem Gebet"),
        "صامت (إشعار فقط)" to arrayOf("Sessiz (sadece bildirim)", "Silent (notification only)", "Stumm (nur Mitteilung)"),
        "تنبيه قبل الأذان" to arrayOf("Ezandan önce uyarı", "Alert before adhan", "Hinweis vor dem Adhan"),
        "يتوفر إصدار جديد" to arrayOf("Yeni sürüm mevcut", "A new version is available", "Eine neue Version ist verfügbar"),
        "متبقي على رمضان" to arrayOf("Ramazan'a kalan", "Until Ramadan", "Bis Ramadan"),
        "التاريخ المتوقع" to arrayOf("Tahmini tarih", "Expected date", "Voraussichtliches Datum"),
        "اقترب موعد صلاة" to arrayOf("Namaz vakti yaklaşıyor:", "Prayer time is near:", "Gebetszeit naht:"),
        "اسأل المساعد ←" to arrayOf("Asistana sor →", "Ask the assistant →", "Frag den Assistenten →"),
        "متبقي على أذان" to arrayOf("Ezana kalan:", "Until the adhan of", "Bis zum Adhan:"),
        "▶ تجربة الأذان" to arrayOf("▶ Ezanı dene", "▶ Test adhan", "▶ Adhan testen"),
        "التنبيه القادم" to arrayOf("Sonraki uyarı", "Next alert", "Nächster Hinweis"),
        "حان وقت الشروق" to arrayOf("Güneş doğdu", "It is sunrise", "Es ist Sonnenaufgang"),
        "أم القرى - مكة" to arrayOf("Ümmü'l-Kura - Mekke", "Umm al-Qura - Makkah", "Umm al-Qura - Mekka"),
        "تم تحديد موقعك" to arrayOf("Konumunuz belirlendi", "Location set", "Standort festgelegt"),
        "الصلاة القادمة" to arrayOf("Sonraki namaz", "Next prayer", "Nächstes Gebet"),
        "المساعد الذكي" to arrayOf("Akıllı Asistan", "Smart Assistant", "Intelligenter Assistent"),
        "اكتب سؤالك..." to arrayOf("Sorunu yaz...", "Type your question...", "Schreib deine Frage..."),
        "المجموع الكلي" to arrayOf("Toplam", "Total", "Gesamt"),
        "اتجاه القبلة" to arrayOf("Kıble yönü", "Qibla direction", "Qibla-Richtung"),
        "اضغط\nللتسبيح" to arrayOf("Tesbih\niçin dokun", "Tap\nto count", "Tippen\nzum Zählen"),
        "الذكر التالي" to arrayOf("Sonraki zikir", "Next dhikr", "Nächster Dhikr"),
        "طريقة الحساب" to arrayOf("Hesaplama yöntemi", "Calculation method", "Berechnungsmethode"),
        "إيقاف الأذان" to arrayOf("Ezanı durdur", "Stop adhan", "Adhan stoppen"),
        "خاطرة اليوم" to arrayOf("Günün düşüncesi", "Today's reflection", "Gedanke des Tages"),
        "° من الشمال" to arrayOf("° kuzeyden", "° from north", "° von Norden"),
        "مستوى الصوت" to arrayOf("Ses seviyesi", "Volume", "Lautstärke"),
        "رمضان كريم" to arrayOf("Hayırlı Ramazanlar", "Ramadan Kareem", "Ramadan Kareem"),
        "تنبيه قصير" to arrayOf("Kısa uyarı", "Short alert", "Kurzer Hinweis"),
        "صوت الأذان" to arrayOf("Ezan sesi", "Adhan sound", "Adhan-Ton"),
        "أذان بلدنا" to arrayOf("Baladna Ezan", "Baladna Adhan", "Baladna Adhan"),
        "اختر مدينة" to arrayOf("Şehir seç", "Choose a city", "Stadt wählen"),
        "تحديث جديد" to arrayOf("Yeni güncelleme", "New update", "Neues Update"),
        "أزرق سماوي" to arrayOf("Gök mavisi", "Sky blue", "Himmelblau"),
        "الإعدادات" to arrayOf("Ayarlar", "Settings", "Einstellungen"),
        "كم عن مكة" to arrayOf("km Mekke'ye", "km to Makkah", "km bis Mekka"),
        "أذان كامل" to arrayOf("Tam ezan", "Full adhan", "Voller Adhan"),
        "أسود ذهبي" to arrayOf("Siyah altın", "Black gold", "Schwarz-Gold"),
        "المواقيت" to arrayOf("Vakitler", "Times", "Zeiten"),
        "من رمضان" to arrayOf("Ramazan günü", "of Ramadan", "Ramadan-Tag"),
        "▶ استماع" to arrayOf("▶ Dinle", "▶ Listen", "▶ Anhören"),
        "المساعد" to arrayOf("Asistan", "Assistant", "Assistent"),
        "الأذكار" to arrayOf("Zikirler", "Adhkar", "Adhkar"),
        "الستايل" to arrayOf("Tema", "Style", "Design"),
        "المدينة" to arrayOf("Şehir", "City", "Stadt"),
        "القبلة" to arrayOf("Kıble", "Qibla", "Qibla"),
        "الساعة" to arrayOf("Saat", "at", "um"),
        "الدورة" to arrayOf("Tur", "Round", "Runde"),
        "يُكرّر" to arrayOf("Tekrar:", "Repeat", "Wiederholen:"),
        "الموقع" to arrayOf("Konum", "Location", "Standort"),
        "لاحقاً" to arrayOf("Sonra", "Later", "Später"),
        "الشروق" to arrayOf("Güneş", "Sunrise", "Sonnenaufgang"),
        "المغرب" to arrayOf("Akşam", "Maghrib", "Maghrib"),
        "العشاء" to arrayOf("Yatsı", "Isha", "Ischa"),
        "الخليج" to arrayOf("Körfez", "Gulf", "Golf"),
        "الكويت" to arrayOf("Kuveyt", "Kuwait", "Kuwait"),
        "الأردن" to arrayOf("Ürdün", "Jordan", "Jordanien"),
        "بنفسجي" to arrayOf("Mor", "Violet", "Violett"),
        "اليوم" to arrayOf("Bugün", "Day", "Tag"),
        "تصفير" to arrayOf("Sıfırla", "Reset", "Zurücksetzen"),
        "دقائق" to arrayOf("dakika", "minutes", "Minuten"),
        "موقعي" to arrayOf("Konumum", "My location", "Mein Standort"),
        "حسناً" to arrayOf("Tamam", "OK", "OK"),
        "تحديث" to arrayOf("Güncelle", "Update", "Aktualisieren"),
        "إيقاف" to arrayOf("Durdur", "Stop", "Stopp"),
        "الفجر" to arrayOf("Sabah", "Fajr", "Fadschr"),
        "الظهر" to arrayOf("Öğle", "Dhuhr", "Dhuhr"),
        "العصر" to arrayOf("İkindi", "Asr", "Asr"),
        "فرنسا" to arrayOf("Fransa", "France", "Frankreich"),
        "اللغة" to arrayOf("Dil", "Language", "Sprache"),
        "زمردي" to arrayOf("Zümrüt", "Emerald", "Smaragd"),
        "عنابي" to arrayOf("Bordo", "Burgundy", "Bordeaux"),
        "مرات" to arrayOf("kez", "times", "mal"),
        "بدون" to arrayOf("Yok", "None", "Keiner"),
        "ليلي" to arrayOf("Gece", "Night", "Nacht"),
        "قبل" to arrayOf("önce", "before", "vorher"),
        "بعد" to arrayOf("", "in", "in"),
        "قطر" to arrayOf("Katar", "Qatar", "Katar"))
    fun t2(s: String) = t(s)
    fun t(s: String): String {
        if (lang == "ar") return s
        val i = when (lang) { "tr" -> 0; "de" -> 2; else -> 1 }
        var r = s; for ((k, v) in D) if (r.contains(k)) r = r.replace(k, v[i])
        return r.replace("، ", ", ").replace("هـ", "AH")
    }
}
