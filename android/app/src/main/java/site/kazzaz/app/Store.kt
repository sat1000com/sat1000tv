package site.kazzaz.app

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder
import org.json.JSONArray
import org.json.JSONObject

class App : Application(), ImageLoaderFactory {
    override fun onCreate() { super.onCreate(); Net.init(this); Store.init(this); Watcher.start(this) }
    override fun newImageLoader() = ImageLoader.Builder(this).okHttpClient { Net.client }.components { add(SvgDecoder.Factory()) }.crossfade(120).allowRgb565(true).respectCacheHeaders(false)
        .memoryCache { coil.memory.MemoryCache.Builder(this).maxSizePercent(.25).build() }.diskCache { coil.disk.DiskCache.Builder().directory(cacheDir.resolve("img")).maxSizeBytes(150L * 1024 * 1024).build() }.build()
}

data class Alarm(val name: String, val url: String, val seen: Int, val country: String = "")

object Store {
    lateinit var sp: SharedPreferences; private set
    val recent = mutableStateListOf<AdCard>(); val alarms = mutableStateListOf<Alarm>(); val history = mutableStateListOf<String>()
    var theme by mutableStateOf("crimson"); private set
    var logged by mutableStateOf(false); private set
    var unread by mutableStateOf(0)
    var country by mutableStateOf("")
    var csrf = ""
    /** ختم صور الإعلانات بشعار بلدنا */
    var stamp by mutableStateOf(true); private set
    /** شكل الأقسام الفرعية: الجديد، أو السابق */
    var subs by mutableStateOf(true); private set
    fun setSubs2(on: Boolean) { subs = on; sp.edit().putBoolean("subs", on).apply() }
    fun setStamp2(on: Boolean) { stamp = on; sp.edit().putBoolean("stamp", on).apply() }
    var admin by mutableStateOf(false); private set

    fun init(c: Context) {
        if (::sp.isInitialized) return
        sp = c.getSharedPreferences("app", 0); if (!sp.contains("home31")) sp.edit().putString("theme", "crimson").putBoolean("home31", true).apply(); theme = sp.getString("theme", "crimson")!!; logged = sp.getBoolean("logged", false)
        country = sp.getString("country", "")!!; admin = sp.getBoolean("admin", false); cur = sp.getString("cur", "")!!; stamp = sp.getBoolean("stamp", true); subs = sp.getBoolean("subs", true); Money.init(); Gate.init(); Geo.restore(); Bell.load(); Lang.init(c)
        arr("recent").forEach { recent += AdCard(it.getInt("id"), it.optString("t"), it.optString("p"), it.optString("s"), it.optString("c"), it.optString("d"), it.optString("i").ifEmpty { null }) }
        arr("alarms").forEach { alarms += Alarm(it.optString("n"), it.optString("u"), it.optInt("s"), it.optString("c")) }
        arr("history").forEach { history += it.optString("q") }
    }
    private fun arr(k: String): List<JSONObject> = runCatching { val a = JSONArray(sp.getString(k, "[]")); (0 until a.length()).map { a.getJSONObject(it) } }.getOrDefault(emptyList())
    private fun save(k: String, l: List<JSONObject>) = sp.edit().putString(k, JSONArray(l).toString()).apply()

    /** رقم عشوائي للجهاز لعدّ الزوار فقط */
    fun visitor(): String = sp.getString("vid", null) ?: ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(java.util.Locale.US, it) }.also { sp.edit().putString("vid", it).apply() }
    fun setTheme2(t: String) { theme = t; sp.edit().putString("theme", t).apply() }
    fun session(p: Page) {
        if (p.offline) return
        Parse.loggedIn(p.doc)?.let { if (it != logged) { logged = it; sp.edit().putBoolean("logged", it).apply() } }
        val a = logged && (admin || p.doc.selectFirst("a[href^='admin.php'], a[href*='/admin.php']") != null); if (a != admin) { admin = a; sp.edit().putBoolean("admin", a).apply() }
        Parse.csrf(p.doc).let { if (it.isNotBlank()) csrf = it }
        unread = if (logged) Parse.unread(p.doc) else 0
        Parse.country(p.doc).takeIf { it.isNotBlank() && it.length < 40 }?.let { if (it != country) { country = it; sp.edit().putString("country", it).apply() } }
    }
    /** من اختار دولة لا يرى إعلانات غيرها، ومن بقي على كل الدول يرى الجميع */
    fun here(all: List<AdCard>): List<AdCard> { val l = all.filter { it.id !in gone }; val n = Geo.pick ?: return l
        return l.filter { c -> Geo.startOf(c.city).let { it == null || it === n } } }
    /** رمز العملة كما يكتبه الموقع في إعلانات هذه الدولة */
    var cur = ""; private set
    fun learnCur(l: List<AdCard>) { l.mapNotNull { a -> a.price.takeIf { p -> p.any { it.isDigit() } }?.filter { !it.isDigit() && it !in " .,٬\u00a0" }?.takeIf { it.length in 1..5 } }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.let { if (it.key != cur) { cur = it.key; sp.edit().putString("cur", cur).apply() } } }
    fun countryName() = country.dropWhile { !it.isLetter() }.trim()
    private val gone = mutableStateListOf<Int>(); private val checked = HashMap<Int, Long>()
    /** يتغيّر بعد كل إضافة أو تعديل أو حذف حتى تتحدّث القوائم */
    var tick by mutableStateOf(0)
    private fun saveRecent() = save("recent", recent.map { JSONObject().put("id", it.id).put("t", it.title).put("p", it.price).put("s", it.spec).put("c", it.city).put("d", it.date).put("i", it.img ?: "") })
    fun drop(id: Int) { if (id > 0 && id !in gone) gone += id; if (recent.removeAll { it.id == id }) saveRecent() }
    /** نتأكد من الموقع أن الإعلانات المحفوظة في الجهاز ما زالت موجودة. ما ظهر في الرئيسية لا يحتاج فحصاً */
    suspend fun verify(l: List<AdCard>, alive: Set<Int> = emptySet(), force: Boolean = false) { val now = System.currentTimeMillis()
        l.toList().filter { it.id !in alive && (force || now - (checked[it.id] ?: 0) > 15 * 60_000) }.forEach { a ->
            try { val p = Net.get("index.php?p=ad&id=${a.id}", false); checked[a.id] = now; if (Parse.dead(p.doc, p.code)) drop(a.id) } catch (e: java.io.IOException) { return } } }
    fun seen(a: AdCard, trail: List<Link>) {
        gone.remove(a.id); checked[a.id] = System.currentTimeMillis()
        recent.removeAll { it.id == a.id }; recent.add(0, a); while (recent.size > 20) recent.removeAt(recent.size - 1)
        saveRecent()
        trail.lastOrNull { Parse.param(it.url, "cat") != null }?.let { l ->
            val o = JSONObject(sp.getString("likes", "{}")!!); val k = Parse.param(l.url, "cat")!!
            val e = sp.edit().putString("likes", o.put(k, o.optInt(k) + 1).toString()); e.putString("catname_$k", l.label).apply()
        }
    }
    /** القسم الأكثر اهتماماً حسب ما يتصفحه المستخدم (يبقى داخل الجهاز) */
    fun topCat(): Pair<String, String>? { val o = JSONObject(sp.getString("likes", "{}")!!); val k = o.keys().asSequence().maxByOrNull { o.optInt(it) } ?: return null; return k to (sp.getString("catname_$k", "") ?: "") }
    fun addHistory(q: String) { history.remove(q); history.add(0, q); while (history.size > 10) history.removeAt(history.size - 1); save("history", history.map { JSONObject().put("q", it) }) }
    fun clearHistory() { history.clear(); save("history", emptyList()) }
    fun setAlarm(a: Alarm) { alarms.removeAll { it.url == a.url }; alarms.add(0, a); saveAlarms() }
    fun delAlarm(a: Alarm) { alarms.removeAll { it.url == a.url }; saveAlarms() }
    private fun saveAlarms() = save("alarms", alarms.map { JSONObject().put("n", it.name).put("u", it.url).put("s", it.seen).put("c", it.country) })
    fun forgetMe() { recent.clear(); clearHistory(); sp.edit().remove("likes").remove("recent").apply() }
}
