package site.kazzaz.sitr

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Mark(val title: String, val url: String)

class Prefs(c: Context) {
    private val p = c.getSharedPreferences("sitr", Context.MODE_PRIVATE)
    private fun b(k: String, d: Boolean) = p.getBoolean(k, d)
    private fun put(k: String, v: Boolean) { p.edit().putBoolean(k, v).commit() }
    private fun put(k: String, v: String) { p.edit().putString(k, v).commit() }

    var ads: Boolean get() = b("ads", true); set(v) = put("ads", v)
    var google: Boolean get() = b("google", true); set(v) = put("google", v)
    var ytProxy: Boolean get() = b("ytProxy", true); set(v) = put("ytProxy", v)
    /** true: nothing is written to disk, everything vanishes when the app closes. */
    var private: Boolean get() = b("private", true); set(v) = put("private", v)
    var lock: Boolean get() = b("lock", false); set(v) = put("lock", v)
    var hideScreen: Boolean get() = b("hideScreen", false); set(v) = put("hideScreen", v)
    var engine: String get() = p.getString("engine", "DuckDuckGo")!!; set(v) = put("engine", v)
    var inst: Int get() = p.getInt("inst", 0); set(v) { p.edit().putInt("inst", v).commit() }
    var customInst: String get() = p.getString("customInst", "")!!; set(v) = put("customInst", v)
    /** "", or "socks:host:port", or "http:host:port" */
    var proxy: String get() = p.getString("proxy", "")!!; set(v) = put("proxy", v)

    /** Hosts and single addresses the person blocked by hand. */
    val mine: Set<String> get() = p.getStringSet("mine", emptySet())!!.toSet()
    fun setMine(x: String, on: Boolean) { p.edit().putStringSet("mine", if (on) mine + x else mine - x).commit() }

    val allow: MutableSet<String> get() = p.getStringSet("allow", emptySet())!!.toMutableSet()
    fun setAllow(h: String, on: Boolean) {
        val s = allow; if (on) s.add(h) else s.remove(h)
        p.edit().putStringSet("allow", s).commit()
    }

    var marks: List<Mark>
        get() {
            val raw = p.getString("marks", null) ?: return listOf(
                Mark("يوتيوب", "https://www.youtube.com/"),
                Mark("كزاز", "https://kazzaz.site/"),
                Mark("SAT 1000", "https://kazzaz.site/sat1000/free/"),
                Mark("ويكيبيديا", "https://ar.wikipedia.org/"))
            val a = JSONArray(raw)
            return (0 until a.length()).map { a.getJSONObject(it).let { o -> Mark(o.getString("t"), o.getString("u")) } }
        }
        set(v) {
            val a = JSONArray()
            v.forEach { a.put(JSONObject().put("t", it.title).put("u", it.url)) }
            put("marks", a.toString())
        }

    val instances: List<String> get() = (if (customInst.isNotEmpty()) listOf(customInst) else emptyList()) + INSTANCES
    val instance: String get() = instances[Math.floorMod(inst, instances.size)]

    companion object {
        // Official list: docs.invidious.io/instances
        val INSTANCES = listOf("https://inv.nadeko.net", "https://invidious.nerdvpn.de",
            "https://yt.chocolatemoo53.com", "https://invidious.tiekoetter.com")
        val ENGINES = linkedMapOf(
            "DuckDuckGo" to "https://duckduckgo.com/?q=%s",
            "Brave" to "https://search.brave.com/search?q=%s",
            "Startpage" to "https://www.startpage.com/do/search?q=%s",
            "Mojeek" to "https://www.mojeek.com/search?q=%s",
            "Qwant" to "https://www.qwant.com/?q=%s")
    }
}
