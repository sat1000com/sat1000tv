package site.kazzaz.app

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.select.Elements
import java.net.URLDecoder

/* نماذج البيانات التي تُستخرج من صفحات الموقع وتُعرض بشاشات أصلية */
data class AdCard(val id: Int, val title: String, val price: String, val spec: String, val city: String, val date: String,
                  val img: String?, val badge: String = "", val url: String = "index.php?p=ad&id=$id", val nego: Boolean = false)
data class Tile(val name: String, val sub: String, val img: String?, val emoji: String, val url: String)
data class Section(val title: String, val cards: List<AdCard>)
data class Opt(val value: String, val label: String, val selected: Boolean = false, val img: String? = null, val group: String = "", val cur: String = "", val dial: String = "")
data class Field(val key: String, val name: String, val type: String, val label: String, val hint: String, val value: String,
                 val options: List<Opt> = emptyList(), val required: Boolean = false, val multiple: Boolean = false,
                 val max: Int = 0, val reload: String? = null, val ph: String = "", val unit: String = "", val gps: Boolean = false)
data class Submit(val name: String, val value: String, val label: String, val danger: Boolean)
data class FormSpec(val action: String, val post: Boolean, val hidden: List<Pair<String, String>>, val fields: List<Field>,
                    val submits: List<Submit>, val confirm: String?)
data class Bubble(val text: String, val time: String, val mine: Boolean)
data class Convo(val url: String, val name: String, val ad: String, val last: String, val time: String, val unread: Int, val img: String?)
data class PostItem(val id: Int, val date: String, val body: String, val img: String?, val likes: Int, val comments: Int,
                    val liked: Boolean, val link: String?, val linkLabel: String)
data class Comment(val name: String, val time: String, val text: String, val site: Boolean, val reply: Boolean)
data class Link(val url: String, val label: String, val on: Boolean = false)
data class AdFull(val id: Int, val title: String, val price: String, val meta: List<String>, val images: List<String>,
                  val specs: List<Pair<String, String>>, val feats: List<Pair<String, List<String>>>, val desc: String,
                  val trail: List<Link>, val seller: String, val sellerInfo: String, val sellerUrl: String?, val tel: String?,
                  val wa: String?, val chat: String?, val lat: Double?, val lng: Double?, val place: String, val favForm: FormSpec?,
                  val isFav: Boolean, val report: FormSpec?, val similar: List<AdCard>, val alert: String)

data class MyAd(val url: String, val title: String, val price: String, val views: Int, val status: String, val live: Boolean, val img: String?)
data class Region(val value: String, val name: String, val n: Int)
data class MRow(val label: String, val value: String, val icon: String?)

sealed interface Block {
    data class Head(val text: String, val link: Link?) : Block
    data class Txt(val text: String, val muted: Boolean = false) : Block
    data class Alert(val text: String, val kind: String) : Block
    data class Row(val url: String, val lines: List<String>, val badge: String, val img: String?, val emoji: String) : Block
    data class Btn(val url: String, val label: String) : Block
    data class Img(val url: String, val small: Boolean = false) : Block
    data class Member(val name: String, val role: String, val img: String?, val rows: List<MRow>, val verified: Boolean = false) : Block
    data class Chips(val links: List<Link>) : Block
    data class Cards(val cards: List<AdCard>) : Block
    data class Specs(val rows: List<Pair<String, String>>) : Block
    data class Form(val form: FormSpec) : Block
    data class Post(val post: PostItem) : Block
    data class Empty(val text: String) : Block
    data class User(val name: String, val sub: String, val img: String?) : Block
    data class Box(val blocks: List<Block>) : Block
}

private inline fun Elements.only(p: (Element) -> Boolean): List<Element> = this.toList().filter(p)

object Parse {
    fun param(url: String, k: String): String? = Regex("[?&]" + Regex.escape(k) + "=([^&#]*)").find(url)?.groupValues?.get(1)
        ?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
    fun page(url: String): String = param(url, "p") ?: ""

    /** تحليل الصفحة مع إظهار البريد الذي تخفيه الحماية خلف [email protected] */
    fun html(s: String, base: String): Document { val d = Jsoup.parse(s, base)
        d.select("[data-cfemail]").forEach { e -> val h = e.attr("data-cfemail"); val t = runCatching { val k = h.substring(0, 2).toInt(16); h.substring(2).chunked(2).map { (it.toInt(16) xor k).toByte() }.toByteArray().toString(Charsets.UTF_8) }.getOrDefault("")
            if (t.contains("@")) e.replaceWith(TextNode(t)) }
        // الموقع يضع بطاقة العضو ومعلوماته في مربعين متجاورين: نجمعهما ليُعرفا كبطاقة واحدة
        d.select(".pcard").forEach { c -> val i = c.nextElementSibling(); if (c.selectFirst(".pi-v") == null && i != null && i.selectFirst(".pi-v") != null && i.selectFirst(".pc-name") == null) c.appendChild(i) }
        return d }
    private fun isFlag(e: Element) = e.tagName() == "img" && (e.classNames().any { it.startsWith("flag") } || e.attr("src").contains("/flags/"))
    private fun isSmall(e: Element): Boolean { val w = (e.attr("width").toIntOrNull() ?: 999)
        return w <= 96 || e.attr("src").contains("avatar") || generateSequence(e) { it.parent() }.take(3).any { p -> p.classNames().any { it == "av" || it.startsWith("av-") || it.endsWith("-av") || it.contains("avatar") || it.contains("logo") || it == "ic" || it == "icon" } } }

    fun main(d: Document): Element = d.selectFirst("main") ?: d.body()

    /** نص مع المحافظة على الأسطر */
    fun lines(e: Element): String {
        val c = e.clone()
        c.select("script,style,svg").remove()
        c.select("small,time,code,.muted").forEach { if (it !== c) { it.before(TextNode(" ")); it.after(TextNode(" ")) } }
        c.select("br").forEach { it.after(TextNode("\u0001")); it.remove() }
        c.select("p,li,div,h2,h3").forEach { if (it !== c) { it.prependChild(TextNode("\n")); it.appendChild(TextNode("\n")) } }
        return c.wholeText().replace('\u00a0', ' ').replace(Regex("[ \t\r]*\n?[ \t\r]*\u0001[ \t\r]*\n?"), "\n").lines().joinToString("\n") { it.trim().replace(Regex("[ \t]+"), " ") }
            .replace(Regex("\n{3,}"), "\n\n").trim()
    }

    private fun imgOf(e: Element?): String? = e?.let { it.attr("data-src").ifBlank { it.attr("src") } }
        ?.takeIf { it.isNotBlank() && !it.contains("noimg") && !it.startsWith("data:") }
    private fun isAd(h: String) = page(h) == "ad" && param(h, "id")?.toIntOrNull() != null
    private val dateRx = Regex("\\d{4}-\\d{2}-\\d{2}")
    private val digitsRx = Regex("\\d+")
    private val agoRx = Regex("(^|\\s)(قبل|منذ|الآن|önce|şimdi)(\\s|$)")
    fun isDate(s: String) = dateRx.containsMatchIn(s) || agoRx.containsMatchIn(s)
    /** عمر الإعلان بالساعات من نص تاريخه («قبل 5 ساعة»، «22 dk önce»)، أو null إن لم يُعرف */
    fun hours(s: String): Int? { if (s.isBlank()) return null; if (dateRx.containsMatchIn(s)) return Int.MAX_VALUE; if (!isDate(s)) return null; val t = Smart.norm(s); fun h(vararg k: String) = k.any { t.contains(it) }
        val n = digitsRx.find(t)?.value?.toIntOrNull() ?: 1
        return when { h("ثاني", "ثوان", "saniye", "sn", "دقيق", "دقايق", "dakika", "dk") -> 0; h("ساع", "saat", "sa ") -> n; h("يوم", "ايام", "gun") -> n * 24; h("اسبوع", "اسابيع", "hafta") -> n * 168; h("شهر", "اشهر", "ay ", "سن", "yil") -> Int.MAX_VALUE; h("الان", "simdi", "az once") -> 0; else -> null } }
    /** محافظات الدولة مع عدد إعلاناتها، الأكثر أولاً */
    fun regions(d: Document): List<Region> = main(d).select("a[href]").toList().mapNotNull { a -> val h = a.attr("href"); val v = param(h, "city"); if (page(h) != "search" || v.isNullOrBlank() || param(h, "cat") != null) return@mapNotNull null
            val t = strip(a.text()); val n = Regex("(\\d+)\\s*$").find(t)?.value?.trim()?.toIntOrNull() ?: 0; Region(v, if (Lang.tr) strip(t.removeSuffix("$n").replace(v, "")).ifBlank { v } else v, n) }
        .distinctBy { it.value }.sortedByDescending { it.n }

    /** السعر وحده، وهل هو قابل للتفاوض */
    fun priceOf(e: Element?): Pair<String, Boolean> { if (e == null) return "" to false; val c = e.clone(); val n = c.select(".nego"); val has = n.isNotEmpty(); n.remove(); return strip(c.text()) to has }
    fun card(a: Element): AdCard? {
        val h = a.attr("href"); if (!isAd(h)) return null
        val id = param(h, "id")!!.toInt()
        val title = (a.selectFirst(".ct") ?: a.selectFirst("b") ?: a.selectFirst("h3"))?.text()?.trim() ?: a.text().trim()
        if (title.isEmpty()) return null
        val meta = a.select(".meta > span").map { s -> (s.select("img").eachAttr("alt").filter { it.isNotBlank() } + s.text()).joinToString(" ").trim() }.filter { it.isNotEmpty() }
        val date = meta.lastOrNull { isDate(it) } ?: ""
        val (price, nego) = priceOf(a.selectFirst(".pr"))
        return AdCard(id, title, price, a.selectFirst(".spec-line")?.text().orEmpty(),
            meta.firstOrNull { it != date } ?: "", date, imgOf(a.selectFirst(".thumb img") ?: a.selectFirst("img:not(.flag)")),
            a.select(".ribbon").joinToString(" ") { it.text() }, nego = nego)
    }
    fun cards(e: Element): List<AdCard> = e.select("a.card, .cards a[href]").mapNotNull { card(it) }.distinctBy { it.id }
        .ifEmpty { e.select("a[href*='p=ad']").only { it.selectFirst(".ct") != null }.mapNotNull { card(it) }.distinctBy { it.id } }
        .ifEmpty { e.select("a[href*='p=ad']").only { it.text().length > 5 && it.closest(".crumbs") == null }.mapNotNull { card(it) }.distinctBy { it.id } }

    fun loggedIn(d: Document): Boolean? {
        if (d.selectFirst("a[href*='p=logout'], form[action*='p=logout']") != null) return true
        val nav = d.select("a[href]").map { it.attr("href") }
        if (nav.any { page(it) == "register" || page(it) == "login" }) return false
        return if (nav.any { page(it) == "account" }) true else null
    }
    fun unread(d: Document): Int = d.select("a[href*='p=messages']").firstNotNullOfOrNull { digitsRx.find(it.text())?.value?.toIntOrNull() } ?: 0
    fun flash(d: Document): Pair<String, Boolean>? = (d.select(".flash, .toast, .alert.ok, .alert.err").firstOrNull { it.text().isNotBlank() })
        ?.let { it.text() to it.hasClass("err") }
    fun csrf(d: Document): String = d.selectFirst("meta[name=csrf]")?.attr("content")
        ?: d.selectFirst("input[name=_csrf]")?.attr("value") ?: ""
    fun country(d: Document): String = d.selectFirst("header summary, .topbar summary, details summary")?.text()?.replace("▾", "")?.substringBefore("·")?.trim().orEmpty()

    val COUNTRY = setOf("turkey", "syria", "germany", "jordan", "saudi", "uae", "kuwait", "qatar", "egypt", "morocco", "algeria", "tunisia", "lebanon", "iraq", "libya")
    private fun strip(s: String) = s.replace(Regex("\\s+"), " ").trim()

    private fun tile(a: Element): Tile {
        val nm = a.selectFirst(".nm, h2, h3, b, .cn")?.text()?.trim()
        val sub = a.selectFirst(".ct, small, .cs, .muted")?.text()?.trim()
        val own = strip(a.clone().also { it.select(".pill, .r, .em, .chev, svg").remove() }.text())
        val num = Regex("(\\d+\\s*\\S+\\s*·\\s*)?\\d+\\s*(إعلان|ilan).*$").find(own)?.value ?: ""
        val name = nm ?: own.removeSuffix(num).trim()
        return Tile(name, sub?.takeIf { it != name } ?: num.ifBlank { a.selectFirst(".pill")?.text().orEmpty() }, imgOf(a.selectFirst("img")), a.selectFirst(".em")?.text().orEmpty(), a.attr("href"))
    }
    fun countries(d: Document): List<Tile> = main(d).select("a[href]").only { page(it.attr("href")) in COUNTRY || param(it.attr("href"), "site") != null }
        .map { tile(it) }.distinctBy { it.url }
    /** أقسام صفحة فرعية: ما له فروع يفتح صفحة أقسام، والأخير يفتح إعلاناته مباشرة */
    fun subs(d: Document, id: String): List<Tile> = main(d).select("a[href]").filter { a -> val h = a.attr("href"); a.closest(".crumbs, .pager, .chips") == null &&
            (page(h) == "cats" && param(h, "id") != null || page(h) == "search" && param(h, "cat").let { it != null && it != id }) }
        .map { tile(it) }.map { it.copy(name = it.name.trim('‹', '›', ' ').replace(Regex("\\s+\\d+$"), "").trim()) }.filter { t -> t.name.any { it.isLetterOrDigit() } }.distinctBy { it.url }
    fun categories(d: Document): List<Tile> = main(d).select("a[href]").only { page(it.attr("href")) == "cats" && param(it.attr("href"), "id") != null }
        .filter { it.closest(".crumbs") == null }.map { tile(it) }.distinctBy { it.url }
    fun banners(d: Document): List<Pair<String, String>> = main(d).select(".banners a, .banner a").mapNotNull { a -> imgOf(a.selectFirst("img"))?.let { it to a.attr("href") } }

    fun sections(d: Document): List<Section> {
        val out = ArrayList<Section>(); var title = ""
        for (e in main(d).allElements) {
            if (e.hasClass("sec-title")) title = strip(e.ownText().ifBlank { e.text() })
            if (e.hasClass("cards")) cards(e).takeIf { it.isNotEmpty() }?.let { out += Section(title, it) }
        }
        if (out.isEmpty()) cards(main(d)).takeIf { it.isNotEmpty() }?.let { out += Section("أحدث الإعلانات", it) }
        return out
    }
    fun nextPage(d: Document): String? {
        val pg = d.selectFirst(".pager") ?: return null
        val cur = pg.selectFirst("b, .on")?.text()?.toIntOrNull() ?: return null
        return pg.select("a[href]").firstOrNull { param(it.attr("href"), "page")?.toIntOrNull() == cur + 1 }?.attr("href")
    }

    // ---------------- النماذج ----------------
    private fun labelOf(f: Element, i: Element): Pair<String, String> {
        val l = i.closest("label") ?: i.id().takeIf { it.isNotEmpty() }?.let { id -> f.select("label").firstOrNull { it.attr("for") == id } }
        if (l == null) {
            val p = i.previousElementSibling()
            return (if (p != null && p.tagName() in setOf("b", "label", "span")) p.text() else "") to ""
        }
        val c = l.clone(); val hint = c.select(".hint, small").joinToString(" ") { it.text() }
        c.select(".hint, small, select, input, textarea, button, datalist, svg, script").remove()
        return strip(c.text()) to hint
    }
    private fun isTrap(i: Element) = i.attr("name") == "website" || i.closest(".hp, .hpot, .honeypot, [aria-hidden=true]") != null

    fun form(f: Element): FormSpec {
        val hidden = ArrayList<Pair<String, String>>(); val fields = ArrayList<Field>(); val seen = HashSet<String>(); var n = 0
        val controls = f.select("input, select, textarea")
        for (i in controls) {
            val name = i.attr("name"); val type = if (i.tagName() == "input") i.attr("type").lowercase().ifEmpty { "text" } else i.tagName()
            if (type == "hidden") { if (name.isNotEmpty()) hidden += name to i.attr("value"); continue }
            if (type in setOf("submit", "button", "image", "reset")) continue
            if (isTrap(i)) { hidden += name to ""; continue }
            val reload = i.attr("data-reload-cat").ifEmpty { null }
            if (name.isEmpty() && reload == null) continue
            val (label, hint) = labelOf(f, i)
            when (type) {
                "checkbox", "radio" -> {
                    if (!seen.add("$type:$name")) continue
                    val group = controls.only { it.attr("name") == name && it.attr("type").lowercase() == type }
                    val opts = group.map { o -> Opt(o.attr("value").ifEmpty { "on" }, labelOf(f, o).first.ifBlank { o.parent()?.text().orEmpty() }, o.hasAttr("checked"), imgOf(o.closest("label")?.selectFirst("img"))) }
                    val title = if (group.size > 1) (i.closest(".checks, .radios, .group, fieldset")?.let { g -> g.selectFirst("legend, b")?.text() ?: g.previousElementSibling()?.takeIf { it.tagName() in setOf("b", "span", "label", "div", "p") && it.select("input,select").isEmpty() }?.text() } ?: "") else ""
                    fields += Field(name, name, if (type == "radio") "radio" else if (group.size > 1 || name.endsWith("[]")) "checks" else "check", title.ifBlank { if (group.size == 1) label else "" }, hint,
                        "", opts, i.hasAttr("required"))
                }
                "select" -> {
                    val opts = i.select("option").map { Opt(if (it.hasAttr("value")) it.attr("value") else it.text(), strip(it.text()), it.hasAttr("selected"), group = it.closest("optgroup")?.attr("label").orEmpty(), cur = it.closest("optgroup")?.attr("data-cur").orEmpty(), dial = it.closest("optgroup")?.attr("data-dial").orEmpty()) }
                    val key = name.ifEmpty { "@${n++}" }
                    fields += Field(key, name, "select", label, hint, (opts.firstOrNull { it.selected } ?: opts.firstOrNull())?.value.orEmpty(), opts, i.hasAttr("required"), reload = reload)
                }
                "file" -> fields += Field(name, name, "file", label, hint, "", multiple = i.hasAttr("multiple"), required = i.hasAttr("required"), max = i.attr("data-max").toIntOrNull() ?: if (i.hasAttr("multiple")) 8 else 1)
                else -> {
                    val list = i.attr("list").takeIf { it.isNotEmpty() }?.let { id -> f.ownerDocument()?.getElementById(id)?.select("option")?.map { Opt(it.attr("value"), it.attr("value")) } } ?: emptyList()
                    fields += Field(name, name, type, label.ifBlank { i.attr("placeholder") }, hint,
                        if (type == "textarea") i.wholeText() else i.attr("value"), list, i.hasAttr("required"), max = i.attr("maxlength").toIntOrNull() ?: 0,
                        ph = if (label.isBlank()) "" else i.attr("placeholder"), unit = i.parent()?.selectFirst("> .cur")?.text()?.trim().orEmpty(), gps = name == "address" && i.closest("[data-gps]") != null)
                }
            }
        }
        val subs = f.select("button, input[type=submit]").only { it.attr("type").lowercase() !in setOf("button", "reset") }
            .map { Submit(it.attr("name"), it.attr("value"), strip(it.text().ifBlank { it.attr("value") }), it.hasClass("red") || it.hasClass("danger")) }
        return FormSpec(f.attr("action"), f.attr("method").equals("post", true), hidden, fields, subs, f.attr("data-confirm").ifEmpty { null })
    }

    // ---------------- صفحة الإعلان ----------------
    fun ad(d: Document): AdFull? {
        val m = main(d); val head = m.selectFirst(".ad-head") ?: m
        val h1 = head.selectFirst("h1") ?: return null
        val report = m.select("form").firstOrNull { f -> f.selectFirst("[name=reason]") != null }?.let { form(it) }
        val fav = m.select("form").firstOrNull { it.attr("action").contains("p=fav") && it.selectFirst("[name=ad]") != null }
        val chat = m.select("a[href]").firstOrNull { page(it.attr("href")) == "chat" }?.attr("href")
        val id = chat?.let { param(it, "ad")?.toIntOrNull() } ?: digitsRx.find(head.text().substringAfterLast("#", ""))?.value?.toIntOrNull() ?: 0
        val dl = m.selectFirst("dl")
        val boxes = m.select(".box")
        fun box(vararg t: String) = boxes.firstOrNull { b -> b.selectFirst(".sec-title")?.text()?.let { s -> t.any { s.contains(it) } } == true }
        val desc = box("الوصف", "Açıklama")?.let { b -> val c = b.clone(); c.select(".sec-title").remove(); lines(c) } ?: ""
        val near = m.select("a[href*='p=near']").firstOrNull { param(it.attr("href"), "lat") != null }?.attr("href")
        val sellerA = m.select("a[href]").firstOrNull { page(it.attr("href")) in setOf("seller", "store") }
        val sBox = sellerA?.closest(".box, .seller, .row, .user-card") ?: sellerA?.parent()
        val sLines = sBox?.let { b -> val c = b.clone(); c.select("a, .av").remove(); lines(c).lines().filter { it.isNotBlank() } } ?: emptyList()
        return AdFull(id, strip(h1.ownText().ifBlank { h1.text() }), head.selectFirst(".pr")?.text().orEmpty(),
            head.select(".meta > *").map { s -> (s.select("img").eachAttr("alt").filter { it.isNotBlank() && !s.text().contains(it) } + s.text()).joinToString(" ").trim() }.filter { it.isNotEmpty() },
            m.select(".gallery img").mapNotNull { imgOf(it) }.distinct(),
            dl?.select("dt")?.map { it.text() to (it.nextElementSibling()?.text() ?: "") } ?: emptyList(),
            m.select(".feat-list").map { f -> f.selectFirst("b")?.text().orEmpty() to f.select("span").map { it.text().removePrefix("✓").trim() } },
            desc, m.select(".crumbs a[href]").map { Link(it.attr("href"), it.text()) },
            sLines.firstOrNull().orEmpty(), sLines.drop(1).joinToString(" · "), sellerA?.attr("href"),
            m.selectFirst("a[href^='tel:']")?.attr("href"), m.selectFirst("a[href*='wa.me'], a[href*='whatsapp']")?.attr("href"), chat,
            near?.let { param(it, "lat")?.toDoubleOrNull() }, near?.let { param(it, "lng")?.toDoubleOrNull() },
            box("الموقع", "Konum")?.let { b -> b.select("p").firstOrNull { p -> p.selectFirst("a") == null }?.text() }.orEmpty(),
            fav?.let { form(it) }, fav?.selectFirst("button")?.hasClass("gold") == true, report,
            m.select(".cards").lastOrNull()?.let { cards(it) } ?: emptyList(),
            m.selectFirst(".alert:not(.err):not(.ok)")?.takeIf { it.closest(".box") == null && !it.text().contains("🛡") }?.text().orEmpty())
    }

    // ---------------- المحادثات ----------------
    fun convos(d: Document): List<Convo> = main(d).select("a[href]").only { page(it.attr("href")) == "chat" && param(it.attr("href"), "id") != null }.map { a ->
        val sm = a.select(".small").only { it.closest(".r") == null }
        Convo(a.attr("href"), a.selectFirst("b")?.text().orEmpty(), sm.getOrNull(0)?.text().orEmpty(), sm.getOrNull(1)?.text().orEmpty(),
            a.selectFirst(".r .muted")?.text().orEmpty(), a.selectFirst(".pill")?.text()?.toIntOrNull() ?: 0, imgOf(a.selectFirst("img")))
    }
    fun bubbles(d: Document): List<Bubble> = main(d).select(".thread .bubble").map { b ->
        val t = b.selectFirst("small")?.text().orEmpty(); val c = b.clone(); c.select("small").remove()
        Bubble(lines(c), t, b.hasClass("me"))
    }

    fun myAds(d: Document): List<MyAd> = main(d).select("a.chat-ad[href], .box > a[href]").toList().filter { page(it.attr("href")) == "ad" }.map { a ->
        val m = a.selectFirst(".muted")?.text().orEmpty().split("·").map { it.trim() }; val pill = a.selectFirst(".pill")
        MyAd(a.attr("href"), a.selectFirst("b")?.text().orEmpty(), m.firstOrNull().orEmpty(), m.getOrNull(1)?.filter { it.isDigit() }?.toIntOrNull() ?: 0, pill?.text().orEmpty(), pill?.hasClass("ok") == true, imgOf(a.selectFirst("img")))
    }.distinctBy { it.url }
    /** صفحة إعلان حُذف من الموقع */
    fun dead(d: Document, code: Int = 200): Boolean { val m = main(d); val head = m.selectFirst(".ad-head")
        return if (head == null) code == 404 || code == 410 || m.text().let { it.contains("الإعلان غير موجود") || it.contains("تم حذفه") } else m.select(".pill").any { it.text().trim().let { t -> t == "محذوف" || t == "Silindi" } } }
    private val ipRx = Regex("(?<![\\d.])(?:\\d{1,3}\\.){3}\\d{1,3}(?![\\d.])|(?<![\\w:])(?:[0-9a-fA-F]{1,4}:){3,7}[0-9a-fA-F:]*[0-9a-fA-F](?![\\w:])")
    /** عناوين الإنترنت لا تظهر للعضو العادي */
    fun noIp(d: Document): Document = d.clone().also { c -> org.jsoup.select.NodeTraversor.traverse({ n, _ -> if (n is TextNode && ipRx.containsMatchIn(n.wholeText)) n.text(ipRx.replace(n.wholeText, "").replace(Regex("(\\s*·\\s*)+$"), "").replace(Regex("^\\s*·\\s*"), "").replace(Regex("·\\s*·"), "·")) }, c) }
    fun flat(l: List<Block>): List<Block> = l.flatMap { if (it is Block.Box) flat(it.blocks) else listOf(it) }

    // ---------------- المنشورات ----------------
    fun post(a: Element): PostItem? {
        val id = (a.attr("data-post").ifEmpty { a.selectFirst("[data-like]")?.attr("data-like") ?: "" }).toIntOrNull() ?: return null
        val link = a.selectFirst("a.post-link")
        return PostItem(id, a.selectFirst(".post-date")?.text().orEmpty(), a.selectFirst(".post-body")?.let { lines(it) }.orEmpty(),
            imgOf(a.select("img").firstOrNull { it.closest(".post-b") == null }), a.selectFirst("[data-like-n]")?.text()?.toIntOrNull() ?: 0,
            a.selectFirst("[data-cm-n]")?.text()?.toIntOrNull() ?: 0, a.selectFirst("[data-like].on, .ps-like.on") != null, link?.attr("href"), link?.text().orEmpty())
    }
    fun comments(e: Element): List<Comment> = e.select(".cm").map {
        Comment(it.selectFirst(".cm-top b")?.text()?.removePrefix("✔")?.trim().orEmpty(), it.selectFirst("time")?.text().orEmpty(),
            it.selectFirst(".cm-txt")?.let { x -> lines(x) }.orEmpty(), it.hasClass("site"), it.hasClass("reply"))
    }

    // ---------------- أي صفحة أخرى: تتحول إلى عناصر أصلية ----------------
    private val INLINE = setOf("b", "strong", "i", "em", "span", "small", "br", "u", "code", "time", "bdi", "mark", "sup", "sub", "font")
    private fun textOnly(e: Element): Boolean = e.children().all { isFlag(it) || it.tagName() in INLINE && textOnly(it) }

    fun blocks(root: Element): List<Block> { val o = ArrayList<Block>(); walk(root, o); return merge(o) }
    private fun merge(l: List<Block>): List<Block> {
        val o = ArrayList<Block>()
        for (b in l) {
            val p = o.lastOrNull()
            if (b is Block.Cards && p is Block.Cards) o[o.size - 1] = Block.Cards((p.cards + b.cards).distinctBy { it.id }) else if (b is Block.Specs && p is Block.Specs) o[o.size - 1] = Block.Specs(p.rows + b.rows) else o += b
        }
        return o
    }
    private fun row(a: Element): Block.Row {
        val badge = a.select(".pill").joinToString(" ") { it.text() }
        val em = a.selectFirst(".em")?.text().orEmpty()
        val c = a.clone(); c.select(".pill, .em, .chev, svg").remove()
        c.select("[style*=block]").forEach { it.before(TextNode("\n")) }
        val ls = lines(c).lines().map { it.trim(' ', '‹', '›') }.filter { it.isNotBlank() }
        return Block.Row(a.attr("href"), ls.ifEmpty { listOf(a.attr("title").ifBlank { a.select("img").attr("alt") }) }, badge, imgOf(a.selectFirst("img")), em)
    }
    /** من كان اسمه بريداً نعرض ما قبل @ */
    fun person(s: String) = MAIL.replace(s) { it.value.substringBefore('@') }
    private val MAIL = Regex("[\\w.+%-]+@[\\w-]+(?:\\.[\\w-]+)+")
    /** البريد لا يظهر في أي بطاقة عضو، حتى لو وضعه الموقع فيها */
    fun noMail(s: String) = if ('@' in s) s.replace(MAIL, "").trim(' ', '·', '-', '\n', '|') else s
    /** بطاقة العضو: صورة مصغرة واسم وجدول مرتب */
    private fun member(n: Element, out: MutableList<Block>) {
        val nm = n.selectFirst(".pc-name")!!; val ok = nm.text().contains("✔")
        val rows = n.select(".pi-v").mapNotNull { v -> val l = v.previousElementSibling()?.text().orEmpty()
            noMail(v.text().trim()).takeIf { it.isNotEmpty() && l.isNotBlank() }?.let { MRow(l, it, v.selectFirst("img")?.attr("src")) } }
        val c = n.clone(); c.select(".pc-name, img, svg, form, a, button, .av").remove(); c.select(".pi-v").forEach { v -> v.previousElementSibling()?.remove(); v.remove() }
        val bio = n.selectFirst(".pc-bio")?.text()?.trim().orEmpty(); c.select(".pc-bio, .pc-stars").remove()
        val role = n.selectFirst(".pc-role")?.text()?.substringBefore("·")?.trim()?.ifBlank { null } ?: lines(c).lines().map { it.trim() }.firstOrNull { l -> l.length > 1 && l.any { it.isLetter() } }.orEmpty()
        out += Block.Member(person(nm.text().replace("✔", "").trim()), noMail(role), n.select("img").firstOrNull { !isFlag(it) }?.let { imgOf(it) }, rows + (if (bio.isBlank()) emptyList() else listOf(MRow(L("نبذة"), noMail(bio).ifBlank { "—" }, null))), ok)
        n.select("a.btn[href]").forEach { out += Block.Btn(it.attr("href"), it.text()) }
        n.select("form").forEach { form(it).let { f -> if (f.fields.isNotEmpty() || f.submits.any { s -> s.label.any { c2 -> c2.isLetter() } }) out += Block.Form(f) } }
    }
    private fun walk(e: Element, out: MutableList<Block>) {
        val buf = StringBuilder()
        fun flush() { strip(buf.toString()).trim('·', '|', ' ', '◆', '‹', '→').let { if (it.length > 1) out += Block.Txt(it, true) }; buf.clear() }
        for (n: Node in e.childNodes()) {
            if (n is TextNode) { buf.append(n.text()).append(' '); continue }
            if (n !is Element) continue
            val t = n.tagName(); val cls = n.classNames()
            if (t in setOf("script", "style", "svg", "template", "datalist", "iframe", "canvas", "hr", "noscript") || n.hasAttr("hidden") || "crumbs" in cls || "leaflet-container" in cls) continue
            if (t == "br") { buf.append(' '); continue }
            if (t in INLINE && textOnly(n) && "sec-title" !in cls && "alert" !in cls) { buf.append(n.text()).append(' '); continue }
            flush()
            if (n.selectFirst(".pc-name") != null && n.selectFirst(".pi-v") != null && n.children().none { it.selectFirst(".pc-name") != null && it.selectFirst(".pi-v") != null }) { member(n, out); continue }
            when {
                "alert" in cls -> { val c = n.clone(); c.select("a").remove(); out += Block.Alert(lines(c), if ("err" in cls) "err" else if ("ok" in cls) "ok" else "info"); n.select("a[href]").forEach { out += Block.Btn(it.attr("href"), it.text()) } }
                t in setOf("h1", "h2", "h3", "h4") || "sec-title" in cls || "page-title" in cls -> {
                    val a = n.selectFirst("a[href]"); val own = strip(if (a != null) n.text().replace(a.text(), "") else n.text()).trim('◆', ' ', '→')
                    if (own.isNotEmpty()) out += Block.Head(own, a?.takeIf { it.text().length > 1 }?.let { Link(it.attr("href"), it.text()) })
                }
                "empty" in cls -> { val c = n.clone(); c.select("a, .em").remove(); out += Block.Empty(c.text()); n.select("a[href]").forEach { out += Block.Btn(it.attr("href"), it.text().trim('＋', ' ')) } }
                t == "form" -> form(n).let { if (it.fields.isNotEmpty() || it.submits.any { s -> s.label.isNotBlank() }) out += Block.Form(it) }
                n.hasAttr("data-post") || t == "article" -> post(n)?.let { out += Block.Post(it) } ?: walk(n, out)
                "chips" in cls || "tabs" in cls -> out += Block.Chips(n.select("a[href]").map { Link(it.attr("href"), it.text(), it.hasClass("on") || it.hasClass("active")) })
                "user-card" in cls -> { val c = n.clone(); c.select("form, .av, a.btn").remove(); val ls = lines(c).lines().filter { it.isNotBlank() }
                    out += Block.User(person(ls.firstOrNull().orEmpty()), noMail(ls.drop(1).joinToString("\n")), imgOf(n.selectFirst(".av img"))); n.select("form").forEach { out += Block.Form(form(it)) } }
                t == "dl" -> out += Block.Specs(n.select("dt").map { it.text() to (it.nextElementSibling()?.text() ?: "") })
                t == "table" -> out += Block.Specs(n.select("tr").map { r -> val c = r.select("th,td").map { it.text() }; (c.firstOrNull() ?: "") to c.drop(1).joinToString(" · ") })
                t == "a" -> {
                    val h = n.attr("href"); if (h.isBlank() || page(h) == "google" || h.startsWith("#") || h.startsWith("javascript")) continue
                    val c = if (n.selectFirst(".ct") != null || "card" in cls) card(n) else null
                    when { c != null -> out += Block.Cards(listOf(c)); "btn" in cls -> out += Block.Btn(h, strip(n.text())); strip(n.text()).length < 2 && n.selectFirst("img") == null -> {}; else -> out += row(n) }
                }
                isFlag(n) -> {}
                t == "img" -> imgOf(n)?.let { out += Block.Img(it, isSmall(n)) }
                t == "button" -> {}
                t in setOf("p", "li", "blockquote", "pre") -> { val c = n.clone(); val ls = n.select("a[href]"); lines(c).let { if (it.isNotBlank()) out += Block.Txt((if (t == "li") "• " else "") + it, "muted" in cls) }; ls.forEach { out += Block.Btn(it.attr("href"), it.text()) } }
                "box" in cls || "deal" in cls -> { val o = ArrayList<Block>(); walk(n, o); if (o.isNotEmpty()) out += Block.Box(merge(o)) }
                n.children().size == 2 && n.ownText().isBlank() && textOnly(n) && n.children().all { it.text().isNotBlank() && it.tagName() != "br" } && n.child(0).text().length < 40 -> { val a = n.child(0).text(); val b = n.child(1).text()
                    out += Block.Specs(listOf(if (a.any { it.isLetter() }) a to b else b to a)) }
                textOnly(n) -> lines(n).let { if (it.length > 1) out += Block.Txt(it, "muted" in cls || "hint" in cls) }
                else -> walk(n, out)
            }
        }
        flush()
    }
}
