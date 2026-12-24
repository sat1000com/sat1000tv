package com.kazzaz.sat1000

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class Ch(
    val name: String, val url: String, val logo: String, val group: String, val section: String,
    val virt: Boolean = false, val quality: String = "", val clean: String = name
)

/** Native data layer: config, playlists, cache, groups, customizations (compatible with the old web UI files). */
object Repo {
    const val DEF_CFG = "https://kazzaz.site/sapro/config.json"
    const val QURAN = "القرآن الكريم"
    const val TARAB = "طرب"
    var cfg = JSONObject()
    var data = HashMap<String, MutableList<Ch>>()
    var srvOk = 0; var srvTotal = 0; var srvBad = listOf<String>()
    private var worldLogos: Map<String, String> = emptyMap()

    val FLAGS = mapOf("سوريا" to "🇸🇾", "مصر" to "🇪🇬", "السعودية" to "🇸🇦", "العراق" to "🇮🇶", "فلسطين" to "🇵🇸", "الأردن" to "🇯🇴",
        "لبنان" to "🇱🇧", "اليمن" to "🇾🇪", "الإمارات" to "🇦🇪", "الكويت" to "🇰🇼", "قطر" to "🇶🇦", "البحرين" to "🇧🇭", "عمان" to "🇴🇲",
        "عُمان" to "🇴🇲", "تونس" to "🇹🇳", "الجزائر" to "🇩🇿", "المغرب" to "🇲🇦", "ليبيا" to "🇱🇾", "السودان" to "🇸🇩", "تركيا" to "🇹🇷",
        "ألمانيا" to "🇩🇪", "أمريكا" to "🇺🇸", "بريطانيا" to "🇬🇧", "فرنسا" to "🇫🇷", "إيطاليا" to "🇮🇹", "إسبانيا" to "🇪🇸",
        QURAN to "📖", TARAB to "🎵", "أخبار" to "📰", "رياضة" to "⚽", "أطفال" to "🧸", "عالمي" to "🌐")

    private val TARAB_RE = Regex("rotana|mazzika|mazika|melody|nogoum|nojoom|aghani|aghany|wanasah|wanasa|tarab|mawwal|funoon|arabica|music|musiqa|طرب|أغاني|اغاني|موسيقى|مزيكا|روتانا|ميلودي|وناسة|نجوم|مواويل|فنون|كليب|clip|زمان|طربيات|انغام|نغم|nagham|شعبي|dabke|دبكة", RegexOption.IGNORE_CASE)
    private val ARAB_G = Regex("سوريا|مصر|السعودية|العراق|فلسطين|الأردن|لبنان|اليمن|الإمارات|الكويت|قطر|البحرين|عمان|عُمان|تونس|الجزائر|المغرب|ليبيا|السودان|عربي|arab|موسيقى|music", RegexOption.IGNORE_CASE)
    private val QURAN_RE = Regex("quran|qur'an|koran|القرآن|قرآن|قران|makkah|mecca|makka|مكة|المكرمة|madinah|madina|medina|المدينة|النبوي|haram|الحرم|sunnah|sunna|السنة|iqraa|iqra|اقرأ|إقرأ|majd|المجد|hidayah|hidaya|الهداية|resalah|الرسالة|rahma|الرحمة|azhari|أزهري|الأزهر|islam|إسلام|إسلامية|اسلامي|huda|الهدى|nas tv|الناس", RegexOption.IGNORE_CASE)
    private val Q_RE = Regex("\\((\\d{3,4})[pi]\\)", RegexOption.IGNORE_CASE)

    // ---------- prefs (shared with web UI: values are JSON strings) ----------
    fun sp(c: Context) = c.getSharedPreferences("sat", Context.MODE_PRIVATE)
    fun getStr(c: Context, k: String, d: String = ""): String {
        val v = sp(c).getString(k, null) ?: return d
        return try { val t = org.json.JSONTokener(v).nextValue(); if (t is String) t else v } catch (_: Exception) { v.trim('"') }
    }
    fun putStr(c: Context, k: String, v: String) { sp(c).edit().putString(k, JSONObject.quote(v)).apply() }
    fun getArr(c: Context, k: String): JSONArray = try { JSONArray(sp(c).getString(k, "[]")) } catch (_: Exception) { JSONArray() }
    fun putArr(c: Context, k: String, a: JSONArray) { sp(c).edit().putString(k, a.toString()).apply() }
    fun getObj(c: Context, k: String): JSONObject = try { JSONObject(sp(c).getString(k, "{}")!!) } catch (_: Exception) { JSONObject() }

    fun accent(c: Context): Int {
        val k = getStr(c, "style").ifEmpty { cfg.optString("style", "blue") }
        return when (k) { "gold" -> 0xFFD9B44A; "purple" -> 0xFFA855F7; "green" -> 0xFF22C55E; "red" -> 0xFFEF4444; "cyan" -> 0xFF06B6D4; "pink" -> 0xFFEC4899; else -> 0xFF2F9BFF }.toInt()
    }

    // ---------- http ----------
    fun swapScheme(u: String) = if (u.startsWith("https://")) "http://" + u.removePrefix("https://") else "https://" + u.removePrefix("http://")
    /** Server link as typed: add http:// if missing; try the other scheme (http <-> https) automatically if the first fails. */
    fun normUrl(u: String): String { val t = u.replace(Regex("\\s+"), ""); return if (t.startsWith("http://") || t.startsWith("https://") || t.startsWith("xtseries:")) t else "http://" + t.removePrefix("//") }
    fun httpGet(u: String): String { val a = normUrl(u); return httpGet1(a).ifEmpty { if (a.startsWith("http")) httpGet1(swapScheme(a)) else "" } }
    private fun httpGet1(u: String): String = try {
        // IPTV panels: follow up to 5 redirects (also http<->https), player-like UA, long timeout for big lists
        fun open(x: URL) = (x.openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000; readTimeout = 90000; instanceFollowRedirects = false
            setRequestProperty("User-Agent", "VLC/3.0.20 LibVLC/3.0.20"); setRequestProperty("Accept", "*/*") }
        var cur = URL(u.trim()); var c = open(cur); var hops = 0
        while (c.responseCode in 300..399 && hops++ < 5) { val l = c.getHeaderField("Location") ?: break; c.disconnect(); cur = URL(cur, l); c = open(cur) }
        if (c.responseCode == 200) {
            var b = c.inputStream.use { it.readBytes() }
            if (b.size > 2 && b[0] == 0x1f.toByte() && b[1] == 0x8b.toByte()) b = java.util.zip.GZIPInputStream(b.inputStream()).use { it.readBytes() }
            String(b, Charsets.UTF_8).removePrefix("﻿")
        } else ""
    } catch (_: Throwable) { "" }   // Throwable: a huge list can run out of memory — never crash the app

    // ---------- world logos ----------
    private fun loadWorld(ctx: Context) {
        if (worldLogos.isNotEmpty()) return
        try {
            val t = ctx.assets.open("world_logos.js").bufferedReader().use { it.readText() }
            val o = JSONObject(t.substringAfter("=").trim().trimEnd(';'))
            val m = HashMap<String, String>(o.length()); o.keys().forEach { m[it] = o.getString(it) }; worldLogos = m
        } catch (_: Exception) {}
    }
    private val AR_CH = Regex("[\\u0600-\\u06FF]"); private val TARAB_N = Regex("rotana|mazzika|mazika|melody|nogoum|aghani|wanasah|arabica|funoon|mawwal|tarab", RegexOption.IGNORE_CASE)
    private val QURAN_G = Regex("قرآن|quran|religio|islam|دين", RegexOption.IGNORE_CASE)
    private val WL1 = Regex("[^0-9a-z\\u0600-\\u06ff]"); private val WL2 = Regex("(hd|fhd|uhd|4k)$")
    private val CN1 = Regex("\\(\\d{3,4}[pi]\\)", RegexOption.IGNORE_CASE); private val CN2 = Regex("\\[[^\\]]*]"); private val CN3 = Regex("\\s+")
    fun wlogo(n: String): String {
        val k = n.lowercase().replace(WL1, "").replace(WL2, "")
        return worldLogos[k] ?: worldLogos[k.removeSuffix("tv")] ?: worldLogos[k + "tv"] ?: ""
    }
    fun cleanName(n: String): Pair<String, String> {
        val q = Q_RE.find(n)?.groupValues?.get(1)?.toIntOrNull()
        val nm = n.replace(CN1, "").replace(CN2, "").replace(CN3, " ").trim()
        val ql = when { q == null -> ""; q >= 1080 -> "${q}p FHD"; q >= 720 -> "${q}p HD"; else -> "${q}p" }
        return nm to ql
    }

    // ---------- m3u ----------
    private val PFX = Regex("^\\S*\\s*(قنوات|أفلام|مسلسلات|طرب)\\s*\\|")
    private val RADIO_G = Regex("radio|راديو|إذاعة|اذاعة|طرب|اغاني|أغاني|music|fm\\b", RegexOption.IGNORE_CASE)
    private val RADIO_U = Regex("\\.(mp3|aac|ogg|m4a)(\\?|$)|/radio/|icecast|shoutcast", RegexOption.IGNORE_CASE)
    private val SER = Regex("\\s*[-|:]?\\s*(S\\d{1,2}\\s*E\\d{1,4}|الموسم\\s*\\d+|الحلقة\\s*\\d+|Season\\s*\\d+|Ep(isode)?\\s*\\d+)", RegexOption.IGNORE_CASE)
    fun parseM3U(t: String, section: String, forceGroup: String?): List<Ch> {
        val out = ArrayList<Ch>(); var name: String? = null; var logo = ""; var group = "عام"
        for (raw in t.lineSequence()) {
            val l = raw.trim(); if (l.isEmpty()) continue
            if (l.startsWith("#EXTINF")) {
                name = l.substringAfterLast(",").trim()
                logo = Regex("tvg-logo=\"([^\"]*)\"").find(l)?.groupValues?.get(1) ?: ""
                group = Regex("group-title=\"([^\"]*)\"").find(l)?.groupValues?.get(1)?.ifEmpty { "عام" } ?: "عام"
            } else if (!l.startsWith("#")) {
                if (out.size >= 40000) break   // cap: very big panels (VOD) would crash small devices
                val n = name ?: l.substringAfterLast('/')
                val (cn, q) = cleanName(n)
                // رابط «الكل» من m3u.php: «🎬 أفلام | عادل إمام» → قسم الأفلام، مجلد «عادل إمام» (لا تختلط الأقسام)
                val pm = PFX.find(group)
                if (pm != null) { val m = pm; val ps = when { m.value.contains("أفلام") -> "movies"; m.value.contains("مسلسلات") -> "series"; m.value.contains("طرب") -> "radio"; else -> "live" }
                    val gg = group.substring(m.range.last + 1).trim().ifEmpty { "عام" }; val (cn2, q2) = cleanName(n)
                    out.add(Ch(n, l, logo.ifEmpty { if (ps == "live") wlogo(cn2) else "" }, forceGroup ?: gg, ps, quality = q2, clean = cn2)); name = null; logo = ""; continue }
                val auto = section == "live" || section == "auto"
                val sec = if (!auto) section else if (l.contains("/movie/")) "movies" else if (l.contains("/series/")) "series"
                    else if (section == "auto" && (RADIO_G.containsMatchIn(group) || RADIO_U.containsMatchIn(l))) "radio" else "live"   // «سحب القاعدة»: each item to its own section
                // series: one folder per show (episodes «Show S01 E05» grouped under «Show»)
                val g = forceGroup ?: if (sec == "series" && section == "auto") SER.find(n)?.let { n.substring(0, it.range.first).trim(' ', '-', '|', ':').ifEmpty { null } } ?: group else group
                out.add(Ch(n, l, logo.ifEmpty { if (sec == "live") wlogo(cn) else "" }, g, sec, quality = q, clean = cn)); name = null; logo = ""
            }
        }
        return out
    }

    // ---------- cache ----------
    private fun chToJson(c: Ch) = JSONObject().put("name", c.name).put("url", c.url).put("logo", c.logo).put("group", c.group).put("section", c.section)
    /** Called first thing at launch: if the last channel load crashed the app (e.g. a huge external list), undo it. */
    fun crashGuard(ctx: Context): Boolean {
        if (!sp(ctx).getBoolean("busy", false)) return false
        sp(ctx).edit().putBoolean("busy", false).remove("srcSig").commit()
        try { File(ctx.filesDir, "c_data.json").delete() } catch (_: Throwable) {}
        return true
    }
    /** First start (nothing saved yet): use the channel list planted inside the app — no download at all. */
    fun loadPlanted(ctx: Context): Boolean = try {
        val nd = HashMap<String, MutableList<Ch>>()
        for (sec in listOf("live", "radio", "movies", "series")) try {
            val tx = ctx.assets.open("bundle/b_$sec.m3u").bufferedReader().readText(); parseM3U(tx, sec, null).forEach { c -> nd.getOrPut(c.section) { ArrayList() }.add(c) }
        } catch (_: Throwable) {}
        if (nd.isEmpty()) false else {
            data = nd; saveCache(ctx)
            val v = try { ctx.assets.open("bundle/version.txt").bufferedReader().readText().trim() } catch (_: Throwable) { "" }
            sp(ctx).edit().putString("bVer", v).putLong("dataTs", System.currentTimeMillis()).apply(); true }
    } catch (_: Throwable) { false }
    fun loadCache(ctx: Context): Boolean {
        loadWorld(ctx)
        try { cfg = JSONObject(getStr(ctx, "cfgCache", "{}").ifEmpty { "{}" }) } catch (_: Exception) {}
        val f = File(ctx.filesDir, "c_data.json"); if (!f.exists()) return false
        // old saved lists had films / series / radio inside «بث مباشر»: drop them once, use the new sorted list
        if (sp(ctx).getInt("dataVer", 0) < 2) { sp(ctx).edit().putInt("dataVer", 2).remove("bVer").apply(); f.delete(); return false }
        return try {
            if (f.length() > 25_000_000) { f.delete(); return false }
            val o = JSONObject(f.readText()); val d = HashMap<String, MutableList<Ch>>()
            o.keys().forEach { k -> val a = o.getJSONArray(k); val l = ArrayList<Ch>(a.length())
                for (i in 0 until a.length()) { val j = a.getJSONObject(i); val (cn, q) = cleanName(j.optString("name"))
                    l.add(Ch(j.optString("name"), j.optString("url"), j.optString("logo").ifEmpty { wlogo(cn) }, j.optString("group", "عام"), k, quality = q, clean = cn)) }
                d[k] = l }
            data = d; d.values.sumOf { it.size } > 0
        } catch (_: Throwable) { false }
    }
    private fun saveCache(ctx: Context) {
        val o = JSONObject(); data.forEach { (k, l) -> val a = JSONArray(); l.forEach { a.put(chToJson(it)) }; o.put(k, a) }
        try { File(ctx.filesDir, "c_data.json").writeText(o.toString()) } catch (_: Exception) {}
    }

    /** ✅ ROOT FIX: the panel's own channels / episodes / songs (config «channels») are always put on top of whatever
     *  list the app has (cache, hourly bundle, servers) — a save in the panel shows at once, no waiting, no restart.
     *  Returns true when something changed. */
    fun applyManual(ctx: Context): Boolean {
        if (data.isEmpty() || (Lic.useOwn(ctx) && Lic.ownM3u(ctx).isNotEmpty())) return false
        val chs = cfg.optJSONArray("channels") ?: JSONArray()
        val mSig = chs.toString().hashCode().toString()
        if (mSig == sp(ctx).getString("manSig", "")) return false
        val oldMan = HashSet<String>(); sp(ctx).getString("manUrls", null)?.let { try { val a = JSONArray(it); for (i in 0 until a.length()) oldMan.add(a.optString(i)) } catch (_: Exception) {} }
        val man = HashMap<String, MutableList<Ch>>(); val newMan = JSONArray()
        for (i in 0 until chs.length()) chs.optJSONObject(i)?.let { j ->
            val (cn, q) = cleanName(j.optString("name")); val sct = j.optString("section", "live"); newMan.put(j.optString("url"))
            man.getOrPut(sct) { ArrayList() }.add(Ch(j.optString("name"), j.optString("url"), j.optString("logo"), j.optString("group", "عام"), sct, quality = q, clean = cn)) }
        val newSet = HashSet<String>(); for (i in 0 until newMan.length()) newSet.add(newMan.optString(i))
        val nd = HashMap<String, MutableList<Ch>>()
        (data.keys + man.keys).toSet().forEach { k -> val rest = (data[k] ?: emptyList()).filter { it.url !in oldMan && it.url !in newSet }
            val seen = HashSet<String>(); nd[k] = ((man[k] ?: emptyList()) + rest).filterTo(ArrayList()) { it.virt || seen.add(it.url) } }
        data = nd; saveCache(ctx); sp(ctx).edit().putString("manUrls", newMan.toString()).putString("manSig", mSig).apply()
        return true
    }

    /** Download config + all sources (blocking, call from a background thread). */
    /** force=false: channels are downloaded only once and kept; they are re-downloaded only when
     *  the admin changes the servers, after 24 h, or when the user presses «تحديث السيرفرات». */
    private const val BUNDLE = "https://raw.githubusercontent.com/sat1000com/sat1000tv/export/"
    fun refresh(ctx: Context, force: Boolean = true): Boolean {
        loadWorld(ctx)
        val url = getStr(ctx, "cfgUrl").ifEmpty { DEF_CFG }
        // kazzaz.site is asked for the (small) settings at most every 30 min — less load on the site
        val fresh = force || System.currentTimeMillis() - sp(ctx).getLong("cfgT", 0) > 30 * 60_000L || cfg.length() == 0 || cfg.optBoolean("maintenance")   // in maintenance: always ask the site (so turning it off works at once)
        val t = if (fresh) httpGet(url) else cfg.toString()
        if (fresh && t.isNotEmpty()) try { cfg = JSONObject(t); sp(ctx).edit().putString("cfgCache", cfg.toString()).putLong("cfgT", System.currentTimeMillis()).apply() } catch (_: Exception) {}
        val own = if (Lic.useOwn(ctx)) Lic.ownM3u(ctx) else ""
        val devSrc = Dev.sources(ctx)   // «جهازي»: this device's own playlists
        val sig = own + ((cfg.optJSONArray("sources")?.toString() ?: "") + (cfg.optJSONArray("channels")?.toString() ?: "") + devSrc.toString()).hashCode().toString()
        val age = System.currentTimeMillis() - sp(ctx).getLong("dataTs", 0L)
        // No background updating of the channel lists: the list planted in the app / saved cache is used as it is.
        // The lists change only with an app update, or when the user presses a refresh button (force).
        if (!force && data.isNotEmpty() && !cfg.optBoolean("bgLists", false)) { applyManual(ctx); return t.isNotEmpty() }
        // ONE ready file (made every hour from all servers, already organised & without duplicates):
        // only a tiny version check each time; the channels are downloaded again only when they really changed
        if (own.isEmpty() && devSrc.length() == 0 && cfg.optBoolean("bundle", true)) try {
            val ver = httpGet(BUNDLE + "version.txt").trim()
            if (ver.length == 40) {
                if (data.isNotEmpty() && ver == sp(ctx).getString("bVer", "")) { sp(ctx).edit().putString("srcSig", sig).apply(); applyManual(ctx); return true }
                val nd = HashMap<String, MutableList<Ch>>()
                for (sec in listOf("live", "radio", "movies", "series")) {
                    val tx = httpGet(BUNDLE + "b_$sec.m3u"); if (tx.isNotEmpty()) { parseM3U(tx, sec, null).forEach { c -> nd.getOrPut(c.section) { ArrayList() }.add(c) } }
                }
                if (nd.values.sumOf { it.size } > 0) {
                    data = nd; sp(ctx).edit().remove("manSig").remove("manUrls").apply(); applyManual(ctx); saveCache(ctx)
                    sp(ctx).edit().putString("bVer", ver).putString("srcSig", sig).putLong("dataTs", System.currentTimeMillis()).putBoolean("busy", false).apply()
                    return true
                }
            }
        } catch (_: Throwable) {}   // file not reachable -> normal way below
        if (!force && data.isNotEmpty() && sig == sp(ctx).getString("srcSig", "") && age < 24 * 3600 * 1000L) { applyManual(ctx); return t.isNotEmpty() }
        // only the panel's own episodes / channels changed (servers the same): patch them in at once, no re-download of servers
        val srcOnly = own + ((cfg.optJSONArray("sources")?.toString() ?: "") + devSrc.toString()).hashCode().toString()
        if (!force && own.isEmpty() && data.isNotEmpty() && srcOnly == sp(ctx).getString("srcOnly", "") && age < 24 * 3600 * 1000L) {
            val oldMan = HashSet<String>(); sp(ctx).getString("manUrls", null)?.let { try { val a = JSONArray(it); for (i in 0 until a.length()) oldMan.add(a.optString(i)) } catch (_: Exception) {} }
            val man = HashMap<String, MutableList<Ch>>(); val newMan = JSONArray()
            cfg.optJSONArray("channels")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let { j ->
                val (cn, q) = cleanName(j.optString("name")); val sct = j.optString("section", "live"); newMan.put(j.optString("url"))
                man.getOrPut(sct) { ArrayList() }.add(Ch(j.optString("name"), j.optString("url"), j.optString("logo"), j.optString("group", "عام"), sct, quality = q, clean = cn)) } }
            val nd = HashMap<String, MutableList<Ch>>()
            (data.keys + man.keys).toSet().forEach { k -> val rest = (data[k] ?: emptyList()).filter { it.url !in oldMan }
                val seen = HashSet<String>(); nd[k] = ((man[k] ?: emptyList()) + rest).filterTo(ArrayList()) { it.virt || seen.add(it.url) } }
            data = nd; saveCache(ctx); sp(ctx).edit().putString("srcSig", sig).putString("manUrls", newMan.toString()).putString("manSig", (cfg.optJSONArray("channels") ?: JSONArray()).toString().hashCode().toString()).apply()
            return true
        }
        sp(ctx).edit().putBoolean("busy", true).commit()   // crash guard: still true on next launch = this load killed the app
        val src = ArrayList<JSONObject>()
        cfg.optJSONArray("sources")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let { if (it.optBoolean("on", true)) src.add(it) } }
        for (i in 0 until devSrc.length()) devSrc.optJSONObject(i)?.let { src.add(it) }
        if (src.none { it.optString("section") == "radio" }) src.add(JSONObject().put("name", "راديو").put("url", "https://kazzaz.site/sat1000/pl_radio.m3u").put("section", "radio"))
        if (own.isNotEmpty()) { src.clear(); src.add(JSONObject().put("name", if (Lic.isTest(ctx)) "قناة التجربة" else "قائمتي").put("url", own).put("section", "live")) }
        val nd = HashMap<String, MutableList<Ch>>(); val bad = ArrayList<String>()
        if (own.isEmpty()) cfg.optJSONArray("channels")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let { j ->
            val (cn, q) = cleanName(j.optString("name")); val s = j.optString("section", "live")
            nd.getOrPut(s) { ArrayList() }.add(Ch(j.optString("name"), j.optString("url"), j.optString("logo"), j.optString("group", "عام"), s, quality = q, clean = cn)) } }
        val pool = java.util.concurrent.Executors.newFixedThreadPool(4)
        val futures = src.map { s -> pool.submit<Pair<JSONObject, List<Ch>>> { val xa = Xtream.parse(s.optString("url")); val xl = if (xa != null) Xtream.load(xa) else emptyList()
            if (xl.isNotEmpty()) return@submit s to xl   // Xtream panel: live / أفلام / مسلسلات sorted by its own categories
            val tx = httpGet(s.optString("url")); s to (if (tx.contains("#EXT-X-")) listOf(Ch(s.optString("name", "قناة"), s.optString("url"), "", s.optString("group").ifEmpty { s.optString("name", "قناتي") }, s.optString("section", "live").let { if (it == "auto") "live" else it }, clean = s.optString("name", "قناة")))   // a single HLS stream, not a channel list
            else if (tx.isNotEmpty()) parseM3U(tx, s.optString("section", "live"), s.optString("group").ifEmpty { null }) else emptyList()) } }
        for (f in futures) { val (s, l) = try { f.get() } catch (_: Throwable) { continue }
            if (l.isEmpty()) bad.add(s.optString("name")) else l.forEach { c -> nd.getOrPut(c.section) { ArrayList() }.add(c) } }
        pool.shutdown()
        if (bad.isNotEmpty() && own.isEmpty()) data.forEach { (k, l) -> if ((nd[k] ?: emptyList<Ch>()).isEmpty() && l.isNotEmpty()) nd[k] = l }
        nd.forEach { (k, l) -> val seen = HashSet<String>(); nd[k] = l.filter { seen.add(it.url) }.toMutableList() }
        srvTotal = src.size; srvOk = src.size - bad.size; srvBad = bad
        // no duplicates at all, across every server: same link, or same name in the same section (channel / film / series) -> keep the first
        for (k in nd.keys.toList()) {
            val seenU = HashSet<String>(); val seenN = HashSet<String>()
            nd[k] = nd[k]!!.filterTo(ArrayList()) { c ->
                val nk = c.clean.lowercase().replace(Regex("[\\s\\p{Punct}|_·•]+"), "")
                (c.virt || seenU.add(c.url)) && (c.virt || nk.isEmpty() || seenN.add(nk))
            }
        }
        val total = nd.values.sumOf { it.size }
        if (total > 0) { data = nd; saveCache(ctx); val mu = JSONArray(); cfg.optJSONArray("channels")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let { mu.put(it.optString("url")) } }
            sp(ctx).edit().putString("srcSig", sig).putString("srcOnly", own + ((cfg.optJSONArray("sources")?.toString() ?: "") + devSrc.toString()).hashCode().toString()).putString("manUrls", mu.toString()).putString("manSig", (cfg.optJSONArray("channels") ?: JSONArray()).toString().hashCode().toString()).putLong("dataTs", System.currentTimeMillis()).apply() }
        sp(ctx).edit().putBoolean("busy", false).commit()
        return total > 0
    }

    // ---------- customizations (server cfg.custom + local "custom") ----------
    data class Custom(val ren: Map<String, String>, val hidden: Set<String>, val logo: Map<String, String>, val gorder: List<String>, val corder: Map<String, List<String>>, val gmap: Map<String, String> = emptyMap(), val cmove: Map<String, String> = emptyMap())
    private fun objMap(o: JSONObject?): Map<String, String> { val m = HashMap<String, String>(); o?.keys()?.forEach { m[it] = o.optString(it) }; return m }
    private fun arrList(a: JSONArray?): List<String> = if (a == null) emptyList() else (0 until a.length()).map { a.optString(it) }
    @Volatile private var customCache: Custom? = null; private var customKey = ""
    fun invalidateCustom() { customCache = null }
    fun custom(ctx: Context): Custom {
        // cheap key (no re-serialising of the big edits list on every call — that made big lists open very slowly)
        val key = (sp(ctx).getString("custom", "") ?: "").length.toString() + "|" + System.identityHashCode(sp(ctx).getString("custom", "")) + "|" + System.identityHashCode(cfg.optJSONObject("custom"))
        customCache?.let { if (key == customKey) return it }
        customKey = key
        return customRaw(ctx).also { customCache = it }
    }
    private fun customRaw(ctx: Context): Custom {
        val g = cfg.optJSONObject("custom") ?: JSONObject(); val l = getObj(ctx, "custom")
        val co = HashMap<String, List<String>>()
        listOf(g, l).forEach { o -> o.optJSONObject("corder")?.let { c -> c.keys().forEach { co[it] = arrList(c.optJSONArray(it)) } } }
        return Custom(objMap(g.optJSONObject("ren")) + objMap(l.optJSONObject("ren")),
            (arrList(g.optJSONArray("hidden")) + arrList(l.optJSONArray("hidden")) + arrList(try { JSONArray(getStr(ctx, "devDeny").ifEmpty { "[]" }) } catch (_: Exception) { JSONArray() }).map { "g:$it" }).toSet(),
            objMap(g.optJSONObject("logo")) + objMap(l.optJSONObject("logo")),
            arrList(l.optJSONArray("gorder")).ifEmpty { arrList(g.optJSONArray("gorder")) }, co,
            objMap(g.optJSONObject("gmap")) + objMap(l.optJSONObject("gmap")), objMap(g.optJSONObject("cmove")) + objMap(l.optJSONObject("cmove")))
    }

    /** Panel organisation + my local edits = the final organisation I see. */
    fun mergedCustom(ctx: Context): JSONObject {
        val o = getObj(ctx, "custom"); val srv = cfg.optJSONObject("custom") ?: JSONObject(); val full = JSONObject()
        listOf("ren", "logo", "gmap", "cmove", "corder").forEach { k -> val m = JSONObject(); listOf(srv, o).forEach { src -> src.optJSONObject(k)?.let { x -> x.keys().forEach { m.put(it, x.get(it)) } } }; full.put(k, m) }
        val hid = LinkedHashSet<String>(); listOf(srv, o).forEach { src -> src.optJSONArray("hidden")?.let { a -> for (i in 0 until a.length()) hid.add(a.optString(i)) } }; full.put("hidden", JSONArray(hid.toList()))
        full.put("gorder", o.optJSONArray("gorder") ?: srv.optJSONArray("gorder") ?: JSONArray()); return full
    }
    /** Manager mode: send the final organisation straight to the server for everyone. Blocking. */
    fun managerPush(ctx: Context, check: Boolean = false, pass: String = getStr(ctx, "mgrPass")): Boolean = try {
        val full = if (check) null else mergedCustom(ctx)
        val con = URL("https://kazzaz.site/sapro/admin/custom_apply.php").openConnection() as HttpURLConnection
        con.connectTimeout = 10000; con.readTimeout = 20000; con.doOutput = true; con.requestMethod = "POST"
        con.setRequestProperty("X-Pass", pass); con.setRequestProperty("Content-Type", "application/json")
        con.outputStream.use { it.write((if (check) JSONObject().put("action", "check") else JSONObject().put("custom", full)).toString().toByteArray()) }
        val ok = con.responseCode == 200
        if (ok && full != null) { cfg.put("custom", full); sp(ctx).edit().remove("custom").putString("cfgCache", cfg.toString()).apply(); invalidateCustom() }
        ok
    } catch (_: Exception) { false }
    fun isManager(ctx: Context) = getStr(ctx, "mgrPass").isNotEmpty()

    fun sectionTitle(s: String, def: String) = cfg.optJSONObject("sections")?.optJSONObject(s)?.optString("title")?.ifEmpty { null } ?: def

    /** Items of a section with customizations applied (+ virtual Quran/Tarab groups for live). */
    fun items(ctx: Context, section: String): List<Ch> {
        val cu = custom(ctx)
        val base: List<Ch> = when (section) {
            "favorites" -> jsonList(getArr(ctx, "favs"), section)
            "recent" -> jsonList(getArr(ctx, "recent"), section)
            "top" -> { val cnt = getObj(ctx, "counts"); data.values.flatten().filter { cnt.optInt(it.url) > 0 }.sortedByDescending { cnt.optInt(it.url) }.take(60) }
            else -> data[section] ?: emptyList()
        }
        var l = base.filter { "c:" + it.url !in cu.hidden }.map { c ->
            val nn = cu.ren["c:" + c.url]; val lg = cu.logo[c.url]
            val ng = if (section == "favorites" || section == "recent" || section == "top") null else cu.cmove[c.url] ?: cu.gmap[c.group]   // merged groups / moved channels
            if (nn != null || lg != null || ng != null) c.copy(name = nn ?: c.name, clean = nn ?: c.clean, logo = lg ?: c.logo, group = ng ?: c.group) else c }
        if (section == "live") {
            val seenT = HashSet<String>(); val seenQ = HashSet<String>()
            val tarab = l.filter { TARAB_RE.containsMatchIn(it.name) && (ARAB_G.containsMatchIn(it.group) || AR_CH.containsMatchIn(it.name) || TARAB_N.containsMatchIn(it.name)) && seenT.add(it.url) }.map { it.copy(group = TARAB, virt = true) }
            val quran = l.filter { (QURAN_RE.containsMatchIn(it.name) || QURAN_G.containsMatchIn(it.group)) && seenQ.add(it.url) }.map { it.copy(group = QURAN, virt = true) }
            l = l + tarab + quran
        }
        return l
    }
    private fun jsonList(a: JSONArray, section: String): List<Ch> = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { j ->
        val (cn, q) = cleanName(j.optString("name")); Ch(j.optString("name"), j.optString("url"), j.optString("logo"), j.optString("group", "عام"), section, quality = q, clean = cn) }

    fun groups(ctx: Context, section: String, items: List<Ch>): List<Pair<String, Int>> {
        val cu = custom(ctx); val cnt = LinkedHashMap<String, Int>()
        items.forEach { cnt[it.group] = (cnt[it.group] ?: 0) + 1 }
        val front = listOf(QURAN, TARAB).filter { cnt.containsKey(it) }
        var gs = front + cnt.keys.filter { it !in front }
        gs = gs.filter { "g:$it" !in cu.hidden }
        if (cu.gorder.isNotEmpty()) gs = gs.sortedBy { val i = cu.gorder.indexOf(it); if (i < 0) 1_000_000 else i }
        return gs.map { it to (cnt[it] ?: 0) }
    }
    fun groupLabel(ctx: Context, g: String) = custom(ctx).ren["g:$g"] ?: g
    fun channelsOf(ctx: Context, items: List<Ch>, g: String): List<Ch> {
        val o = custom(ctx).corder[g] ?: emptyList()
        val l = items.filter { it.group == g }
        return if (o.isEmpty()) l else l.sortedBy { val i = o.indexOf(it.url); if (i < 0) 1_000_000 else i }
    }

    fun recordPlay(ctx: Context, c: Ch) {
        val o = JSONObject().put("name", c.name).put("url", c.url).put("logo", c.logo).put("group", c.group).put("section", c.section)
        val r = getArr(ctx, "recent"); val n = JSONArray(); n.put(o)
        for (i in 0 until r.length()) { val j = r.optJSONObject(i) ?: continue; if (j.optString("url") != c.url && n.length() < 50) n.put(j) }
        putArr(ctx, "recent", n)
        val cnt = getObj(ctx, "counts"); cnt.put(c.url, cnt.optInt(c.url) + 1); sp(ctx).edit().putString("counts", cnt.toString()).apply()
        sp(ctx).edit().putString("last", o.toString()).apply()
    }
    fun isFav(ctx: Context, url: String): Boolean { val a = getArr(ctx, "favs"); return (0 until a.length()).any { a.optJSONObject(it)?.optString("url") == url } }
    fun toggleFav(ctx: Context, c: Ch): Boolean {
        val a = getArr(ctx, "favs"); val n = JSONArray(); var had = false
        for (i in 0 until a.length()) { val j = a.optJSONObject(i) ?: continue; if (j.optString("url") == c.url) had = true else n.put(j) }
        if (!had) { val m = JSONArray(); m.put(JSONObject().put("name", c.name).put("url", c.url).put("logo", c.logo).put("group", c.group)); for (i in 0 until n.length()) m.put(n.get(i)); putArr(ctx, "favs", m) } else putArr(ctx, "favs", n)
        return !had
    }

    fun verNum(v: String) = v.split(".").map { it.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: 0 }.let { (it + listOf(0, 0, 0)).take(3) }.fold(0L) { a, n -> a * 1000 + n }
}
