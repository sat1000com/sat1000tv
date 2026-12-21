package site.kazzaz.sitr

import org.json.JSONObject

/** What happened on each site in this session. Lives in memory only: closing the app erases it. */
object Report {
    class Site(val host: String) {
        var title = ""; var pages = 0; var last = 0L; var secure = true
        var blocked: Map<String, Int> = emptyMap(); var allowed: Map<String, Int> = emptyMap()
        val blockedTotal get() = blocked.values.sum()
    }
    private val all = LinkedHashMap<String, Site>()
    private val early = HashMap<String, JSONObject>()

    fun visit(url: String, title: String) {
        if (!url.startsWith("http")) return
        val h = Links.host(url); if (h.isEmpty()) return
        val s = all.getOrPut(h) { Site(h) }
        s.pages++; s.last = System.currentTimeMillis(); s.secure = url.startsWith("https:")
        if (title.isNotBlank()) s.title = title
        early.remove(h)?.let { fill(s, it) }
        if (all.size > 200) all.values.minByOrNull { it.last }?.let { all.remove(it.host) }
    }
    fun title(url: String, t: String) { if (t.isNotBlank()) all[Links.host(url)]?.title = t }

    fun merge(o: JSONObject) = o.keys().forEach { h -> val v = o.getJSONObject(h); all[h]?.let { fill(it, v) } ?: early.put(h, v) }
    private fun fill(s: Site, o: JSONObject) { s.blocked = map(o.optJSONObject("b")); s.allowed = map(o.optJSONObject("a")) }
    private fun map(o: JSONObject?): Map<String, Int> = o?.keys()?.asSequence()?.associateWith { o.getInt(it) } ?: emptyMap()

    fun sites() = all.values.sortedByDescending { it.last }
    /** Every blocked host in this session, with its total. */
    fun blockedHosts(): Map<String, Int> = HashMap<String, Int>().also { m -> all.values.forEach { s -> s.blocked.forEach { (h, n) -> m[h] = (m[h] ?: 0) + n } } }
    fun seenOn(hosts: List<String>) = all.values.filter { s -> hosts.any { it in s.blocked } }.map { it.host }
    fun site(h: String) = all[h]
    fun clear() { all.clear(); early.clear() }

    fun summary(s: Site): String {
        if (s.blocked.isEmpty()) return "لم يُمنع شيء"
        val names = Trackers.group(s.blocked).filter { it.known }.take(3).joinToString("، ") { it.name }
        return "مُنع ${s.blockedTotal}" + if (names.isNotEmpty()) ": $names" else " من طلبات الإعلانات والتتبع"
    }

    private fun parties(g: List<Trackers.Group>) = g.sumOf { if (it.known) 1 else it.hosts.size }

    fun verdict(s: Site, off: Boolean): String {
        val g = Trackers.group(s.blocked)
        return when {
            off -> "أوقفتَ الدرع في هذا الموقع، فالجهات المذكورة أدناه تستطيع معرفة زيارتك."
            g.isEmpty() -> "لم يحاول الموقع الاتصال بأي جهة تتبع معروفة لدينا."
            g.any { it.kind == Trackers.REPLAY } -> "يستخدم الموقع أداة قد تسجّل حركتك ولمساتك في الصفحة. منعها الدرع مع ${s.blockedTotal - g.filter { it.kind == Trackers.REPLAY }.sumOf { it.count }} من الطلبات الأخرى."
            parties(g) >= 10 -> "تتبّع كثيف: حاول الموقع الاتصال بجهات خارجية كثيرة للإعلانات أو التتبع، ومنعها الدرع كلها (${parties(g)})."
            else -> "حاول الموقع الاتصال بجهات خارجية للإعلانات أو التتبع (${parties(g)})، ومنعها الدرع."
        }
    }
}

/** Plain-language names for the companies behind common outside hosts. */
object Trackers {
    const val REPLAY = "replay"
    class Group(val name: String, val what: String, val kind: String, val known: Boolean, val count: Int, val hosts: List<String>)
    private class Who(val name: String, val kind: String, vararg val d: String)
    private val WHAT = mapOf(
        "ads" to "إعلانات: يعرض إعلانات ويتابع اهتماماتك بين المواقع.",
        "stats" to "قياس الزيارات: يحسب من زار الصفحة ومن أين وماذا فتح.",
        "social" to "شبكة اجتماعية: قد تربط زيارتك بحسابك فيها.",
        REPLAY to "تسجيل الاستخدام: قد يسجّل حركة إصبعك ولمساتك في الصفحة.",
        "data" to "جمع بيانات: يبني ملفاً عن الزوار ويبيعه للمعلنين.",
        "google" to "ملفات من جوجل مثل الخطوط والخرائط و«أنا لست روبوتاً». طلبها يكشف زيارتك لجوجل.",
        "video" to "فيديو يوتيوب مضمّن في الصفحة.",
        "cdn" to "توزيع ملفات: يسلّم صور الموقع وبرامجه من خادم قريب.",
        "consent" to "نافذة الموافقة على ملفات الارتباط.",
        "pay" to "خدمة دفع.",
        "other" to "نطاقات لا نعرف أصحابها.",
        "blocked" to "نطاقات في قائمة المنع لأنها للإعلانات أو التتبع أو مواقع ضارة، ولا نعرف أصحابها.")
    private val LIST = listOf(
        Who("إعلانات جوجل", "ads", "doubleclick.net", "googlesyndication.com", "googleadservices.com", "googletagservices.com", "2mdn.net", "admob.com"),
        Who("إحصاءات جوجل", "stats", "google-analytics.com", "googletagmanager.com", "app-measurement.com", "crashlytics.com", "googleoptimize.com"),
        Who("يوتيوب", "video", "youtube.com", "youtube-nocookie.com", "ytimg.com", "googlevideo.com", "youtu.be"),
        Who("جوجل", "google", "googleapis.com", "gstatic.com", "google.com", "googleusercontent.com", "ggpht.com", "recaptcha.net"),
        Who("فيسبوك وإنستغرام (ميتا)", "social", "facebook.com", "facebook.net", "fbcdn.net", "instagram.com", "cdninstagram.com"),
        Who("تيك توك", "social", "tiktok.com", "tiktokcdn.com", "byteoversea.com", "ibytedtos.com"),
        Who("إكس (تويتر)", "social", "twitter.com", "x.com", "twimg.com", "ads-twitter.com", "t.co"),
        Who("سناب شات", "social", "snapchat.com", "sc-static.net"), Who("لينكدإن", "social", "linkedin.com", "licdn.com"),
        Who("بنترست", "social", "pinterest.com", "pinimg.com"),
        Who("إعلانات أمازون", "ads", "amazon-adsystem.com"), Who("إعلانات مايكروسوفت", "ads", "bat.bing.com", "adnxs.com"),
        Who("مايكروسوفت Clarity", REPLAY, "clarity.ms"), Who("Hotjar", REPLAY, "hotjar.com", "hotjar.io"), Who("FullStory", REPLAY, "fullstory.com"), Who("Mouseflow", REPLAY, "mouseflow.com"),
        Who("ياندكس Metrica", REPLAY, "mc.yandex.ru", "mc.yandex.com"),
        Who("Criteo", "ads", "criteo.com", "criteo.net"), Who("Taboola", "ads", "taboola.com"), Who("Outbrain", "ads", "outbrain.com"),
        Who("PubMatic", "ads", "pubmatic.com"), Who("Magnite", "ads", "rubiconproject.com"), Who("Index Exchange", "ads", "casalemedia.com"),
        Who("The Trade Desk", "ads", "adsrvr.org"), Who("OpenX", "ads", "openx.net"), Who("Teads", "ads", "teads.tv"), Who("AdRoll", "ads", "adroll.com"), Who("RTB House", "ads", "creativecdn.com"),
        Who("Comscore", "stats", "scorecardresearch.com"), Who("Chartbeat", "stats", "chartbeat.com", "chartbeat.net"), Who("Nielsen", "stats", "imrworldwide.com"),
        Who("Segment", "stats", "segment.com", "segment.io"), Who("Mixpanel", "stats", "mixpanel.com"), Who("Amplitude", "stats", "amplitude.com"),
        Who("New Relic", "stats", "newrelic.com", "nr-data.net"), Who("Gemius", "stats", "gemius.pl"), Who("Sentry", "stats", "sentry.io", "sentry-cdn.com"), Who("إحصاءات Cloudflare", "stats", "cloudflareinsights.com"),
        Who("أدوبي", "data", "demdex.net", "omtrdc.net", "everesttech.net"), Who("Oracle", "data", "bluekai.com", "addthis.com"), Who("LiveRamp", "data", "rlcdn.com"), Who("Quantcast", "data", "quantserve.com", "quantcount.com"), Who("Lotame", "data", "crwdcntrl.net"),
        Who("OneTrust", "consent", "onetrust.com", "cookielaw.org"), Who("Cookiebot", "consent", "cookiebot.com"),
        Who("Cloudflare", "cdn", "cloudflare.com"), Who("jsDelivr", "cdn", "jsdelivr.net"), Who("unpkg", "cdn", "unpkg.com"), Who("Amazon CloudFront", "cdn", "cloudfront.net", "amazonaws.com"),
        Who("Akamai", "cdn", "akamaihd.net", "akamaized.net", "akamai.net"), Who("Fastly", "cdn", "fastly.net"), Who("Bootstrap", "cdn", "bootstrapcdn.com"),
        Who("PayPal", "pay", "paypal.com", "paypalobjects.com"), Who("Stripe", "pay", "stripe.com", "stripe.network"), Who("iyzico", "pay", "iyzipay.com", "iyzico.com"))
    private val BY = LIST.flatMap { w -> w.d.map { it to w } }.toMap()

    private fun who(h: String): Who? {
        var x = h
        while (x.contains('.')) { BY[x]?.let { return it }; x = x.substringAfter('.') }
        return if (Links.isGoogle(h)) BY["google.com"] else null
    }

    /** Known companies first, busiest first; everything unknown goes in one group at the end. */
    fun group(m: Map<String, Int>, blocked: Boolean = true): List<Group> =
        m.entries.groupBy { who(it.key) }.map { (w, es) ->
            val e = es.sortedByDescending { it.value }
            val k = w?.kind ?: if (blocked) "blocked" else "other"
            Group(w?.name ?: "جهات غير معروفة", WHAT.getValue(k), k, w != null, e.sumOf { it.value }, e.map { it.key })
        }.sortedWith(compareByDescending<Group> { it.known }.thenByDescending { it.count })
}
