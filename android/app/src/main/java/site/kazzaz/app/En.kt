package site.kazzaz.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/** الإنكليزية. الموقع يعرف العربية والتركية، فنطلب منه التركية ونترجم ما يصل من أقسام ومدن ومواصفات.
 *  ما كتبه الناس في إعلاناتهم يبقى كما هو. والمدير يعدّل أي كلمة من لوحته، فتصل للجميع */
object En {
    private var ui: Map<String, String> = emptyMap()
    var words: Map<String, String> = emptyMap(); private set
    /** تعديلات المدير */
    var mine: Map<String, String> = emptyMap(); private set
    var on = true; private set
    private var csrf = ""
    private var rev by mutableIntStateOf(0); private val memo = ConcurrentHashMap<String, String>()
    val source: Map<String, String> get() = ui
    fun load(s: String) { if (ui.isNotEmpty()) return; val j = JSONObject(s); val m = { k: String -> j.getJSONObject(k).let { o -> o.keys().asSequence().associateWith { o.getString(it) } } }; words = m("w"); ui = m("ui"); memo.clear() }
    fun change(s: String): Boolean = runCatching { val j = JSONObject(s); if (!j.optBoolean("ok")) return false; j.optString("csrf").let { if (it.isNotBlank()) csrf = it }; val o = j.optJSONObject("w") ?: JSONObject(); val n = o.keys().asSequence().associateWith { o.getString(it) }; on = j.optInt("on", 1) == 1; if (n != mine) { mine = n; memo.clear(); rev++ }; true }.getOrDefault(false)
    private fun keep() = Store.sp.edit().putString("en_mine", JSONObject().put("ok", true).put("on", if (on) 1 else 0).put("w", JSONObject(mine)).toString()).apply()
    suspend fun fetch() { try { val s = Net.raw("app-lang.php"); if (change(s)) { keep(); Lang.follow() } } catch (e: IOException) { } }
    suspend fun save(vararg f: Pair<String, String>): String? = try { val s = Net.postRaw("app-lang.php", listOf("_csrf" to csrf) + f); if (change(s)) { keep(); Lang.follow(); null } else runCatching { JSONObject(s).optString("err") }.getOrNull()?.ifBlank { null } ?: L("ثبّت تحديث الموقع أولاً") } catch (e: IOException) { L("لا اتصال بالموقع") }

    fun label(s: String): String { rev; return mine[s] ?: ui[s] ?: t(s) }
    /** نص من الموقع. ما لا نعرفه يعود كما هو */
    fun t(s: String): String { rev; if (s.length > 220 || ui.isEmpty() && mine.isEmpty()) return s; return memo[s] ?: (tx(s, 0) ?: s).also { if (memo.size > 4000) memo.clear(); memo[s] = it } }
    private fun w(s: String) = mine[s] ?: words[s]
    private val CORE = Regex("^([^\\p{L}\\p{N}]*)(.*?)([^\\p{L}\\p{N})?!.]*)$", RegexOption.DOT_MATCHES_ALL); private val AGO = Regex("^(\\d+) (dakika|dk|saat|sa|gün|hafta|ay|yıl|saniye) önce$"); private val COUNT = Regex("^([\\d.,+]+) (ilan|sonuç|yorum|oy|fotoğraf|yeni)$")
    private val UNIT = mapOf("dakika" to "min", "dk" to "min", "saat" to "h", "sa" to "h", "gün" to "day", "hafta" to "week", "ay" to "month", "yıl" to "year", "saniye" to "sec"); private val NOUN = mapOf("ilan" to "ad", "sonuç" to "result", "yorum" to "comment", "oy" to "vote", "fotoğraf" to "photo", "yeni" to "new")
    private fun many(n: String, u: String) = if (n == "1" || u in setOf("min", "h", "sec", "new")) "$n $u" else "$n ${u}s"
    private val LANDS by lazy { Geo.ALL.map { it.tr } + listOf("S. Arabistan", "Suudi Arabistan", "Birleşik Arap Emirlikleri") }
    private fun tx(s: String, deep: Int): String? { if (s.none { it.isLetter() }) return null; w(s)?.let { return it }; if (deep > 4) return null
        val c = CORE.find(s); if (c != null) { val (a, b, e) = c.destructured; if (b.length < s.length && b.isNotEmpty()) tx(b, deep + 1)?.let { return a + it + e } }
        AGO.find(s)?.let { return many(it.groupValues[1], UNIT.getValue(it.groupValues[2])) + " ago" }; COUNT.find(s)?.let { return many(it.groupValues[1], NOUN.getValue(it.groupValues[2])) }
        Regex("^(\\d{4}-\\d\\d?) tarihinden beri üye$").find(s)?.let { return "Member since " + it.groupValues[1] }; Regex("^5 üzerinden ([\\d.,]+)(?: \\((\\d+) oy\\))?$").find(s)?.let { return it.groupValues[1] + " out of 5" + if (it.groupValues[2].isBlank()) "" else " (" + many(it.groupValues[2], "vote") + ")" }
        if (s.startsWith("Son görülme ")) return "Last seen " + (tx(s.drop(12), deep + 1) ?: s.drop(12)); if (s.endsWith(" sitesi")) tx(s.dropLast(7), deep + 1)?.let { return "$it site" }
        if (s.endsWith(" ilanları")) { val n = s.dropLast(9); return tx(n, deep + 1)?.let { "$it ads" } ?: "Ads by $n" }
        for (sep in listOf(" · ", " — ", " › ")) if (s.contains(sep)) { val p = s.split(sep); val q = p.map { tx(it, deep + 1) }; if (q.any { it != null }) return p.indices.joinToString(sep) { q[it] ?: p[it] } }
        for (sep in listOf(": ", ", ", "، ")) if (s.contains(sep)) { val p = s.split(sep); val q = p.map { x -> tx(x, deep + 1) ?: x.takeIf { it.none { ch -> ch.isLetter() } } }; if (q.all { it != null }) return q.joinToString(if (sep == "، ") ", " else sep) }
        for (l in LANDS) if (s.startsWith("$l ")) { val r = s.substring(l.length + 1); return (w(l) ?: l) + " " + (tx(r, deep + 1) ?: r) }
        return null }

    private var back: Map<String, String> = emptyMap()
    /** كلمات البحث الإنكليزية بما يفهمه الموقع: cars in Damascus */
    fun query(q: String): String { if (!Lang.en || q.any { it in '\u0600'..'\u06FF' }) return q; if (back.isEmpty()) back = HashMap<String, String>().apply { (words + mine).forEach { (k, v) -> if (k.none { it in '\u0600'..'\u06FF' } && v.length > 2) { val x = v.lowercase(); putIfAbsent(x, k); if (x.endsWith("s")) putIfAbsent(x.dropLast(1), k) } }; putAll(mapOf("car" to "Vasıta", "cars" to "Vasıta", "apartment" to "Daire", "house" to "Müstakil Evler", "phone" to "Cep Telefonu", "phones" to "Cep Telefonu", "job" to "İş İlanları", "fridge" to "Buzdolabı", "laptop" to "Dizüstü", "rent" to "Kiralık", "sale" to "Satılık", "under" to "en fazla", "below" to "en fazla", "over" to "en az", "above" to "en az", "thousand" to "bin", "million" to "milyon")) }
        val l = q.trim().split(Regex("\\s+")); val o = ArrayList<String>(); var i = 0; while (i < l.size) { val n = (minOf(4, l.size - i) downTo 1).firstOrNull { l.subList(i, i + it).joinToString(" ").lowercase() in back }; if (n == null) { if (l[i].lowercase() !in setOf("in", "for", "a", "an", "the", "at", "with")) o += l[i]; i++ } else { o += back.getValue(l.subList(i, i + n).joinToString(" ").lowercase()); i += n } }; return o.joinToString(" ").ifBlank { q } }
}
