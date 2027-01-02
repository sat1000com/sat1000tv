package site.kazzaz.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateMapOf
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.IOException

/** المشاهدات والتقييم والتوثيق لبطاقات الإعلانات، بطلب واحد لكل مجموعة */
object Extra {
    class Info(val views: Int, val avg: Double, val n: Int, val ok: Boolean)
    private val map = mutableStateMapOf<Int, Info>(); private val asked = HashMap<Int, Long>(); private var off = false
    fun of(id: Int): Info? = map[id]
    fun parse(s: String): Map<Int, Info>? = runCatching { val j = JSONObject(s); j.keys().asSequence().associate { k -> val o = j.getJSONObject(k); k.toInt() to Info(o.optInt("v"), o.optDouble("a", 0.0), o.optInt("n"), o.optBoolean("ok")) } }.getOrNull()
    suspend fun ask(ids: List<Int>) { Money.ask(ids); if (off) return; val now = System.currentTimeMillis(); val l = ids.filter { now - (asked[it] ?: 0) > 5 * 60_000 }.take(60); if (l.isEmpty()) return; l.forEach { asked[it] = now }
        try { val m = parse(Net.raw("app-cards.php?ids=" + l.joinToString(","))); if (m == null) off = true else map.putAll(m) } catch (e: IOException) { l.forEach { asked.remove(it) } } }
}
/** ما باعه البائع. null إن لم يكن ملف الموقع محدّثاً بعد، فلا نعرض رقماً لا نعرفه */
object Sales {
    class Info(val total: Int, val items: List<AdCard>)
    fun parse(s: String): Info? = runCatching { val j = JSONObject(s); if (!j.has("sold")) return null; val a = j.optJSONArray("items")
        Info(j.getInt("sold"), (0 until (a?.length() ?: 0)).map { i -> val o = a!!.getJSONObject(i); val land = Geo.ALL.firstOrNull { it.iso.equals(o.optString("cc"), true) }
            AdCard(o.getInt("id"), o.optString("t"), o.optString("p"), "", listOf(land?.name.orEmpty(), o.optString("c")).filter { it.isNotBlank() }.joinToString(" "), "", o.optString("i").ifBlank { null }) }) }.getOrNull()
    suspend fun of(seller: String): Info? = try { parse(Net.raw("app-cards.php?seller=$seller")) } catch (e: IOException) { null }
}
/** المفضلة محفوظة في حساب العضو على الموقع */
object Favs {
    val ids = mutableStateListOf<Int>(); private var done = false
    suspend fun load() { if (!Store.logged) { ids.clear(); done = false; return }; if (done) return; done = true
        try { val l = Parse.cards(Parse.main(Net.get("index.php?p=favorites", false).doc)).map { it.id }; ids.clear(); ids.addAll(l) } catch (e: IOException) { done = false } }
    fun toggle(id: Int, nav: Nav) { if (!Store.logged) { nav.say(L("سجّل الدخول لتحفظ مفضلتك")); nav.open("index.php?p=login"); return }
        val was = id in ids; if (was) ids.remove(id) else ids.add(id)
        nav.scope.launch { try { val r = Net.post("index.php?p=fav", listOf("_csrf" to Store.csrf, "ad" to "$id")); Store.session(r); if (r.code >= 400) throw IOException() } catch (e: IOException) { if (was) ids.add(id) else ids.remove(id); nav.say(L("تعذّر الحفظ في المفضلة"), true) } } }
}
/** ما نعرفه عن الإعلان من بطاقته، ليظهر عنوانه وصورته لحظة الضغط */
object Known { private val m = java.util.concurrent.ConcurrentHashMap<Int, AdCard>()
    fun add(l: List<AdCard>) { if (m.size > 600) m.clear(); l.forEach { m[it.id] = it } }
    fun of(id: String?): AdCard? = id?.toIntOrNull()?.let { m[it] } }

/** الأقسام الفرعية التي وصلها إعلان جديد، الأحدث أولاً. فارغة إن لم يكن ملف الموقع محدّثاً بعد */
object Hot {
    class Sub(val id: String, val ar: String, val tr: String, val upAr: String, val upTr: String) { val name get() = if (Lang.tr) tr.ifBlank { ar } else ar; val up get() = if (Lang.tr) upTr.ifBlank { upAr } else upAr }
    class Info(val list: List<Sub>, /** رقم أحدث إعلان وعدد الجديد في يومين لكل قسم وفروعه */ val order: Map<String, Pair<Int, Int>>)
    var now by mutableStateOf<Info?>(null); private set; private var at = 0L; private var key = ""
    fun parse(s: String): Info? = runCatching { val j = JSONObject(s); val a = j.getJSONArray("list"); val o = j.optJSONObject("order") ?: JSONObject()
        Info((0 until a.length()).map { i -> val x = a.getJSONObject(i); Sub(x.getInt("id").toString(), x.optString("ar"), x.optString("tr"), x.optString("uar"), x.optString("utr")) }, o.keys().asSequence().associateWith { k -> o.getJSONArray(k).let { it.getInt(0) to it.getInt(1) } }) }.getOrNull()
    suspend fun load() { if (!read) { read = true; Store.sp.getString("hot_seen", "").orEmpty().split(",").forEach { x -> x.split(":").let { if (it.size == 2) seen[it[0]] = it[1].toIntOrNull() ?: 0 } } }; val k = Geo.pick?.iso.orEmpty(); val t = System.currentTimeMillis(); if (k == key && t - at < 60_000) return; if (k != key) now = null
        try { val i = parse(Net.raw("app-cards.php?hot=1&cc=$k")); key = k; at = t; now = i } catch (e: IOException) { } }
    private fun id(t: Tile) = Parse.param(t.url, "id") ?: Parse.param(t.url, "cat")
    fun fresh(t: Tile): Int = now?.order?.get(id(t))?.second ?: 0
    /** NEW: نزل في القسم أو فروعه إعلان خلال يومين ولم يفتحه صاحب الجهاز بعد */
    private val seen = androidx.compose.runtime.mutableStateMapOf<String, Int>(); private var read = false
    fun catOf(u: String): String? = if (Parse.page(u) == "cats") Parse.param(u, "id") else if (Parse.page(u) == "search") Parse.param(u, "cat") else null
    fun isNew(o: Pair<Int, Int>?, seen: Int) = o != null && o.second > 0 && o.first > seen
    fun isNew(u: String): Boolean { val c = catOf(u) ?: return false; return isNew(now?.order?.get(c), seen[c] ?: 0) }
    fun open(u: String) { val c = catOf(u) ?: return; if (!isNew(u)) return; seen[c] = now!!.order[c]!!.first; Store.sp.edit().putString("hot_seen", seen.entries.joinToString(",") { it.key + ":" + it.value }).apply() }
    /** ما فيه أحدث إعلان يصعد، والباقي على ترتيبه */
    fun sort(l: List<Tile>, i: Info? = now): List<Tile> = if (i == null) l else l.sortedByDescending { i.order[id(it)]?.first ?: 0 }
}
