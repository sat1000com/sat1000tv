package site.kazzaz.app

import org.jsoup.Connection
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.Assert.*
import org.junit.Test

class SiteTest {
    private val b = "http://127.0.0.1:8080/index.php"; private val ck = HashMap<String, String>()
    private fun c(q: String): Connection = Jsoup.connect("$b$q").cookies(ck)
    private fun get(q: String): Document { val r = c(q).execute(); ck.putAll(r.cookies()); return r.parse() }
    private fun login() { get("?p=login"); val r = c("?p=login").data("_csrf", "tok", "email", "a@b.c", "password", "test1234").method(Connection.Method.POST).execute(); ck.putAll(r.cookies()) }
    private val ix by lazy { Smart.index(Parse.main(get("?p=search")).select("form").map { Parse.form(it) }.first { it.fields.any { f -> f.name == "cat" } }) }

    @Test fun home() { val d = get("")
        assertEquals(listOf("تركيا", "سوريا"), Parse.countries(d).map { it.name }); assertEquals("81 ولاية · 7 إعلان", Parse.countries(d)[0].sub)
        assertEquals("مركبات", Parse.categories(d)[0].name); assertEquals("37 إعلان", Parse.categories(d)[0].sub); assertEquals("🚗", Parse.categories(d)[0].emoji)
        val s = Parse.sections(d); assertEquals(1, s.size); assertEquals("أحدث الإعلانات", s[0].title); val a = s[0].cards
        assertEquals(5, a.size); assertEquals("هيونداي توسان 2019 فل كامل", a[0].title); assertEquals("920,000 ₺", a[0].price); assertEquals("تركيا بورصة", a[0].city); assertEquals("2026-11-07", a[0].date); assertEquals("img/3.svg", a[0].img); assertNull(a[4].img)
        assertEquals(false, Parse.loggedIn(d)); assertEquals("🌍 كل الدول", Parse.country(d)) }
    @Test fun ad() { val a = Parse.ad(get("?p=ad&id=3"))!!
        assertEquals("هيونداي توسان 2019 فل كامل", a.title); assertEquals(2, a.images.size); assertEquals("سنة الصنع" to "2019", a.specs[0]); assertEquals(listOf("فتحة سقف", "كاميرا خلفية"), a.feats[0].second)
        assertTrue(a.desc, a.desc.startsWith("السيارة بحالة ممتازة وفحص كامل.\nالسعر")); assertEquals("زكريا", a.seller); assertTrue(a.sellerInfo.contains("1 إعلان")); assertEquals("tel:+905551112233", a.tel); assertNotNull(a.wa); assertEquals(40.21, a.lat!!, .001)
        assertEquals("نيلوفر — بورصة", a.place); assertEquals(3, a.similar.size); assertNotNull(a.report); assertNull(a.favForm); assertEquals("هيونداي", a.trail.last().label)
        assertEquals(-1, Smart.priceHint(a.price, a.similar.map { it.price })!!.second) }
    @Test fun geo() { assertEquals("SY", Geo.parse(Jsoup.connect("http://127.0.0.1:8080/cdn-cgi/trace").ignoreContentType(true).execute().body())); assertNull(Geo.parse("loc=XX")); assertNull(Geo.parse("<html>404"))
        assertEquals("syria", Geo.byName("سوريا")!!.slug); assertEquals("turkey", Geo.byName("Türkiye")!!.slug); assertNull(Geo.byName("كل الدول")); assertEquals(Parse.COUNTRY, Geo.ALL.map { it.slug }.toSet()) }
    @Test fun manager() { login(); val p = Page("x", Parse.html(get("?p=seller&id=9").outerHtml(), "http://x/")); val f = Parse.flat(Parse.blocks(Parse.main(p.doc))).filterIsInstance<Block.Form>().map { it.form }
        val rate = f.single { isRate(it) }; assertEquals(setOf("1", "2", "3", "4", "5"), rate.submits.map { it.value }.toSet()); assertEquals("9", rate.hidden.first { it.first == "seller" }.second); assertFalse(f.filter { it !== rate }.any { isRate(it) })
        assertEquals(5, myRate("تقييمك: 5 من 5 — اضغط لتغييره")); assertEquals(3, myRate("Puanınız: 3/5")); assertEquals(0, myRate("قيّم تعاملك مع هذا العضو"))
        val h = Jsoup.parse("<main><table><tr><td><a href='admin.php?s=users&edit=13'><b>سامر</b></a></td><td><a href='admin.php?s=users&edit=13'>تعديل</a></td></tr><tr><td><a href='admin.php?s=users&edit=new'>جديد</a></td></tr></table></main>"); assertEquals(listOf("13" to "سامر"), Manage.members(h))
        assertTrue(Manage.denied(Page("x", Jsoup.parse("<main><form><input name=email><input type=password name=password></form></main>")))); assertFalse(Manage.denied(Page("x", h))) }
    @Test fun mosaicOrder() { val t = { n: String, c: Int -> Tile(n, "$c ilan", null, "", "u") }
        assertEquals(listOf("عقارات", "موبايلات", "مركبات"), mosaic(listOf(t("مركبات", 2), t("عقارات", 9), t("موبايلات", 0))).map { x -> x.name })
        assertEquals("موبايلات", mosaic(listOf(t("مركبات", 0), t("موبايلات", 0)))[0].name); assertTrue(mosaic(emptyList()).isEmpty()) }
    @Test fun badges() { assertEquals(15, adCount("15 إعلان")); assertEquals(1240, adCount("1,240 ilan")); assertEquals(0, adCount("0 إعلان")); assertEquals(0, adCount(""))
        val l = listOf(3, 9, 12, 12).map { AdCard(it, "", "", "", "", "", null) }; assertEquals(2, IconBadge.fresh(l, 5)); assertEquals(0, IconBadge.fresh(l, 0)); assertEquals(0, IconBadge.fresh(l, 12))
        val a = Net.stampAt(1600, 1200, 408, 171); assertEquals(324f, a[2], .5f); assertEquals(36f, a[0], .5f); assertTrue(a[1] + a[3] < 1200f) }
    @Test fun splitCard() { val b = Parse.flat(Parse.blocks(Parse.main(Parse.html(get("?p=seller&id=9").outerHtml(), "http://x/")))); val m = b.filterIsInstance<Block.Member>().single(); assertEquals("زكريا", m.name); assertEquals("عضو", m.role); assertEquals("128", m.rows[0].value); assertTrue(m.rows.any { it.value == "بيع وشراء منذ عشر سنوات" }); assertEquals("img/9.svg", m.img) }
    @Test fun panel() { assertTrue(Net.panel("admin.php")); assertTrue(Net.panel("admin.php?s=ads")); assertFalse(Net.panel("https://evil.com/admin.php")); assertFalse(Net.panel("index.php?p=ad&id=1")); assertFalse(Net.panel("room/admin.php")); assertFalse(Net.own("https://evil.com/")); assertFalse(Net.own("javascript:alert(1)//")  && Net.panel("javascript:alert(1)//")) }
    @Test fun openToAll() { val n = landCounts(get("?p=country")); assertEquals(mapOf("TR" to 3, "SY" to 4, "DE" to 0, "AE" to 1, "" to 8), n)
        val tr = Geo.byName("تركيا"); assertEquals(listOf("SY", "TR", "AE"), landOrder(n, tr).take(3).map { it.iso }); assertEquals("TR", landOrder(emptyMap(), tr)[0].iso); assertEquals("KW", landOrder(n, Geo.byName("الكويت"))[3].iso)
        assertEquals("index.php?site=all", Geo.link(null)); assertEquals("index.php?p=syria", Geo.link(Geo.byName("سوريا"))); assertEquals("SY", Geo.ofLink("https://kazzaz.site/index.php?p=syria")!!.iso); assertNull(Geo.ofLink("index.php?site=all"))
        val o = SearchOpt(); o.land = Geo.byName("سوريا"); assertTrue(o.any); assertEquals("sy", o.over(null).country!!.first); o.city = "حلب"; assertNull(o.over(null).country) }
    @Test fun cityMoney() { val o = listOf(Opt("", "—"), Opt("بورصة", "بورصة", group = "تركيا", cur = "₺", dial = "90"), Opt("حلب", "حلب", group = "سوريا", cur = "$", dial = "963")); val c = Field("city", "city", "select", "", "", "", o)
        val p = Field("price", "price", "number", "السعر", "", "", unit = "₺"); val h = Field("phone", "phone", "text", "الهاتف", "الرمز +90 — اختياري", "")
        assertEquals("$", byCity(p, listOf(c, p), "حلب").unit); assertEquals("₺", byCity(p, listOf(c, p), "بورصة").unit); assertEquals("", byCity(p, listOf(c, p), "").unit); assertEquals("الرمز +963 — اختياري", byCity(h, listOf(c, h), "حلب").hint); assertEquals("الرمز — اختياري", byCity(h, listOf(c, h), null).hint)
        val one = c.copy(options = o.take(2)); assertEquals("₺", byCity(p, listOf(one, p), "").unit) }
    @Test fun gluedText() { assertEquals("Android · Chrome 2026-12-27 09:30 · 1.1.1.1", Parse.lines(Jsoup.parse("<div>Android · Chrome<small>2026-12-27 09:30 · 1.1.1.1</small></div>").selectFirst("div")!!)) }
    @Test fun deadAd() { val r = Jsoup.connect("http://127.0.0.1:8080/index.php?p=ad&id=999").ignoreHttpErrors(true).execute(); assertEquals(404, r.statusCode()); assertTrue(Parse.dead(r.parse())); assertFalse(Parse.dead(get("?p=ad&id=3"))) }
    @Test fun privacyAndPlace() { fun t(h: String) = Parse.noIp(Jsoup.parse(h)).body().text().trim()
        assertEquals("Chrome 2026-12-27 09:30", t("<p>Chrome 2026-12-27 09:30 · 1.2.3.4</p>")); assertEquals("Chrome", t("<p>Chrome <small>2a02:4e0:2d1:a::5</small></p>")); assertEquals("09:30:15 الإصدار 2.9.1", t("<p>09:30:15 الإصدار 2.9.1</p>"))
        assertEquals("TR", Geo.clash("سوريا", "أنقرة")!!.iso); assertNull(Geo.clash("سوريا", "دمشق")); assertNull(Geo.clash("تركيا", "مدينة غير معروفة")) }
    @Test fun updateInfo() { val h = "a".repeat(64); val b = BuildConfig.UPDATE_URL.substringBeforeLast("/")
        assertEquals(40, Updater.parse("""{"code":40,"name":"4","url":"$b/x.apk","sha256":"$h"}""")!!.code); assertNull(Updater.parse("""{"code":40,"name":"4","url":"https://evil.example/x.apk","sha256":"$h"}""")); assertNull(Updater.parse("<html>")) }
    @Test fun turkish() { assertEquals("vasita", Smart.norm("Vasıta")); assertEquals("is ilanlari", Smart.norm("İş İlanları")); assertEquals("TR", Geo.byName("Türkiye")!!.iso); assertEquals("SA", Geo.byName("S. Arabistan")!!.iso); assertEquals("SY", Geo.startOf("Suriye Halep")!!.iso); assertNull(Geo.startOf("Halep"))
        assertEquals("tr", Lang.resolve("auto", "tr")); assertEquals("ar", Lang.resolve("auto", "de")); assertEquals("ar", Lang.resolve("ar", "tr")); assertEquals("en", Lang.resolve("auto", "en")); assertEquals("ar", Lang.resolve("en", "en", false)); assertTrue(TR.values.none { v -> v.any { it in '\u0621'..'\u064A' } }); TR.forEach { (k, v) -> assertEquals(k, k.split("%s").size, v.split("%s").size) }
        val ix = SmartIndex(listOf(CatNode("1", "Vasıta", 0, listOf("Vasıta")), CatNode("3", "Hyundai", 2, listOf("Vasıta", "Kore Otomobilleri", "Hyundai")), CatNode("56", "Emlak", 0, listOf("Emlak")), CatNode("58", "Daire", 2, listOf("Emlak", "Satılık", "Daire")), CatNode("63", "Daire", 2, listOf("Emlak", "Kiralık", "Daire"))), listOf("إسطنبول", "مرسين"), emptyList(), emptyMap(), listOf("cheap" to "En ucuz"), mapOf("إسطنبول" to "İstanbul", "مرسين" to "Mersin"))
        Smart.understand("İstanbul'da 20 binden az kiralık daire", ix).let { assertEquals("63", it.cat!!.id); assertEquals("إسطنبول", it.city); assertEquals(20000L, it.max); assertEquals("", it.q) }
        Smart.understand("500 bin ile 1 milyon arası Hyundai araba", ix).let { assertEquals("3", it.cat!!.id); assertEquals(500000L, it.min); assertEquals(1000000L, it.max) }
        Smart.understand("Mersin'de en ucuz çamaşır", ix).let { assertEquals("cheap", it.sort!!.first); assertEquals("çamaşır", it.q) } }
    /** كل نص في الشاشات له ترجمة تركية */
    @Test fun english() { En.load(java.io.File("src/main/assets/en.json").readText()); TR.keys.forEach { k -> val v = En.source[k]; assertNotNull("en: " + k, v); assertEquals(k, k.split("%s").size, v!!.split("%s").size); assertTrue(k, v.none { it in '\u0621'..'\u064A' }) }
        listOf("Suriye Humus" to "Syria Homs", "Humus, Suriye" to "Homs, Syria", "2 saat önce" to "2 h ago", "1 gün önce" to "1 day ago", "102 ilan" to "102 ads", "— — Diğer Model" to "— — Other model", "2026-11 tarihinden beri üye · 199 ilan" to "Member since 2026-11 · 199 ads", "📂 Vasıta › Kore Otomobilleri" to "📂 Vehicles › Korean Cars", "5 üzerinden 5 (1 oy)" to "5 out of 5 (1 vote)", "كيا ريو موديل 2011 للبيع" to "كيا ريو موديل 2011 للبيع", "Satılık: temiz daire" to "Satılık: temiz daire", "Yakıt" to "Fuel").forEach { (a, b) -> assertEquals(b, En.t(a)) }
        assertTrue(En.change("""{"ok":true,"on":1,"w":{"Yakıt":"Petrol"}}""")); assertEquals("Petrol", En.t("Yakıt")); En.change("""{"ok":true,"on":1,"w":{}}"""); assertEquals("Fuel", En.t("Yakıt")) }
    @Test fun allTranslated() { java.io.File("src/main/java/site/kazzaz/app").listFiles()!!.filter { it.name != "Lang.kt" }.forEach { f -> Regex("(?<![A-Za-z])L\\(\"((?:[^\"\\\\]|\\\\.)*)\"\\)").findAll(f.readText()).forEach { m -> val k = m.groupValues[1].replace("\\n", "\n").replace("\\\"", "\"").replace("\\\$", "\$"); assertTrue(f.name + ": " + k, k in TR) } } }
    @Test fun cardExtras() { val c = Parse.cards(Parse.main(get("?p=search&cat=1"))); assertTrue(c.any { it.nego }); assertTrue(c.none { it.price.contains("تفاوض") })
        Extra.parse("""{"3":{"v":120,"a":4.8,"n":7,"ok":true}}""")!![3]!!.let { assertEquals(120, it.views); assertEquals(7, it.n); assertTrue(it.ok) }; assertTrue(Extra.parse("{}")!!.isEmpty()); assertNull(Extra.parse("<html>")) }
    @Test fun searchOptions() { assertEquals(0, Parse.hours("الآن")); assertEquals(0, Parse.hours("قبل 22 دقيقة")); assertEquals(5, Parse.hours("قبل 5 ساعة")); assertEquals(24, Parse.hours("قبل 1 يوم")); assertEquals(48, Parse.hours("قبل 2 يوم")); assertEquals(4, Parse.hours("4 saat önce")); assertEquals(0, Parse.hours("22 dk önce")); assertEquals(24, Parse.hours("1 gün önce")); assertEquals(Int.MAX_VALUE, Parse.hours("2026-11-07")); assertNull(Parse.hours("")); assertNull(Parse.hours("حلب"))
        val c = Parse.cards(Parse.main(get("?p=search"))); assertEquals(setOf(4, 6, 7), fresh(c, 24).map { it.id }.toSet()); assertEquals(setOf(4, 5, 6, 7), fresh(c, 48).map { it.id }.toSet()); assertEquals("سوريا حلب", c.first { it.id == 4 }.city); assertFalse(past(c, 24)); assertTrue(past(c.filter { it.id == 3 }, 24))
        assertEquals("index.php?p=search&min=5", without("index.php?p=search&city=x&min=5", "city")); assertEquals("index.php?p=search", without("index.php?p=search&hrs=24", "hrs"))
        val o = SearchOpt(); assertFalse(o.any); o.city = "حلب"; o.min = "900"; o.max = "100"; o.sort = Smart.sortKey(ix, "low")!!; val x = o.over(Smart.understand("هيونداي في دبي", ix)); assertEquals("حلب", x.city); assertEquals(100L, x.min); assertEquals(900L, x.max); assertEquals("cheap", x.sort!!.first); assertEquals("3", x.cat!!.id)
        assertEquals("exp", Smart.sortKey(ix, "high")); assertEquals("views", Smart.sortKey(ix, "pop")); assertNull(Smart.sortKey(null, "low")); assertEquals("views", Smart.sortKey(null, "pop"))
        assertEquals(listOf(6, 4), Parse.cards(Parse.main(get("?p=search&max=60000&sort=cheap"))).map { it.id }.filter { it != 2 }) }
    @Test fun regions() { val r = Parse.regions(get("?p=region&c=sy")); assertEquals(9, r.size); assertEquals(Region("حلب", "حلب", 12), r[0]); assertEquals("دمشق", r[1].name) }
    @Test fun seller() { fun m(id: Int) = Parse.flat(Parse.blocks(Parse.main(Parse.html(get("?p=seller&id=$id").outerHtml(), "http://x/")))).filterIsInstance<Block.Member>().first()
        assertEquals("زكريا", m(9).name); assertTrue(m(9).verified); assertEquals(true, online(m(9))); assertEquals(false, online(m(8))); assertNull(online(null)); assertNull(online(m(9).copy(rows = emptyList()))); assertEquals(true, online(m(9).copy(rows = listOf(MRow("Durum", "● Şu an çevrimiçi", null)))))
        val s = Sales.parse("""{"sold":3,"items":[{"id":31,"t":"هاتف","p":"55,000 ₺","c":"حلب","cc":"sy","i":"img/31.svg"}]}""")!!; assertEquals(3, s.total); assertEquals("سوريا حلب", s.items[0].city); assertNull(Sales.parse("{}")); assertNull(Sales.parse("<html>")) }
    @Test fun pager() { assertEquals("index.php?page=2&p=search", Parse.nextPage(get("?p=search"))) }
    @Test fun catsList() { val k = Parse.subs(get("?p=cats&id=2"), "2"); assertEquals(listOf("هيونداي", "كيا"), k.map { it.name }); assertEquals("index.php?p=search&cat=4", k[1].url); val l = Parse.subs(get("?p=cats&id=1"), "1"); assertEquals(1, l.size); assertEquals("سيارات كورية", l[0].name); assertEquals("2", l[0].sub) }
    @Test fun member() { login(); val d = get(""); assertEquals(true, Parse.loggedIn(d)); assertEquals(2, Parse.unread(d))
        val m = Parse.convos(get("?p=messages")); assertEquals("زكريا", m[0].name); assertEquals("هيونداي توسان 2019", m[0].ad); assertEquals("أهلاً، نعم ما زالت موجودة", m[0].last); assertEquals(2, m[0].unread)
        val c = Parse.bubbles(get("?p=chat&id=1")); assertTrue(c[0].mine); assertFalse(c[1].mine); assertTrue(Smart.scam(c[1].text)); assertFalse(Smart.scam(c[0].text))
        val f = Parse.form(Parse.main(get("?p=post&cat=5")).selectFirst("form")!!); assertEquals(listOf("القسم", "القسم الفرعي (مركبات)", "القسم الفرعي (سيارات كورية)"), f.fields.take(3).map { it.label }); assertEquals("3", f.fields[2].value); assertEquals("هيونداي توسان", Wizard.title(FormState(f))); assertNotNull(Wizard.form(Parse.blocks(Parse.main(get("?p=post&cat=5"))))); assertEquals("attr[km]", f.fields.first { Wizard.km(it) }.name); f.fields.first { it.name == "price" }.let { assertEquals("₺", it.unit); assertEquals("مثال: 650000", it.ph); assertTrue(it.required) }; assertTrue(f.fields.first { it.name == "address" }.gps); assertTrue(f.hidden.any { it.first == "lat" })
        assertTrue(f.hidden.contains("category_id" to "5")); assertEquals("الكماليات", f.fields.first { it.name == "attr[opt][]" }.label); assertEquals(8, f.fields.first { it.type == "file" }.max)
        val b = Parse.blocks(Parse.main(Parse.html(get("?p=account").outerHtml(), "http://x/"))); val u = b[0] as Block.Member; assertEquals("أبو محمد", u.name); assertEquals("المدير العام", u.role); assertEquals("img/9.svg", u.img)
        assertEquals(MRow("اسم الدخول", "test@test.com", null), u.rows[0]); assertEquals(MRow("رقم العضو", "1", null), u.rows[1]); assertEquals(MRow("البلد", "سوريا", "assets/flags/sy.png"), u.rows[3]); assertEquals(6, u.rows.size)
        assertEquals(listOf("الرصيد" to "5"), (b[1] as Block.Specs).rows); assertTrue(b.any { it is Block.Img && it.small }); assertTrue(b.any { it is Block.Row && it.lines == listOf("إعلاناتي") && it.badge == "2" && it.emoji == "📰" }); assertTrue(b.any { it is Block.Form && it.form.submits[0].danger })
        val my = Parse.myAds(get("?p=my-ads")); assertEquals(3, my.size); assertEquals(1240, my[0].views); assertEquals("920,000 ₺", my[0].price); assertTrue(my[0].live); assertEquals("بانتظار المراجعة", my[1].status) }
    @Test fun register() { val f = Parse.blocks(Parse.main(get("?p=register"))).let { it.first { x -> x is Block.Box } as Block.Box }.blocks.filterIsInstance<Block.Form>()[0].form
        assertTrue(f.hidden.contains("website" to "")); assertEquals(listOf("الاسم", "بلدك", "كلمة المرور"), f.fields.take(3).map { it.label }); assertEquals("check", f.fields[3].type); assertTrue(f.fields[3].label.startsWith("أوافق على")) }
    @Test fun feed() { val p = Parse.blocks(Parse.main(get("?p=feed"))).filterIsInstance<Block.Post>()[0].post; assertEquals(12, p.likes); assertEquals(4, p.comments); assertEquals("img/6.svg", p.img); assertTrue(p.body.contains("\n")) }
    @Test fun page() { val b = Parse.blocks(Parse.main(get("?p=page"))); assertEquals("من نحن", (b[0] as Block.Head).text); assertEquals("• انشر مجاناً", ((b[1] as Block.Box).blocks[1] as Block.Txt).text) }

    @Test fun smart() {
        fun u(s: String) = Smart.understand(s, ix)
        u("شقة للإيجار في إسطنبول أقل من 20 ألف").let { assertEquals("63", it.cat?.id); assertEquals("إسطنبول", it.city); assertEquals(20000L, it.max); assertEquals("", it.q) }
        u("بدي سيارة هيونداي من 500 ألف إلى مليون").let { assertEquals("3", it.cat?.id); assertEquals(500000L, it.min) }
        u("شقة للبيع باسطنبول بين 2 و 5 مليون").let { assertEquals("58", it.cat?.id); assertEquals(2000000L, it.min); assertEquals(5000000L, it.max); assertEquals("إسطنبول", it.city) }
        u("أرخص غسالة في مرسين").let { assertEquals("93", it.cat?.id); assertEquals("مرسين", it.city); assertEquals("cheap", it.sort?.first) }
        u("وظيفة في دبي").let { assertEquals("134", it.cat?.id); assertEquals("دبي", it.city) }
        u("آيفون 15 برو ماكس بغازي عنتاب").let { assertEquals("73", it.cat?.id); assertEquals("غازي عنتاب", it.city); assertEquals("15 برو ماكس", it.q) }
        u("iphone 15 pro max").let { assertEquals("74", it.cat?.id) }
        u("شقة بأنقرة ٣٠٠٠٠ ليرة او اقل من ٤٠٠٠٠").let { assertEquals("أنقرة", it.city); assertEquals(40000L, it.max) }
        u("طاولة خشب").let { assertNull(it.city); assertTrue(it.q.contains("خشب")) }
    }
    @Test fun draft() { val d = Smart.draft("هيونداي توسان 2019 فل كامل 🔥\nالسعر 920.000 ليرة\nالمكان بورصة\nللتواصل 0555 111 22 33", ix)
        assertEquals("920000", d.price); assertEquals("0555 111 22 33", d.phone); assertEquals("بورصة", d.city); assertEquals("5", d.cat?.id); assertTrue(d.title.startsWith("هيونداي توسان 2019")) }

    @Test fun postWizard() {
        fun sel(n: String, l: String, v: String, o: List<Opt>, r: String? = null) = Field(n, n, "select", l, "", v, o, reload = r)
        val city = sel("city", "المحافظة", "", listOf(Opt("", "— اختر —"), Opt("حلب", "حلب", group = "سوريا", cur = "$"), Opt("بورصة", "بورصة", group = "تركيا", cur = "₺")))
        val f = FormSpec("x", true, emptyList(), listOf(sel("c1", "القسم", "1", listOf(Opt("", "— اختر —"), Opt("1", "مركبات")), "u"), sel("c2", "ف", "2", listOf(Opt("1", "— اختر —"), Opt("2", "سيارات كورية")), "u"), sel("c3", "ف", "3", listOf(Opt("2", "—"), Opt("3", "هيونداي")), "u"), sel("c4", "ف", "5", listOf(Opt("3", "—"), Opt("5", "توسان")), "u"),
            Field("title", "title", "text", "عنوان الإعلان", "", "", required = true), Field("price", "price", "number", "السعر", "", "", unit = "₺"), city, Field("y", "attr[year]", "number", "سنة الصنع", "", ""), Field("k", "attr[km]", "number", "المسافة المقطوعة (كم)", "", ""), Field("description", "description", "textarea", "الوصف", "", "", required = true), Field("images[]", "images[]", "file", "الصور", "", "", max = 8)), emptyList(), null)
        assertEquals(f, Wizard.form(listOf(Block.Box(listOf(Block.Form(f)))))); assertEquals(4, Wizard.of(f, 1).size); assertEquals(listOf("city"), Wizard.of(f, 3).map { it.name }); assertEquals(listOf("images[]"), Wizard.of(f, 0).map { it.name })
        val st = FormState(f); assertEquals("هيونداي توسان", Wizard.title(st)); st.text["y"] = "2019"; st.text["k"] = "95000"; assertEquals("هيونداي توسان 2019", Wizard.title(st)); assertEquals(listOf("2019", "95,000 كم"), Wizard.specs(st))
        assertEquals("title", st.missing(Wizard.of(f, 2))?.name); st.text["price"] = Wizard.digits("٤٥,٠٠٠"); st.text["city"] = "حلب"; assertEquals("45,000 $", Wizard.money(st))
        val ix = SmartIndex(listOf(CatNode("1", "مركبات", 0, listOf("مركبات")), CatNode("3", "هيونداي", 2, listOf("مركبات", "سيارات كورية", "هيونداي")), CatNode("5", "توسان", 3, listOf("مركبات", "سيارات كورية", "هيونداي", "توسان")), CatNode("7", "سنتافي", 3, listOf("مركبات", "سيارات كورية", "هيونداي", "سنتافي")), CatNode("8", "iPhone 15 Pro Max", 3, listOf("موبايلات", "آيفون", "iPhone 15 Pro Max")), CatNode("9", "iPhone 15", 3, listOf("موبايلات", "آيفون", "iPhone 15"))), emptyList(), emptyList(), emptyMap(), emptyList())
        assertEquals(listOf("5"), Smart.find("توسان 2019", ix).map { it.id }); assertEquals("7", Smart.find("هيونداي سنتافيه", ix).first().id); assertEquals("9", Smart.find("iphone 15", ix).first().id); assertTrue(Smart.find("طائرة", ix).isEmpty()); assertTrue(Smart.find("2019", ix).isEmpty())
    }

    @Test fun social() {
        val g = Social.parse(Jsoup.connect("http://127.0.0.1:8080/app-social.php?ad=3").ignoreContentType(true).execute().body())!!; assertFalse(g.me); assertEquals(24 - 1, g.likes); assertEquals(listOf(1, 2, 3), g.kinds); assertEquals(2, g.roots().size); assertEquals("نعم، بعد المعاينة.", g.kids(g.roots()[0])[0].text); assertTrue(g.kids(g.roots()[0])[0].owner)
        assertNull(Social.parse("<html>")); assertNull(Social.parse("{\"off\":true}")); assertEquals("قبل 40 د", Social.ago(2400)); assertEquals("❤️", Social.face(2)); assertNull(Social.face(0))
    }

    @Test fun hotSubs() { val i = Hot.parse("""{"list":[{"id":4,"ar":"كيا","tr":"Kia","uar":"كورية","utr":"Kore"}],"order":{"4":[60,3],"3":[50,1]}}""")!!; assertEquals("4", i.list[0].id); fun t(id: String) = Tile(id, "", null, "", "index.php?p=cats&id=$id")
        assertEquals(listOf("4", "3", "9", "8"), Hot.sort(listOf(t("9"), t("3"), t("8"), t("4")), i).map { it.name }); assertNull(Hot.parse("<html>")); assertNull(Hot.parse("{}")) }

    @Test fun center() { val c = Center.parse("""{"ok":true,"csrf":"k","cur":"20.0.0","err":"","new":{"v":"20.0.1","date":"2026-12-31","size":5,"notes":["a","b"]},"old":[{"id":"x","v":"19.99.4","at":60}]}""")!!; assertEquals("20.0.1", c.new!!.v); assertEquals(2, c.new!!.notes.size); assertEquals("19.99.4", c.old[0].v)
        assertNull(Center.parse("""{"ok":true,"cur":"20.0.1","new":null,"old":[]}""")!!.new); assertNull(Center.parse("""{"err":"x"}""")); assertEquals("x", Center.why("""{"err":"x"}""")); assertEquals("", Center.why("<html>")) }
    @Test fun perms() { val a = Perms.all("""{"ok":true,"on":true,"def":1,"csrf":"k","ranks":[{"id":1,"name":"r","d":3,"w":-1,"m":30,"c":5,"u":1}]}""")!!; assertEquals(-1, a.ranks[0].w); assertTrue(a.hook)
        val m = Perms.mine("""{"ok":true,"on":true,"rank":1,"name":"r","pct":100,"d":3,"w":-1,"m":2,"used":{"d":1,"w":9,"m":5},"why":""}""")!!; assertEquals(listOf(2, -1, 0), m.left); assertNull(Perms.mine("<html>")); assertEquals(false, Perms.mine("""{"ok":true,"on":false}""")!!.on) }
    @Test fun visitors() { assertNull(Stats.parse(Jsoup.connect("http://127.0.0.1:8080/app-stats.php").ignoreContentType(true).ignoreHttpErrors(true).execute().body())); assertNull(Stats.parse("<html>"))
        val s = Stats.parse("""{"ok":true,"today":5,"yesterday":3,"online":2,"app":4,"web":1,"site":true,"days":[{"d":20261228,"n":3},{"d":20261229,"n":5}]}""")!!; assertEquals(5, s.today); assertEquals("29/12", Stats.date(s.days.last().first)); assertNull(s.apps)
        assertEquals(9, Stats.parse("""{"ok":true,"apps":{"total":9,"today":2},"days":[]}""")!!.apps!!.total); assertEquals("Samsung SM-A175F", Stats.name("samsung", "SM-A175F")); assertEquals("HUAWEI MatePad", Stats.name("HUAWEI", "HUAWEI MatePad"))
        assertEquals("Oppo A5", Stats.parse("""{"ok":true,"days":[],"phones":[{"m":"Oppo A5","u":0,"n":"","at":5}]}""")!!.phones[0].model)
        val v = Stats.devices("""{"ok":true,"devices":[{"m":"","u":4,"n":"x","at":9,"s":"web","t":1}]}""")!!; assertTrue(v[0].web && v[0].today); assertNull(Stats.devices("""{"ok":true}"""))
        val w = Stats.parse("""{"ok":true,"days":[],"web":{"today":4,"days":[1,4]},"phones":[{"m":"","u":0,"n":"","at":5,"s":"web","t":1,"ip":"5.0.1.1","cc":"SY","pg":"ad:5","pt":"كيا"}]}""")!!; assertEquals(4, w.web!!.today); assertEquals("إعلان: كيا", w.phones[0].place); assertEquals("🇹🇷", flagOf("TR")); assertEquals("🌍", flagOf("")); assertEquals("سوريا", landName("SY")); assertEquals("🛣️", factIcon("Kilometre")); assertEquals("🏙️", factIcon("İl")) }

    @Test fun currencies() { assertEquals(20000.0 to "USD", Money.parse("20,000 $")); assertEquals(1500.0 to "TRY", Money.parse("1,500 ₺")); assertEquals("SYP", Money.parse("60 ل.س")!!.second); assertNull(Money.parse("اتصل")); assertNull(Money.parse("50 €"))
        assertEquals(2840000.0, Money.convert(20000.0, "USD", "SYP"), 0.01); assertEquals(20000.0, Money.convert(1032000.0, "TRY", "USD"), 0.01); assertEquals("2,840,000 ل.س جديدة", Money.fmt(2840000.0, "SYP")); assertEquals("0.42 $", Money.fmt(0.4225, "USD"))
        val r = Money.rows(999, "20,000 $"); assertEquals("20,000 $", r.first); assertEquals(listOf("≈ 2,840,000 ل.س جديدة", "≈ 1,032,000 ₺"), r.second.map { it.second })
        val i = Money.read("""{"ok":true,"rates":{"SYP":142,"TRY":51.6,"at":0},"ads":{"5":["SYP",2840000]}}""")!!; assertEquals("SYP" to 2840000L, i.ads[5]); assertNull(Money.read("<html>"))
        val city = Field("city", "city", "select", "المحافظة", "", "حلب", listOf(Opt("حلب", "حلب", group = "سوريا", cur = "$"), Opt("برلين", "برلين", group = "ألمانيا", cur = "€"))); val st = FormState(FormSpec("x", true, emptyList(), listOf(Field("price", "price", "number", "السعر", "", "284000000", unit = "₺"), city), emptyList(), null))
        assertEquals(20000L, Wizard.base(st, "SYP", true)); assertEquals("2,840,000 ل.س جديدة", Wizard.money(st, "SYP", true)); st.text["price"] = "60"; assertEquals(1L, Wizard.base(st, "SYP", false)); st.text["city"] = "برلين"; assertNull(Wizard.base(st, "SYP", false)) }
    @Test fun profile() { login(); val f = Parse.form(Parse.main(get("?p=profile")).select("form").first { it.selectFirst("[name=avatar]") != null }); val a = Faces.field(f)!!; assertEquals(43, a.options.size); assertEquals(23, Faces.flags(a).size); assertEquals("a20", Faces.flags(a)[0].value); assertEquals("del_photo", Faces.wipe(f)!!.name)
        assertNull(Faces.field(Parse.form(Parse.main(get("?p=post&cat=5")).selectFirst("form")!!))); assertEquals(60, Faces.done(true, listOf("x", "y", "", ""))); assertEquals(100, Faces.done(true, listOf("x"))) }
    @Test fun ownCurrency() { assertEquals("20,000 $", Money.show(998, "20,000 $")); assertEquals("≈ 1,032,000 ₺", Money.show(998, "20,000 $", "TRY")); assertEquals("920,000 ل.ت", lira("920,000 ₺")); assertEquals("TRY", Money.code("ل.ت")); assertEquals("SYP", Money.code("ل.س جديدة")) }
    @Test fun zoom() { val z = Zoom(); z.box = androidx.compose.ui.unit.IntSize(1000, 600); val c = androidx.compose.ui.geometry.Offset(500f, 300f); val o = androidx.compose.ui.geometry.Offset.Zero; assertTrue(z.by(2f, c, o)); assertEquals(2f, z.k); assertTrue(z.by(1f, c, androidx.compose.ui.geometry.Offset(9999f, 0f))); assertEquals(500f, z.at.x); assertFalse(z.by(1f, c, androidx.compose.ui.geometry.Offset(50f, 0f))); z.by(99f, c, o); assertEquals(5f, z.k); z.by(.01f, c, o); assertEquals(1f, z.k); assertEquals(0f, z.at.x); assertFalse(z.on)
        z.by(2f, androidx.compose.ui.geometry.Offset(250f, 300f), o); assertEquals(250f, z.at.x) }
    @Test fun oneCurrency() { val r = Money.rows(997, "20,000 $", "TRY"); assertEquals("≈ 1,032,000 ₺", r.first); assertEquals(listOf("20,000 $", "≈ 2,840,000 ل.س جديدة"), r.second.map { it.second }); assertEquals("20,000 $", Money.rows(997, "20,000 $", "USD").first); assertEquals(2, Money.rows(997, "20,000 $", "USD").second.size); assertEquals("اتصل", Money.show(997, "اتصل", "TRY")) }
    @Test fun born() { val z = java.util.TimeZone.getTimeZone("Europe/Istanbul"); assertEquals("الخميس 31/12/2026، الساعة 21:40", Born.full(1798742400L, false, z)); assertEquals("Perşembe 31/12/2026, 21:40", Born.full(1798742400L, true, z)); assertEquals("", Born.full(0, false, z)) }
    @Test fun seen() { val x = Seen.one("""{"ok":true,"ad":{"id":5,"t":"كيا","v":900,"i":null,"p":3,"m":1},"list":[{"u":4,"n":"سامر","s":"app","m":"Samsung SM-A225F","c":2,"at":30},{"u":0,"n":"","s":"web","m":"","c":1,"at":90}]}""")!!; assertEquals(900, x.first.views); assertNull(x.first.img); assertEquals("سامر", x.second[0].name); assertEquals(2, x.second.size); assertNull(Seen.one("""{"err":"x"}""")); assertNull(Seen.top("<html>")); assertEquals(1, Seen.top("""{"items":[{"id":1,"t":"a","v":2,"i":"u/a.jpg","p":1,"m":0,"k":1}]}""")!!.size) }
    @Test fun bell() { val j = """{"ok":true,"max":9,"online":3,"items":[{"id":9,"at":4,"u":0,"n":"","s":"web","m":"","f":1},{"id":8,"at":20,"u":4,"n":"سامر","s":"app","m":"Samsung SM-A225F","f":0},{"id":7,"at":4000,"u":0,"n":"","s":"web","m":"","f":1}]}"""
        val l = Bell.parse(j)!!; assertEquals(9, l.max); assertEquals(listOf(9, 8), Bell.ring(l, 6, false).map { it.id }); assertEquals(listOf(8), Bell.ring(l, 6, true).map { it.id }); assertEquals(0, Bell.ring(l, -1, false).size); assertEquals(0, Bell.ring(l, 9, false).size)
        assertNull(Bell.parse("""{"ok":true,"today":5}""")); assertNull(Bell.parse("<html>")); assertTrue(Bell.quiet(3)); assertFalse(Bell.quiet(7)); assertFalse(Bell.quiet(23)) }
    @Test fun deals() { val j = """{"ok":true,"items":[{"id":5,"t":"كيا","left":259199},{"id":6,"t":"x"}],"n24":3,"n48":9}"""; assertEquals(mapOf(5 to 259199L), Urgent.lefts(j)); assertEquals(3 to 9, Urgent.counts(j)); assertNull(Urgent.counts("""{"ok":true,"items":[]}""")); assertNull(Urgent.counts("<html>")); assertEquals(listOf("71", "59", "59"), Urgent.clock(259199)); assertEquals(listOf("00", "00", "00"), Urgent.clock(-4)) }
    @Test fun urgent() { val l = Urgent.parse("""{"ok":true,"items":[{"id":5,"t":"كيا","p":"20,000 $","c":"حلب","cc":"SY","i":null}]}""")!!; assertEquals("سوريا حلب", l[0].city); assertNull(Urgent.parse("<html>")); assertTrue(Urgent.one("""{"ok":true,"until":4102444800,"can":true}""")!!.on); assertNull(Urgent.one("<html>")) }
    @Test fun phones() { val m = Phones.read(java.io.File("src/main/assets/phones.txt").readLines().asSequence()); assertEquals("Samsung Galaxy A22", Phones.name("Samsung SM-A225F", m)); assertEquals("Samsung Galaxy A17", Phones.name("Samsung SM-A175F", m)); assertEquals("Xiaomi Redmi Note 11", Phones.name("Xiaomi 2201117TG", m)); assertEquals("", Phones.name("Samsung SM-ZZZZ", m)); assertEquals("", Phones.name("", m)) }
    @Test fun claim() { val o = Manage.owner("""{"ok":true,"owner":"x","given":true}""")!!; assertTrue(o.given && o.name == "x"); assertNull(Manage.owner("<html>")); assertNull(Manage.owner("""{"err":"x"}""")) }
}
