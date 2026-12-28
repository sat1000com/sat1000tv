package site.kazzaz.app

import android.content.Context
import android.telephony.TelephonyManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.withTimeoutOrNull

class Land(val iso: String, val slug: String, val ar: String, val tr: String) { val name get() = if (Lang.tr) tr else ar
    val flag get() = "assets/flags/" + iso.lowercase() + if (iso == "DE") ".svg" else ".png" }

/** الإعلانات مفتوحة للجميع: يبدأ التطبيق على كل الدول، ومن شاء اختار دولة واحدة ويحفظها التطبيق له */
object Geo {
    val ALL = listOf(Land("TR", "turkey", "تركيا", "Türkiye"), Land("SY", "syria", "سوريا", "Suriye"), Land("DE", "germany", "ألمانيا", "Almanya"), Land("JO", "jordan", "الأردن", "Ürdün"),
        Land("SA", "saudi", "السعودية", "Suudi Arabistan"), Land("AE", "uae", "الإمارات", "BAE"), Land("KW", "kuwait", "الكويت", "Kuveyt"), Land("QA", "qatar", "قطر", "Katar"), Land("EG", "egypt", "مصر", "Mısır"),
        Land("MA", "morocco", "المغرب", "Fas"), Land("DZ", "algeria", "الجزائر", "Cezayir"), Land("TN", "tunisia", "تونس", "Tunus"), Land("LB", "lebanon", "لبنان", "Lübnan"), Land("IQ", "iraq", "العراق", "Irak"), Land("LY", "libya", "ليبيا", "Libya"))
    var land by mutableStateOf<Land?>(null); private set
    private var failed = false
    /** الدولة التي اختارها المستخدم. فارغة = كل الدول */
    var pick by mutableStateOf<Land?>(null); private set
    val pickName get() = pick?.name ?: L("كل الدول")
    fun choose(l: Land?) { pick = l; failed = false; Store.sp.edit().putString("pick", l?.iso ?: "").apply() }
    fun link(l: Land?) = if (l == null) "index.php?site=all" else "index.php?p=" + l.slug
    /** الدولة المقصودة برابط من الموقع */
    fun ofLink(u: String): Land? { val p = Parse.page(u); val s = Parse.param(u, "site"); return ALL.firstOrNull { it.slug == p || it.iso.equals(s, true) || it.slug == s } }

    private val ALIAS = mapOf("s. arabistan" to "SA", "birlesik arap emirlikleri" to "AE")
    fun byName(n: String): Land? { val x = Smart.norm(n); if (x.isBlank()) return null; return ALL.firstOrNull { Smart.norm(it.ar) == x || Smart.norm(it.tr) == x || ALIAS[x] == it.iso } }
    /** الدولة التي يبدأ بها نص مثل «سوريا حلب» أو «Suriye Halep» */
    fun startOf(s: String): Land? { val x = Smart.norm(s) + " "; return ALL.firstOrNull { x.startsWith(Smart.norm(it.ar) + " ") || x.startsWith(Smart.norm(it.tr) + " ") } ?: ALIAS.entries.firstOrNull { x.startsWith(it.key + " ") }?.let { a -> ALL.first { it.iso == a.value } } }
    private var langFailed = false
    fun retry() { failed = false; langFailed = false }
    /** لغة صفحة الموقع: رابط تبديل اللغة يشير دائماً إلى اللغة الأخرى */
    fun siteLang(d: org.jsoup.nodes.Document): String? = d.select("a[href*='p=lang']").firstNotNullOfOrNull { Parse.param(it.attr("href"), "to") }?.let { if (it == "tr") "ar" else "tr" }
    private val CITIES = mapOf(
        "TR" to "أنقرة,إسطنبول,اسطنبول,إزمير,ازمير,بورصة,أنطاليا,أضنة,قونية,غازي عنتاب,شانلي أورفا,أورفا,مرسين,هاتاي,أنطاكيا,قيصري,ديار بكر,إسكي شهير,سامسون,طرابزون,صكاريا,كوجالي,ماردين,كيليس,كلس,ملاطية,كهرمان مرعش,مرعش,عثمانية,أديامان,أدي يمان,دنيزلي,موغلا,أيدن,مانيسا,تكيرداغ,باليكسير,وان,أرضروم,إلازيغ,يالوا,بولو,أفيون,كوتاهيا,سيواس,نيفشهير,Ankara,İstanbul,İzmir,Bursa,Antalya,Adana,Konya,Gaziantep,Şanlıurfa,Mersin,Hatay,Kayseri,Diyarbakır,Eskişehir,Samsun,Trabzon,Sakarya,Kocaeli,Mardin,Kilis,Malatya,Kahramanmaraş",
        "SY" to "دمشق,ريف دمشق,حلب,حمص,حماة,حماه,اللاذقية,طرطوس,إدلب,ادلب,دير الزور,الرقة,الحسكة,درعا,السويداء,القنيطرة,Şam,Halep,Humus,Hama,Lazkiye,İdlib")
        .flatMap { (k, v) -> v.split(",").map { Smart.norm(it) to k } }.toMap()
    /** هل المدينة في بلد غير المكتوب؟ نعيد بلدها الصحيح */
    fun clash(country: String, city: String): Land? { val c = byName(country) ?: return null; val iso = CITIES[Smart.norm(city)] ?: return null; return if (iso != c.iso) ALL.first { it.iso == iso } else null }
    fun restore() { pick = ALL.firstOrNull { it.iso == Store.sp.getString("pick", "") }; land = ALL.firstOrNull { it.iso == Store.sp.getString("geo", "") } }
    /** من عنوان الإنترنت أولاً (بدون إذن الموقع)، ثم من شبكة الهاتف إن تعذّر */
    suspend fun detect(c: Context) {
        val net = withTimeoutOrNull(6000) { runCatching { parse(Net.raw("cdn-cgi/trace")) }.getOrNull() }
        val iso = net ?: runCatching { (c.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager).networkCountryIso.uppercase() }.getOrNull()?.takeIf { it.length == 2 } ?: return
        val l = ALL.firstOrNull { it.iso == iso }
        if (l !== land) { land = l; Store.sp.edit().putString("geo", l?.iso ?: "").apply() }
    }
    fun parse(t: String): String? = Regex("(?m)^loc=([A-Z]{2})\\s*$").find(t)?.groupValues?.get(1)?.takeIf { it != "XX" && it != "T1" }
    fun wrong(): Boolean = !failed && Store.country.isNotBlank() && byName(Store.countryName()) !== pick
    /** إن كان الموقع على دولة أخرى نبدّلها ثم نعيد تحميل الصفحة نفسها */
    suspend fun align(p: Page, url: String): Page {
        val other = siteLang(p.doc)?.let { it != Lang.code } == true && !langFailed
        if (p.offline || !other && !wrong()) return p
        if (other) Net.get("index.php?p=lang&to=" + Lang.code, false).let { Store.session(it); if (siteLang(it.doc)?.let { l -> l != Lang.code } == true) langFailed = true }
        if (wrong()) { Net.get(link(pick), false).let { Store.session(it) }; if (wrong()) failed = true }
        Net.clearPages(); Hub.reset()
        return Net.get(url).also { Store.session(it) }
    }
}
