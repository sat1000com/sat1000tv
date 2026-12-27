package site.kazzaz.app

import androidx.compose.runtime.mutableStateListOf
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
    suspend fun ask(ids: List<Int>) { if (off) return; val now = System.currentTimeMillis(); val l = ids.filter { now - (asked[it] ?: 0) > 5 * 60_000 }.take(60); if (l.isEmpty()) return; l.forEach { asked[it] = now }
        try { val m = parse(Net.raw("app-cards.php?ids=" + l.joinToString(","))); if (m == null) off = true else map.putAll(m) } catch (e: IOException) { l.forEach { asked.remove(it) } } }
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
