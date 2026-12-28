package site.kazzaz.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/* المحرك الذكي: يعمل كله داخل الجهاز بدون إنترنت ولا مفاتيح */
data class CatNode(val id: String, val name: String, val depth: Int, val path: List<String>)
data class SmartIndex(val cats: List<CatNode>, val cities: List<String>, val countries: List<Pair<String, String>>, val names: Map<String, String>, val sorts: List<Pair<String, String>>, val labels: Map<String, String> = emptyMap())
data class Understood(val q: String, val cat: CatNode?, val city: String?, val country: Pair<String, String>?, val min: Long?, val max: Long?, val sort: Pair<String, String>?) {
    val empty get() = cat == null && city == null && country == null && min == null && max == null && sort == null
}
/** خيارات صفحة البحث */
class SearchOpt { var land by mutableStateOf<Land?>(null); var city by mutableStateOf<String?>(null); var min by mutableStateOf(""); var max by mutableStateOf(""); var sort by mutableStateOf(""); var hrs by mutableStateOf(0)
    val any get() = city != null || land != null || min.isNotBlank() || max.isNotBlank() || sort.isNotBlank() || hrs > 0
    fun clear() { city = null; land = null; min = ""; max = ""; sort = ""; hrs = 0 }
    /** ما اختاره المستخدم بيده يتقدّم على ما فُهم من كلامه */
    fun over(u: Understood?): Understood { var a = min.toLongOrNull() ?: u?.min; var b = max.toLongOrNull() ?: u?.max; if (a != null && b != null && a > b) { val x = a; a = b; b = x }
        return Understood(u?.q.orEmpty(), u?.cat, city ?: u?.city, if (city != null) null else land?.let { it.iso.lowercase() to it.name } ?: u?.country, a, b, if (sort.isNotBlank()) sort to "" else u?.sort) } }
data class AdDraft(val title: String, val price: String, val phone: String, val city: String?, val cat: CatNode?, val desc: String)

object Smart {
    fun norm(s: String): String {
        val b = StringBuilder()
        for (c in s.lowercase()) when (c) {
            in '\u064B'..'\u0652', '\u0640', '\u0307' -> {}
            'ı' -> b.append('i'); 'ş' -> b.append('s'); 'ç' -> b.append('c'); 'ğ' -> b.append('g'); 'ü' -> b.append('u'); 'ö' -> b.append('o'); 'â' -> b.append('a'); '’' -> b.append(' ')
            'أ', 'إ', 'آ', 'ٱ' -> b.append('ا'); 'ى' -> b.append('ي'); 'ة' -> b.append('ه'); 'ؤ' -> b.append('و'); 'ئ' -> b.append('ي')
            in '٠'..'٩' -> b.append('0' + (c - '٠')); in '۰'..'۹' -> b.append('0' + (c - '۰'))
            '،', '؛', '؟', '!', '?', '"', '\'', '(', ')', ':' -> b.append(' ')
            else -> b.append(c)
        }
        return b.toString().replace(Regex("\\s+"), " ").trim()
    }

    fun index(f: FormSpec): SmartIndex {
        fun sel(vararg n: String) = f.fields.firstOrNull { x -> x.type == "select" && x.name in n }
        val cats = ArrayList<CatNode>(); val stack = ArrayList<String>()
        for (o in sel("cat", "category_id", "category")?.options.orEmpty()) {
            if (o.value.isBlank() || o.value == "0") continue
            val depth = Regex("—").findAll(o.label.substringBefore(o.label.trimStart('—', ' ', '-'))).count()
            val name = o.label.trimStart('—', ' ', '-').trim()
            while (stack.size > depth) stack.removeAt(stack.size - 1)
            stack += name
            cats += CatNode(o.value, name, depth, stack.toList())
        }
        val nums = f.fields.filter { it.type == "number" }.map { it.name }
        return SmartIndex(cats, sel("city")?.options.orEmpty().filter { it.value.isNotBlank() }.map { it.value },
            sel("country", "cc")?.options.orEmpty().filter { it.value.isNotBlank() && it.value != "all" }.map { it.value to it.label },
            mapOf("cat" to (sel("cat", "category_id", "category")?.name ?: "cat"), "country" to (sel("country", "cc")?.name ?: "country"),
                "min" to (nums.getOrNull(0) ?: "min"), "max" to (nums.getOrNull(1) ?: "max"), "sort" to (sel("sort", "order")?.name ?: "sort")),
            sel("sort", "order")?.options.orEmpty().map { it.value to it.label }, sel("city")?.options.orEmpty().associate { it.value to it.label })
    }

    val PLAIN = SmartIndex(emptyList(), emptyList(), emptyList(), mapOf("cat" to "cat", "country" to "country", "min" to "min", "max" to "max", "sort" to "sort"), emptyList())
    /** قيم الترتيب في الموقع: الأدنى سعراً، الأعلى سعراً، الأكثر شيوعاً */
    fun sortKey(ix: SmartIndex?, kind: String): String? { fun f(vararg k: String) = ix?.sorts?.firstOrNull { s -> val n = norm(s.second); k.any { n.contains(it) } }?.first?.takeIf { it.isNotBlank() }
        return when (kind) { "low" -> f("ارخص", "الاقل سعر", "ucuz", "en dusuk"); "high" -> f("اغلي", "الاعلي سعر", "pahali", "en yuksek"); "pop" -> f("مشاهد", "شيوع", "goruntulen", "izlen", "populer") ?: "views"; else -> null } }

    // كلمات الناس اليومية ← أسماء أقسام الموقع
    private val SYN = mapOf(
        "سياره" to "مركبات", "سيارات" to "مركبات", "عربيه" to "مركبات", "araba" to "مركبات", "شقه" to "شقق", "شقق" to "شقق", "بيت" to "شقق", "منزل" to "شقق", "فيلا" to "فلل", "ارض" to "أراضي",
        "محل" to "محلات تجارية", "دكان" to "محلات تجارية", "مكتب" to "مكاتب", "مستودع" to "مستودعات", "جوال" to "موبايلات", "موبايل" to "موبايلات", "تلفون" to "موبايلات", "هاتف" to "موبايلات",
        "ايفون" to "آيفون", "iphone" to "آيفون", "سامسونغ" to "سامسونج", "samsung" to "سامسونج", "تاب" to "تابلت", "ايباد" to "تابلت", "لابتوب" to "لابتوب", "لاب" to "لابتوب", "كمبيوتر" to "كمبيوتر مكتبي",
        "تلفزيون" to "شاشات وتلفزيونات", "شاشه" to "شاشات وتلفزيونات", "كاميرا" to "كاميرات", "بلايستيشن" to "ألعاب فيديو", "براد" to "ثلاجات", "ثلاجه" to "ثلاجات", "غساله" to "غسالات", "مكيف" to "مكيفات",
        "فرن" to "أفران وغاز", "مكنسه" to "مكانس", "كنبه" to "صالونات وكنب", "كنب" to "صالونات وكنب", "سجاده" to "سجاد", "طاوله" to "طاولات وكراسي", "كرسي" to "طاولات وكراسي", "وظيفه" to "وظائف", "وظايف" to "وظائف",
        "عمل" to "وظائف", "شغل" to "وظائف", "موظف" to "أبحث عن موظف", "دراجه" to "دراجات نارية", "موتور" to "دراجات نارية", "سكوتر" to "سكوتر", "شاحنه" to "شاحنات", "كيا" to "كيا", "مرسيدس" to "مرسيدس",
        "مولده" to "مولدات", "تنظيف" to "تنظيف", "نقل" to "نقل وشحن", "صيانه" to "صيانة", "عسل" to "تمور وعسل", "تمر" to "تمور وعسل", "زيت" to "زيوت", "عبايه" to "عبايات", "حقيبه" to "حقائب", "ساعه" to "ساعات",
        "بي ام" to "بي إم دبليو", "bmw" to "بي إم دبليو", "toyota" to "تويوتا", "hyundai" to "هيونداي", "ميكانيكي" to "ميكانيك", "ونش" to "سحب سيارات (ونش)").mapValues { norm(it.value) }
    private val SYN_TR = mapOf("araba" to "Vasıta", "arac" to "Vasıta", "otomobil" to "Vasıta", "ev" to "Daire", "konut" to "Daire", "arazi" to "Arsa", "tarla" to "Arsa", "magaza" to "Dükkan", "telefon" to "Cep Telefonu", "cep" to "Cep Telefonu",
        "laptop" to "Dizüstü", "notebook" to "Dizüstü", "bilgisayar" to "Masaüstü", "televizyon" to "TV ve Monitör", "tv" to "TV ve Monitör", "monitor" to "TV ve Monitör", "playstation" to "Oyun Konsolu", "firin" to "Fırın ve Ocak", "ocak" to "Fırın ve Ocak",
        "koltuk" to "Koltuk Takımı", "masa" to "Masa ve Sandalye", "sandalye" to "Masa ve Sandalye", "yatak" to "Yatak Odası", "motor" to "Motosiklet", "is" to "İş İlanları", "eleman" to "Eleman Arıyorum", "nakliyat" to "Nakliye", "tamirat" to "Tamir", "saat" to "Akıllı Saat").mapValues { norm(it.value) }
    private val STOP = setOf("da", "de", "ta", "te", "icin", "var", "mi", "bir", "ve", "ile", "az", "fazla", "altinda", "alti", "ustu", "ustunde", "arasi", "arasinda", "lira", "liradan", "ucuz", "en", "pahali", "yeni", "satilik", "kiralik", "ilan", "ilani", "ilanlari", "ariyorum", "istiyorum", "بدي", "اريد", "ابحث", "ابغي", "عاوز", "عايز", "محتاج", "عن", "في", "من", "علي", "الي", "او", "و", "ب", "لي", "عندك", "شي", "شيء", "هل", "يوجد", "سعر", "سعره", "سعرها", "ليره", "ليرا", "تركي", "تركيه",
        "دولار", "يورو", "tl", "usd", "₺", "$", "€", "رخيص", "رخيصه", "ارخص", "اغلي", "احدث", "جديد", "الاكثر", "مشاهده", "للبيع", "للايجار", "ايجار", "اجار", "بيع", "شراء", "اعلان", "اعلانات", "مدينه", "قسم", "دوام", "مناسب", "مناسبه", "حدود", "بحدود", "تقريبا")

    private const val NUM = "(\\d[\\d.,]*)\\s*(الف|الاف|مليون|ملايين|k|bin|milyon|m)?(?![\\d])"
    fun number(d: String, unit: String?): Long? {
        val u = unit.orEmpty()
        var t = d.trimEnd('.', ',')
        val mul = when (u) { "الف", "الاف", "k", "bin" -> 1_000L; "مليون", "ملايين", "m", "milyon" -> 1_000_000L; else -> 1L }
        t = if (Regex("^\\d{1,3}([.,]\\d{3})+$").matches(t)) t.replace(Regex("[.,]"), "") else t.replace(',', '.')
        return t.toDoubleOrNull()?.let { (it * mul).toLong() }
    }

    private fun hasWord(t: String, w: String): Boolean = w.length > 1 && Regex("(^|\\s)(وب|بال|ب|ل|لل|و|ال|في)?" + Regex.escape(w) + "(?=\\s|$|[.,،/-])").containsMatchIn(t)
    private fun cut(t: String, w: String): String = t.replace(Regex("(^|\\s)(وب|بال|ب|ل|لل|و|ال|في)?" + Regex.escape(w) + "(?=\\s|$|[.,،/-])"), " ")
    private fun bare(c: String) = norm(c.substringBefore("(")).removePrefix("ال").trim()

    fun city(t: String, ix: SmartIndex): String? = ix.cities.filter { hasWord(t, norm(it)) || hasWord(t, bare(it)) || ix.labels[it]?.let { l -> hasWord(t, norm(l)) } == true || (it == "إسطنبول" && (hasWord(t, "اسطنبول") || hasWord(t, "استنبول") || hasWord(t, "istanbul"))) }.maxByOrNull { it.length }

    /** يجد القسم من اسم الموديل وحده: «توسان» تكفي للوصول إلى مركبات ‹ كورية ‹ هيونداي ‹ توسان */
    fun find(q: String, ix: SmartIndex): List<CatNode> { val w = norm(q).split(' ').filter { it.length > 1 && !it.matches(YEAR) }; if (w.isEmpty()) return emptyList()
        fun same(a: String, b: String) = a == b || a.length >= 3 && b.startsWith(a) || b.length >= 4 && a.startsWith(b) && a.length - b.length <= 2
        val alt = w.map { x -> listOf(x) + (SYN + SYN_TR).filter { (k, _) -> k == x }.map { norm(it.second) } }
        return ix.cats.mapNotNull { c -> val own = norm(c.name).split(' ', '/').filter { it.isNotBlank() }; val all = c.path.flatMap { norm(it).split(' ', '/') }.filter { it.isNotBlank() }; var s = 0
            for (l in alt) { val me = l.any { x -> own.any { same(x, it) } || norm(c.name) == x }; if (!me && l.none { x -> all.any { same(x, it) } || c.path.any { norm(it) == x } }) return@mapNotNull null; if (me) s += if (l.any { it in own }) 3 else 2 }
            if (s == 0) null else c to s * 10 - own.size }.sortedByDescending { it.second }.map { it.first }.distinctBy { it.id }.take(6) }
    val YEAR = Regex("(19[5-9]\\d|20[0-4]\\d)")
    fun category(t: String, ix: SmartIndex): Pair<CatNode, List<String>>? {
        val words = t.split(' ').filter { it.isNotBlank() }
        val rent = words.any { it.contains("ايجار") || it.contains("اجار") || it == "kiralik" }; val sell = words.any { it.contains("للبيع") || it == "satilik" }
        val hit = ArrayList<Pair<String, String>>() // (كلمة المستخدم، اسم القسم)
        for ((k, v) in SYN + SYN_TR) if (hasWord(t, k)) hit += k to v
        var best: Pair<CatNode, List<String>>? = null; var bs = 0.0
        for (c in ix.cats) {
            val n = norm(c.name); var s = 0.0; val used = ArrayList<String>()
            if (n.length > 2 && hasWord(t, n)) { s += 10 + n.length; used += n }
            hit.filter { it.second == n }.forEach { s += 8 + it.first.length; used += it.first }
            if (s == 0.0) continue
            for (p in c.path.dropLast(1)) { val pn = norm(p); if (hasWord(t, pn) || hit.any { it.second == pn }) { s += 6; used += hit.filter { it.second == pn }.map { it.first } } }
            val path = c.path.dropLast(1).map { norm(it) }
            if (rent && path.any { it.contains("للايجار") || it == "kiralik" }) s += 5
            if ((sell || !rent) && path.any { it == "للبيع" || it == "satilik" }) s += if (sell) 5.0 else 1.0
            s -= c.depth * 0.1
            if (s > bs) { bs = s; best = c to used }
        }
        return best
    }

    private fun words(t: String) = t.replace("نصف مليون", "500 الف").replace("نص مليون", "500 الف").replace("مليونين", "2 مليون").replace(Regex("(?<!\\d)(?<!\\d )مليون"), "1 مليون")

    fun understand(text: String, ix: SmartIndex): Understood {
        var t = words(norm(text)); var min: Long? = null; var max: Long? = null
        Regex("(?:من|بين)\\s*$NUM\\s*(?:الي|ل|و|-)\\s*$NUM").find(t)?.let { m ->
            val u2 = m.groupValues[4]; min = number(m.groupValues[1], m.groupValues[2].ifEmpty { u2 }); max = number(m.groupValues[3], u2); t = t.replace(m.value, " ")
        }
        Regex("(?:اقل من|تحت|حتي|لحد|لغايه|ما يتجاوز|لا يتجاوز|بحدود|حدود|en fazla|under|max)\\s*$NUM").find(t)?.let { m -> max = number(m.groupValues[1], m.groupValues[2]); t = t.replace(m.value, " ") }
        Regex("(?:اكثر من|فوق|اعلي من|ابتداء من|en az|over|min)\\s*$NUM").find(t)?.let { m -> min = number(m.groupValues[1], m.groupValues[2]); t = t.replace(m.value, " ") }
        // صيغة تركية: الرقم أولاً ثم الشرط
        Regex("$NUM\\s*(?:tl\\s*)?(?:ile|ve|-)\\s*$NUM\\s*(?:tl\\s*)?(?:arasi|arasinda)").find(t)?.let { m -> val u2 = m.groupValues[4]; min = number(m.groupValues[1], m.groupValues[2].ifEmpty { u2 }); max = number(m.groupValues[3], u2); t = t.replace(m.value, " ") }
        Regex("$NUM\\s*(?:tl|lira)?\\s*(?:dan|den)?\\s*(?:az|altinda|alti|ucuz)(?!\\p{L})").find(t)?.let { m -> max = number(m.groupValues[1], m.groupValues[2]); t = t.replace(m.value, " ") }
        Regex("$NUM\\s*(?:tl|lira)?\\s*(?:dan|den)?\\s*(?:fazla|ustunde|ustu)(?!\\p{L})").find(t)?.let { m -> min = number(m.groupValues[1], m.groupValues[2]); t = t.replace(m.value, " ") }
        fun sort(k: String) = ix.sorts.firstOrNull { norm(it.second).contains(k) }
        val sort = if (hasWord(t, "en ucuz")) sort("ucuz") else if (hasWord(t, "en pahali")) sort("pahali") else if (hasWord(t, "en yeni")) sort("en yeni") else when { t.contains("ارخص") || t.contains("رخيص") -> sort("ارخص"); t.contains("اغلي") -> sort("اغلي"); t.contains("الاكثر مشاهده") -> sort("مشاهده"); t.contains("احدث") -> sort("احدث"); else -> null }
        val city = city(t, ix); city?.let { t = cut(cut(t, norm(it)), bare(it)); ix.labels[it]?.let { l -> t = cut(t, norm(l)) }; if (it == "إسطنبول") t = cut(cut(cut(t, "اسطنبول"), "استنبول"), "istanbul") }
        val country = ix.countries.firstOrNull { hasWord(t, norm(it.second)) || hasWord(t, bare(it.second)) }?.takeIf { city == null || norm(it.second) != norm(city) }
        country?.let { t = cut(cut(t, norm(it.second)), bare(it.second)) }
        val cat = category(t, ix); cat?.second?.forEach { t = cut(t, it) }
        val orig = text.split(Regex("[\\s'’]+")).associateBy { norm(it) } // نعيد الكلمة بحروفها الأصلية ليجدها الموقع
        val q = t.split(' ').filter { it.isNotBlank() && it !in STOP && it.removePrefix("ال") !in STOP }.joinToString(" ") { orig[it] ?: it }.trim('.', ',', '-', ' ')
        return Understood(q, cat?.first, city, country, min, max, sort)
    }

    /** يقرأ نص إعلان جاهز (من واتساب أو فيسبوك) ويستخرج حقوله */
    fun draft(text: String, ix: SmartIndex): AdDraft {
        val t = norm(text); val digits = text.map { c -> if (c in '٠'..'٩') '0' + (c - '٠') else c }.joinToString("")
        val phone = Regex("(\\+?\\d[\\d\\s\\-()]{8,17}\\d)").findAll(digits).map { it.value.trim() }.firstOrNull { p -> p.count { it.isDigit() } in 9..15 && (p.startsWith("+") || p.startsWith("0")) }.orEmpty()
        val noPhone = if (phone.isEmpty()) t else t.replace(norm(phone), " ")
        val price = (Regex("(?:السعر|سعره|سعرها|سعر|بسعر|مطلوب|fiyat)\\s*$NUM").find(noPhone) ?: Regex("$NUM\\s*(?:tl|₺|ليره|دولار|\\$|يورو|€|usd|ريال|درهم|دينار)").find(noPhone))?.let { number(it.groupValues[1], it.groupValues[2]) }
        val first = text.lines().map { it.dropWhile { c -> !c.isLetterOrDigit() }.trim() }.firstOrNull { it.length >= 5 }.orEmpty()
        return AdDraft(first.take(100), price?.toString().orEmpty(), phone, city(t, ix), category(t, ix)?.first, text.trim())
    }

    private val SCAM = listOf("حواله", "حول المبلغ", "تحويل مسبق", "عربون", "رمز التحقق", "كود التحقق", "الكود", "iban", "ايبان", "western union", "ويسترن", "رقم البطاقه", "cvv", "ادفع قبل", "الدفع قبل", "بيتكوين", "usdt", "رقم الحساب", "kapora", "havale", "on odeme", "onay kodu", "dogrulama kodu")
    fun scam(s: String): Boolean { val t = norm(s); return SCAM.any { t.contains(it) } }

    /** مقارنة السعر بالإعلانات المشابهة (بنفس العملة فقط) */
    fun priceOf(s: String): Pair<Double, String>? {
        val t = norm(s); val m = Regex("\\d[\\d.,]*").find(t) ?: return null
        val v = number(m.value, null) ?: return null
        return if (v <= 0) null else v.toDouble() to t.replace(m.value, "").trim()
    }
    fun priceHint(price: String, others: List<String>): Pair<String, Int>? {
        val (v, cur) = priceOf(price) ?: return null
        val same = others.mapNotNull { priceOf(it) }.filter { it.second == cur }.map { it.first }.sorted()
        if (same.size < 3) return null
        val mid = same[same.size / 2]; val pct = Math.round((v - mid) / mid * 100).toInt()
        return when { pct <= -10 -> L("أقل من الإعلانات المشابهة بـ %s").format("${-pct}%") to -1; pct >= 10 -> L("أعلى من الإعلانات المشابهة بـ %s").format("$pct%") to 1; else -> L("قريب من سعر الإعلانات المشابهة") to 0 }
    }
}
