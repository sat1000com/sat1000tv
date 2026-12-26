package com.kazzaz.sat1000

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load
import org.json.JSONArray
import org.json.JSONObject

/** Native channel browser: groups column + channel cards grid (RecyclerView = smooth with thousands of channels). */
class ListActivity : AppCompatActivity() {
    private var section = "live"
    private var all: List<Ch> = emptyList()
    private var groups: List<Pair<String, Int>> = emptyList()
    private var curGroup = ""
    private var shown: List<Ch> = emptyList()
    private var acc = 0
    private lateinit var gList: RecyclerView
    private lateinit var cGrid: RecyclerView
    private lateinit var title: TextView
    private lateinit var sub: TextView
    private lateinit var search: EditText
    private val gAdapter = GAdapter()
    private val cAdapter = CAdapter()
    private var favSet: Set<String> = emptySet()
    // multi-select (bulk move / hide)
    private var sel: MutableSet<String>? = null
    private lateinit var selBar: LinearLayout
    private lateinit var selInfo: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        section = intent.getStringExtra("section") ?: "live"
        Epg.load(this)
        acc = Repo.accent(this)
        val root = Ui.row(this, true).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF0E1E52.toInt(), Ui.BG2, 0xFF1C1040.toInt()))
            setPadding(Ui.dp(context, 18f), Ui.dp(context, 12f), Ui.dp(context, 18f), Ui.dp(context, 8f)); gravity = Gravity.TOP
        }
        setContentView(root)
        // header
        val head = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val brand = Ui.row(this, true).apply { gravity = Gravity.START }
        brand.addView(Ui.text(this, "SAT 1000", 24f, Ui.GOLD, true)); brand.addView(Ui.text(this, "4K UHD", 11f, Ui.GOLD))
        head.addView(brand)
        val tcol = Ui.row(this, true).apply { gravity = Gravity.CENTER }
        title = Ui.text(this, "", 20f, Ui.GOLD, true).apply { gravity = Gravity.CENTER; maxLines = 1 }
        sub = Ui.text(this, "", 12f, 0xFFB8C2D8.toInt()).apply { gravity = Gravity.CENTER }
        tcol.addView(title); tcol.addView(sub)
        head.addView(tcol, LinearLayout.LayoutParams(0, -2, 1f))
        search = EditText(this).apply {
            hint = if (intent.getBooleanExtra("search", false)) "🔍 ابحث في كل شيء: قنوات • أفلام • مسلسلات • طرب" else "🔍 بحث ذكي: عربي / English / رقم"; setHintTextColor(0x88FFFFFF.toInt()); setTextColor(Color.WHITE); textSize = 14f; isSingleLine = true
            background = Ui.focusBg(context, 0x55000000, 0x88000000.toInt(), Ui.GOLD, Ui.dp(context, 18f).toFloat())
            setPadding(Ui.dp(context, 14f), Ui.dp(context, 6f), Ui.dp(context, 14f), Ui.dp(context, 6f))
            // ⚡ waits 250 ms after the last letter, then ONE search runs (no pile of searches = no freezing)
            addTextChangedListener(object : TextWatcher { override fun afterTextChanged(s: Editable?) { removeCallbacks(searchRun); postDelayed(searchRun, 250) }; override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}; override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {} })
            setOnEditorActionListener { _, _, _ -> removeCallbacks(searchRun); searchRun.run(); cGrid.postDelayed({ cGrid.getChildAt(0)?.requestFocus() }, 150); true }
        }
        saveBtn = Ui.text(this, "", 15f, 0xFF1A1405.toInt(), true).apply { isFocusable = true; isClickable = true; gravity = Gravity.CENTER; visibility = View.GONE
            setPadding(Ui.dp(context, 16f), Ui.dp(context, 8f), Ui.dp(context, 16f), Ui.dp(context, 8f)); background = Ui.focusBg(context, Ui.GOLD, 0xFFF2CF62.toInt(), Color.WHITE, Ui.dp(context, 18f).toFloat()); setOnClickListener { publish() } }
        head.addView(saveBtn, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = Ui.dp(this@ListActivity, 10f) })
        head.addView(search, LinearLayout.LayoutParams(Ui.dp(this, 220f), -2))
        root.addView(head)
        root.addView(View(this).apply { setBackgroundColor(0x66D9B44A) }, LinearLayout.LayoutParams(-1, Ui.dp(this, 1f)).apply { topMargin = Ui.dp(this@ListActivity, 8f); bottomMargin = Ui.dp(this@ListActivity, 10f) })
        // body
        val body = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.TOP }
        root.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
        gList = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(context); adapter = gAdapter; itemAnimator = null
            background = Ui.round(0x33000000, Ui.dp(context, 16f).toFloat(), 0x14FFFFFF, Ui.dp(context, 1f)); setPadding(Ui.dp(context, 6f), Ui.dp(context, 6f), Ui.dp(context, 6f), Ui.dp(context, 6f)); clipToPadding = false
        }
        val gw = Design.dbl(this, "groupsW", 0.36).toFloat().coerceIn(0.15f, 0.55f)
        body.addView(gList, LinearLayout.LayoutParams(0, -1, gw))   // wider groups list
        val wide = resources.displayMetrics.widthPixels > resources.displayMetrics.heightPixels
        cGrid = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(context, if (section == "radio") 1 else (if (section == "movies" || section == "series") Design.int(this@ListActivity, "posterCols", 3) else Design.int(this@ListActivity, "gridCols", 3)).coerceIn(1, 8)); adapter = cAdapter; itemAnimator = null; setHasFixedSize(true)
            setItemViewCacheSize(30); setPadding(Ui.dp(context, 4f), 0, Ui.dp(context, 4f), Ui.dp(context, 8f)); clipToPadding = false
        }
        body.addView(cGrid, LinearLayout.LayoutParams(0, -1, 1f - gw).apply { marginStart = Ui.dp(this@ListActivity, 12f) })
        // series / films with parts: the parts list on the LEFT side
        partsList = Ui.row(this, true).apply { setPadding(Ui.dp(context, 8f), Ui.dp(context, 8f), Ui.dp(context, 8f), Ui.dp(context, 8f)) }
        partsBox = android.widget.ScrollView(this).apply { visibility = View.GONE; isFillViewport = true
            background = Ui.round(0x33000000, Ui.dp(context, 16f).toFloat(), 0x66D9B44A, Ui.dp(context, 1f)); addView(partsList) }
        body.addView(partsBox, LinearLayout.LayoutParams(Ui.dp(this, 190f), -1).apply { marginStart = Ui.dp(this@ListActivity, 10f) })
        selBar = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL; visibility = View.GONE
            setPadding(Ui.dp(context, 12f), Ui.dp(context, 6f), Ui.dp(context, 12f), Ui.dp(context, 6f)); background = Ui.round(0xEE0A0F24.toInt(), Ui.dp(context, 14f).toFloat(), Ui.GOLD, Ui.dp(context, 2f)) }
        selInfo = Ui.text(this, "", 15f, Ui.GOLD, true)
        selBar.addView(selInfo, LinearLayout.LayoutParams(0, -2, 1f))
        fun sb(t: String, f: () -> Unit) = Ui.text(this, t, 14f, Color.WHITE, true).apply { isFocusable = true; isClickable = true; gravity = Gravity.CENTER
            setPadding(Ui.dp(context, 14f), Ui.dp(context, 8f), Ui.dp(context, 14f), Ui.dp(context, 8f)); background = Ui.focusBg(context, 0x22FFFFFF, 0x66D9B44A, Color.WHITE, Ui.dp(context, 18f).toFloat()); setOnClickListener { f() } }
        listOf("☑ الكل" to { selAll() }, "📂 نقل المحدد" to { selMove() }, "🗑 حذف المحدد" to { selHide() }, "✖ إلغاء" to { selEnd() }).forEach { (t, f) ->
            selBar.addView(sb(t, f), LinearLayout.LayoutParams(-2, -2).apply { marginStart = Ui.dp(this@ListActivity, 8f) }) }
        root.addView(selBar, LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(this@ListActivity, 6f) })
        load()
    }

    private fun load() {
        title.text = "⏳ جارِ التحميل..."
        Thread {
            if (Repo.data.isEmpty() && !Repo.loadCache(this)) Repo.loadPlanted(this)
            val a = Repo.items(this, section); val g = Repo.groups(this, section, a)
            runOnUiThread { if (!isFinishing) { all = a; groups = g; afterLoad() } }
        }.start()
    }
    private fun afterLoad() {
        if (intent.getBooleanExtra("search", false)) search.postDelayed({ search.requestFocus(); (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).showSoftInput(search, 0) }, 300)
        val last = Repo.getStr(this, "lastGrp_$section")
        curGroup = when { groups.any { it.first == last } -> last; groups.any { it.first == "سوريا" } -> "سوريا"; groups.isNotEmpty() -> groups[0].first; else -> "" }
        intent.getStringExtra("group")?.let { g -> if (groups.any { it.first == g }) curGroup = g }
        Repo.groupLabel(this, curGroup).let { l -> val k = l.indexOf(" / "); openParent = if (k > 0) l.substring(0, k).trim() else "" }
        run { refreshRows(); gAdapter.notifyDataSetChanged() }
        renderChannels(true)
        gList.post { gList.scrollToPosition(maxOf(0, rows.indexOfFirst { it.key == curGroup })) }
        showNew()
    }

    /** 🆕 what was added to this section since the last visit — a gold banner on entering; tap it to open the folder */
    private fun showNew() {
        if (section in setOf("favorites", "recent", "top")) return
        val key = "seen_$section"; val now = all.filter { !it.virt }
        val cur = now.map { it.url.hashCode() }.toHashSet()
        val old = Repo.getStr(this, key).split(',').mapNotNull { it.toIntOrNull() }.toHashSet()
        Thread { Repo.putStr(this, key, cur.joinToString(",")) }.start()
        if (old.isEmpty()) return                          // first visit: just remember
        val fresh = now.filter { it.url.hashCode() !in old }; if (fresh.isEmpty()) return
        val byG = fresh.groupBy { it.group }.entries.sortedByDescending { it.value.size }
        val txt = "🆕 جديد: ${fresh.size} " + (if (section == "live") "قناة" else "عنصر") + "  •  " +
            byG.take(3).joinToString("  •  ") { "${Repo.groupLabel(this, it.key)} (${it.value.size})" } + if (byG.size > 3) "  …" else ""
        val dv = window.decorView as android.widget.FrameLayout
        val b = Ui.text(this, txt, 17f, 0xFF2A1E05.toInt(), true).apply {
            maxLines = 2; gravity = android.view.Gravity.CENTER; isFocusable = true; isClickable = true
            setPadding(Ui.dp(context, 22f), Ui.dp(context, 12f), Ui.dp(context, 22f), Ui.dp(context, 12f))
            background = android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFFF6DD8C.toInt(), 0xFFD9B04A.toInt(), 0xFFB98A2C.toInt())).apply { cornerRadius = Ui.dp(context, 16f).toFloat() }
            elevation = Ui.dp(context, 10f).toFloat(); alpha = 0f; translationY = -Ui.dp(context, 40f).toFloat()
            setOnClickListener { val g = byG[0].key; curGroup = g; refreshRows(); gAdapter.notifyDataSetChanged(); renderChannels(false); (parent as? android.view.ViewGroup)?.removeView(this) }
        }
        dv.addView(b, android.widget.FrameLayout.LayoutParams(-2, -2, android.view.Gravity.TOP or android.view.Gravity.CENTER_HORIZONTAL).apply { topMargin = Ui.dp(this@ListActivity, 18f); leftMargin = Ui.dp(this@ListActivity, 20f); rightMargin = Ui.dp(this@ListActivity, 20f) })
        b.animate().alpha(1f).translationY(0f).setDuration(350).start()
        b.postDelayed({ b.animate().alpha(0f).setDuration(400).withEndAction { (b.parent as? android.view.ViewGroup)?.removeView(b) }.start() }, 7000)
    }

    private var sq = ""; private var found: List<Ch> = emptyList()
    @Volatile private var searchJob = 0
    private val globalSearch by lazy { intent.getBooleanExtra("search", false) }
    private val SEC_ICON = mapOf("live" to "📺", "movies" to "🎬", "series" to "🎞", "radio" to "🎵")
    private var searchFilter = ""   // "" = everything, or one section
    private val searchRun = Runnable { renderChannels(false) }
    private var sugBar: LinearLayout? = null
    /** 💡 suggestions under the search box, like Google: tap one to search it */
    private fun showSuggest(items: List<String>, note: String?) {
        val bar = sugBar ?: run {
            val sc = android.widget.HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
            val b = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(Ui.dp(context, 10f), Ui.dp(context, 4f), Ui.dp(context, 10f), Ui.dp(context, 4f)) }
            sc.addView(b); (search.parent?.parent as? LinearLayout)?.let { p -> p.addView(sc, minOf(p.childCount, p.indexOfChild(search.parent as View) + 1)) }
            sugBar = b; b }
        bar.removeAllViews(); (bar.parent as View).visibility = if (items.isEmpty() && note == null && !globalSearch) View.GONE else View.VISIBLE
        // 🎯 filter choices in the all-search: الكل • قنوات • أفلام • مسلسلات • طرب
        if (globalSearch) listOf("" to "✨ الكل", "live" to "📺 قنوات", "movies" to "🎬 أفلام", "series" to "🎞 مسلسلات", "radio" to "🎵 طرب", "yt" to "▶ يوتيوب", "ytk" to "🧸 يوتيوب أطفال").forEach { (k, t) ->
            val on = searchFilter == k
            bar.addView(Ui.text(this, t, 14f, if (on) 0xFF1A1405.toInt() else Color.WHITE, true).apply { isFocusable = true; isClickable = true
                setPadding(Ui.dp(context, 14f), Ui.dp(context, 6f), Ui.dp(context, 14f), Ui.dp(context, 6f))
                background = if (on) Ui.focusBg(context, Ui.GOLD, 0xFFF2CF62.toInt(), Color.WHITE, Ui.dp(context, 14f).toFloat()) else Ui.focusBg(context, 0x33FFFFFF, 0x55D9B44A, Ui.GOLD, Ui.dp(context, 14f).toFloat())
                setOnClickListener { searchFilter = k; sq = ""; if (search.text.isNullOrBlank()) showSuggest(emptyList(), null) else renderChannels(false) } },
                LinearLayout.LayoutParams(-2, -2).apply { marginStart = Ui.dp(this@ListActivity, 6f) }) }
        if (globalSearch) bar.addView(View(this).apply { setBackgroundColor(0x44FFFFFF) }, LinearLayout.LayoutParams(Ui.dp(this, 1f), Ui.dp(this, 22f)).apply { setMargins(Ui.dp(this@ListActivity, 10f), 0, Ui.dp(this@ListActivity, 4f), 0) })
        note?.let { bar.addView(Ui.text(this, it, 13f, 0xFFAAB4C8.toInt()).apply { setPadding(Ui.dp(context, 6f), 0, Ui.dp(context, 10f), 0) }) }
        items.forEach { t -> bar.addView(Ui.text(this, "🔍 " + (if (t.length > 28) t.take(28) + "…" else t), 13f, Color.WHITE).apply {
            isFocusable = true; isClickable = true; setPadding(Ui.dp(context, 12f), Ui.dp(context, 6f), Ui.dp(context, 12f), Ui.dp(context, 6f))
            background = Ui.focusBg(context, 0x22FFFFFF, 0x55D9B44A, Ui.GOLD, Ui.dp(context, 14f).toFloat())
            setOnClickListener { val tt = t.replace(Regex("^[📺🎬🎞🎵] "), ""); search.setText(tt); search.setSelection(tt.length) } }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = Ui.dp(this@ListActivity, 6f) }) }
    }
    private fun renderChannels(restoreFocus: Boolean) {
        showParts()
        val q = search.text.toString().trim()
        // smart search: one background job at a time over ALL groups of this section (+ Google-like suggestions)
        // 🔎 from the home screen's search: everything — channels, films, series, tarab
        if (q.isNotEmpty() && sq != q) { sq = q; val src = if (globalSearch) Repo.data.entries.filter { searchFilter.isEmpty() || it.key == searchFilter }.flatMap { it.value } else all; val job = ++searchJob
            showSuggest(emptyList(), "⏳ جارِ البحث…")
            if (globalSearch && (searchFilter == "yt" || searchFilter == "ytk")) { val kids = searchFilter == "ytk"; Thread {   // ▶ YouTube search engine (through the site)
                    val r = try { YtSearch.search(if (kids) "$q أطفال" else q).also { l -> ytLast = l; ytQ = q }.map { v -> Ch(v.title, "https://youtu.be/" + v.id, "https://i.ytimg.com/vi/" + v.id + "/hqdefault.jpg", "▶ " + v.channel + "  •  " + v.dur, "movies", clean = v.title) } } catch (_: Throwable) { emptyList() }
                    runOnUiThread { if (job == searchJob && !isFinishing) { found = r
                        showSuggest(r.map { it.name }.distinct().take(6), if (r.isEmpty()) "لا توجد نتائج على يوتيوب لـ «$q»" else "▶ ${r.size} فيديو من يوتيوب")
                        renderChannels(false) } } }.start(); return }
            Thread { val qq = SmartSearch.Q(q); val r = try { val out = ArrayList<Pair<Ch, Int>>(); val seen = HashSet<String>()
                    for (c in src) { if (job != searchJob) return@Thread; if (c.virt || !seen.add(c.url)) continue
                        val sc = SmartSearch.score(c.clean.ifEmpty { c.name }, qq); if (sc > 0) out.add(c to sc) }
                    out.sortedByDescending { it.second }.take(600).map { it.first } } catch (_: Throwable) { emptyList() }
                runOnUiThread { if (job == searchJob && !isFinishing) { found = r
                    showSuggest(r.map { (if (globalSearch) (SEC_ICON[it.section] ?: "") + " " else "") + it.clean.ifEmpty { it.name } }.distinct().take(8), if (r.isEmpty()) "لا توجد نتائج لـ «$q» — جرّب كلمة أقصر أو بالإنجليزي" else "${r.size} نتيجة")
                    renderChannels(false) } } }.start()
            return }
        if (q.isEmpty()) { sq = ""; found = emptyList(); searchJob++; showSuggest(emptyList(), if (globalSearch) "اكتب اسم قناة أو فيلم أو مسلسل أو أغنية" else null) }
        shown = if (q.isEmpty()) Repo.channelsOf(this, all, curGroup) else found
        epMode = section == "series" && q.isEmpty() && shown.size > 0 && shown.none { it.url.startsWith("xtseries:") }
        if (epMode && Repo.custom(this).corder[curGroup].isNullOrEmpty()) shown = shown.map { it to (epNum(it.name) ?: Int.MAX_VALUE) }.sortedBy { it.second }.map { it.first }
        if (section == "live" || section == "radio") { val idsNow = shown.take(40).map { it.url }
            LinkCheck.check(idsNow) { u -> runOnUiThread { val i = shown.indexOfFirst { it.url == u }; if (i >= 0) cAdapter.notifyItemChanged(i) } }
        }
        val secTitle = Repo.sectionTitle(section, mapOf("live" to "بث مباشر", "radio" to "راديو", "movies" to "أفلام", "series" to "مسلسلات", "favorites" to "المفضلة", "recent" to "المشاهدة الأخيرة", "top" to "الأكثر")[section] ?: section)
        title.text = if (q.isNotEmpty()) "🔍 «$q» • ${shown.size} نتيجة في ${shown.map { it.group }.distinct().size} مجموعة"
            else "${Repo.groupLabel(this, curGroup).ifEmpty { secTitle }} • ${shown.size} قناة"
        val gs = groups.map { it.first }.toHashSet()   // real total after deletions / hidden groups / edits
        sub.text = "$secTitle | كل القنوات ${all.count { !it.virt && it.group in gs }}"
        favSet = Repo.getArr(this, "favs").let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.optString("url") }.toSet() }
        cAdapter.notifyDataSetChanged()
        run { refreshRows(); gAdapter.notifyDataSetChanged() }
        Repo.putStr(this, "lastGrp_$section", curGroup)
        if (restoreFocus) {
            val lu = Repo.getStr(this, "lastUrl_$section"); val i = shown.indexOfFirst { it.url == lu }.coerceAtLeast(0)
            cGrid.scrollToPosition(i)
            cGrid.postDelayed({ (cGrid.findViewHolderForAdapterPosition(i)?.itemView ?: cGrid.getChildAt(0))?.requestFocus() }, 80)
        } else cGrid.scrollToPosition(0)
        prefetch()
    }

    private var epMode = false
    /** Episode number from the name: after «الحلقة/حلقة/ep», otherwise the first number. */
    private val EP_RE = Regex("(?:الحلق[ةه]ات?|حلق[ةه]|ep(?:isode)?\\.?)\\s*#?\\s*(\\d{1,4})", RegexOption.IGNORE_CASE); private val NUM_RE = Regex("(\\d{1,4})")
    private fun epNum(n: String): Int? = (EP_RE.find(n) ?: NUM_RE.find(n))?.groupValues?.get(1)?.toIntOrNull()
    private fun label(i: Int, c: Ch) = if (epMode) "الحلقة ${i + 1}" else c.clean
    private fun resumeFrac(u: String): Float { val sp = getSharedPreferences("resume", MODE_PRIVATE); val p = sp.getLong(u, 0L); val d = sp.getLong("$u#d", 0L); return if (p > 0 && d > 0) (p.toFloat() / d).coerceIn(0.02f, 1f) else 0f }
    private fun prefetch() {
        val imgLoader = coil.Coil.imageLoader(this)
        shown.take(60).forEach { if (it.logo.startsWith("http")) imgLoader.enqueue(coil.request.ImageRequest.Builder(this).data(it.logo).size(200).build()) }
    }

    /** Xtream series: fetch its episodes, choose one, play the whole list from there. */
    private fun openSeries(c: Ch) {
        val tw = Toast.makeText(this, "⏳ جارِ تحميل الحلقات…", Toast.LENGTH_SHORT).apply { show() }
        Thread { val eps = Xtream.episodes(c.url)
            runOnUiThread { tw.cancel()
                if (eps.isEmpty()) { Toast.makeText(this, "لا توجد حلقات لهذا المسلسل", Toast.LENGTH_SHORT).show(); return@runOnUiThread }
                AlertDialog.Builder(this).setTitle("📺 " + c.clean + " — " + eps.size + " حلقة").setItems(eps.map { it.name }.toTypedArray()) { _, w ->
                    Repo.recordPlay(this, c)
                    val a = JSONArray(); eps.forEach { a.put(JSONObject().put("u", it.url).put("n", c.clean + " • " + it.name).put("l", c.logo).put("q", "").put("g", it.group)) }
                    startActivity(Intent(this, PlayerActivity::class.java).putExtra("list", a.toString()).putExtra("idx", w))
                }.setNegativeButton("إغلاق", null).show()
            } }.start()
    }
    private fun play(i: Int) {
        shown.getOrNull(i)?.let { Repo.putStr(this, "lastPlayed", it.url) }
        val c = shown.getOrNull(i) ?: return
        if (c.url.startsWith("xtseries:")) { openSeries(c); return }
        Repo.recordPlay(this, c); Repo.putStr(this, "lastUrl_$section", c.url)
        var from = 0; var list = shown
        if (list.size > 300) { from = maxOf(0, i - 150); list = list.subList(from, minOf(list.size, from + 300)) }
        val a = JSONArray(); list.forEachIndexed { k, it -> a.put(JSONObject().put("u", it.url).put("n", if (epMode) Repo.groupLabel(this, it.group) + " • الحلقة ${from + k + 1}" else it.clean).put("l", it.logo).put("q", it.quality).put("g", Repo.groupLabel(this, it.group))
            .put("s", it.section).put("t", if (it.section == "radio") shortTitle(it.clean, Repo.groupLabel(this, it.group).substringAfter(" / ")).ifEmpty { "وصلة طربية" } else "")) }
        startActivity(Intent(this, PlayerActivity::class.java).putExtra("list", a.toString()).putExtra("idx", i - from))
    }

    // ---------- edit menu (long press) ----------
    /** Editing (hide / merge / move / rename) is for the admin only: secret code set in the panel. */
    private fun editGate(fn: () -> Unit) {
        val code = Repo.cfg.optString("adminEditCode", "3300").ifEmpty { "3300" }
        if (Repo.getStr(this, "admEdit") == code || Repo.isManager(this)) { fn(); return }
        val et = EditText(this).apply { inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD; gravity = android.view.Gravity.CENTER; hint = "الرقم السري" }
        AlertDialog.Builder(this).setTitle("🔐 التعديل للأدمن فقط").setMessage("أدخل الرقم السري للأدمن").setView(et)
            .setPositiveButton("دخول") { _, _ -> if (et.text.toString().trim() == code) { Repo.putStr(this, "admEdit", code); fn() } else Toast.makeText(this, "❌ رقم سري خاطئ", Toast.LENGTH_SHORT).show() }
            .setNegativeButton("إلغاء", null).show()
    }
    private fun localCustom(): JSONObject = Repo.getObj(this, "custom")
    private fun saveCustom(o: JSONObject) {
        Repo.sp(this).edit().putString("custom", o.toString()).apply(); Repo.invalidateCustom()
        updSave()
    }
    // manager: edits collect on this device, then one press on «💾 حفظ للجميع» publishes them to everyone
    private lateinit var saveBtn: TextView
    private fun pending() = Repo.getObj(this, "custom").let { o -> listOf("ren", "logo", "gmap", "cmove", "corder").sumOf { o.optJSONObject(it)?.length() ?: 0 } + (o.optJSONArray("hidden")?.length() ?: 0) + (if (o.has("gorder")) 1 else 0) }
    private fun updSave() { if (!::saveBtn.isInitialized) return; val n = pending()
        saveBtn.visibility = if (Repo.isManager(this) && n > 0) View.VISIBLE else View.GONE; saveBtn.text = "💾 حفظ للجميع ($n)" }
    private fun publish() {
        saveBtn.text = "⏳ جارِ الحفظ…"
        Thread { val ok = Repo.managerPush(this)
            runOnUiThread { Toast.makeText(this, if (ok) "✅ تم الحفظ عند جميع المستخدمين" else "❌ تعذّر الاتصال بالسيرفر — حاول مرة أخرى", Toast.LENGTH_LONG).show(); updSave() } }.start()
    }
    private fun move(keys: MutableList<String>, key: String, dir: Int): MutableList<String> {
        val i = keys.indexOf(key); if (i < 0) return keys; keys.removeAt(i)
        keys.add(if (dir == 0) 0 else (i + dir).coerceIn(0, keys.size), key); return keys
    }

    // ---------- 🩺 فحص روابط مجموعة (تجربة على هذا الجهاز فقط) ----------
    private fun linkTest(g: String) {
        val list = all.filter { !it.virt && it.group == g && it.url.startsWith("http") && !it.url.contains("youtu") && !Facebook.isFb(it.url) }
        if (list.isEmpty()) { Toast.makeText(this, "لا توجد روابط تُفحص هنا", Toast.LENGTH_SHORT).show(); return }
        val pd = android.app.ProgressDialog(this).apply { setMessage("🩺 جارٍ فحص ${list.size} رابط..."); setCancelable(false); show() }
        Thread {
            val pool = java.util.concurrent.Executors.newFixedThreadPool(6)
            val res = list.map { c -> c to pool.submit<Boolean> {
                try { val cn = java.net.URL(c.url).openConnection() as java.net.HttpURLConnection
                    cn.connectTimeout = 5000; cn.readTimeout = 6000; cn.instanceFollowRedirects = true
                    cn.setRequestProperty("Range", "bytes=0-1023"); cn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 12)")
                    val ok = cn.responseCode in 200..399; cn.disconnect(); ok
                } catch (_: Throwable) { false } } }
            val bad = res.filter { !it.second.get() }.map { it.first }
            pool.shutdown()
            runOnUiThread {
                pd.dismiss()
                AlertDialog.Builder(this).setTitle("🩺 نتيجة الفحص")
                    .setMessage("✅ عاملة: ${list.size - bad.size}\n❌ معطلة: ${bad.size}\n\nالإخفاء هنا يحدث على هذا الجهاز فقط ولا يُنشر لأحد.")
                    .setPositiveButton(if (bad.isEmpty()) "حسناً" else "إخفاء المعطلة على جهازي") { _, _ ->
                        if (bad.isNotEmpty()) { val o = localCustom(); val h = o.optJSONArray("hidden") ?: JSONArray()
                            bad.forEach { h.put("c:" + it.url) }; o.put("hidden", h); saveCustom(o); load() }
                    }.setNegativeButton("إغلاق", null).show()
            }
        }.start()
    }
    private fun groupMenu(g: String) = editGate {
        val items = arrayOf("✏️ تغيير الاسم", "⬆ نقل للأعلى", "⬇ نقل للأسفل", "⏫ نقل للبداية", "🗑 حذف (إخفاء)", "🔗 دمج في مجموعة أخرى", "🩺 فحص روابط هذه المجموعة (تجربة)")
        AlertDialog.Builder(this).setTitle("📁 " + Repo.groupLabel(this, g)).setItems(items) { _, w ->
            val o = localCustom()
            when (w) {
                6 -> { linkTest(g); return@setItems }
                0 -> { prompt("الاسم الجديد", Repo.groupLabel(this, g)) { v -> val r = o.optJSONObject("ren") ?: JSONObject(); if (v.isBlank()) r.remove("g:$g") else r.put("g:$g", v); o.put("ren", r); saveCustom(o); load() }; return@setItems }
                4 -> { val h = o.optJSONArray("hidden") ?: JSONArray(); h.put("g:$g"); o.put("hidden", h) }
                5 -> { pickGroup("دمج «${Repo.groupLabel(this, g)}» في:", g) { t -> val m = o.optJSONObject("gmap") ?: JSONObject(); m.put(g, t); o.put("gmap", m); saveCustom(o); load() }; return@setItems }
                else -> { val keys = groups.map { it.first }.toMutableList(); o.put("gorder", JSONArray(move(keys, g, when (w) { 1 -> -1; 2 -> 1; else -> 0 }))) }
            }
            saveCustom(o); load()
        }.show()
    }

    // ---------- YouTube search → admin panel inbox ----------
    private var ytLast: List<YtSearch.V> = emptyList(); private var ytQ = ""
    private fun ytMenu(i: Int) = editGate {
        val c = shown.getOrNull(i) ?: return@editGate
        val v = ytLast.firstOrNull { "https://youtu.be/" + it.id == c.url } ?: return@editGate
        val items = arrayOf("📤 إرسال هذا الفيديو للوحة", "📤 إرسال كل النتائج (${ytLast.size}) للوحة", "📺 إرسال القناة كاملة «${v.channel}» للوحة")
        AlertDialog.Builder(this).setTitle("▶ " + v.title).setItems(items) { _, w ->
            val secs = arrayOf("📡 بث مباشر" to "live", "🎬 أفلام" to "movies", "🎞 مسلسلات" to "series", "🎵 طرب" to "radio")
            AlertDialog.Builder(this).setTitle("إلى أي قسم؟").setItems(secs.map { it.first }.toTypedArray()) { _, k ->
                val arr = JSONArray()
                when (w) { 0 -> arr.put(JSONObject().put("id", v.id).put("title", v.title).put("channel", v.channel))
                    1 -> ytLast.forEach { arr.put(JSONObject().put("id", it.id).put("title", it.title).put("channel", it.channel)) }
                    else -> { if (v.cid.isEmpty()) { Toast.makeText(this, "تعذّر معرفة القناة", Toast.LENGTH_SHORT).show(); return@setItems }
                        arr.put(JSONObject().put("id", v.cid).put("title", v.channel).put("channel", v.channel)) } }
                val body = JSONObject().put("action", "add").put("code", Repo.getStr(this, "admEdit").ifEmpty { Repo.cfg.optString("adminEditCode", "3300").ifEmpty { "3300" } }).put("sec", secs[k].second).put("q", ytQ).put("items", arr)
                Thread { val msg = try { val cn = java.net.URL("https://kazzaz.site/sapro/ytinbox.php").openConnection() as java.net.HttpURLConnection
                        cn.requestMethod = "POST"; cn.doOutput = true; cn.connectTimeout = 12000; cn.readTimeout = 15000; cn.setRequestProperty("Content-Type", "application/json")
                        cn.outputStream.use { it.write(body.toString().toByteArray()) }
                        val j = JSONObject(((if (cn.responseCode >= 400) cn.errorStream else cn.inputStream)?.bufferedReader()?.readText()) ?: "{}")
                        if (j.optBoolean("ok")) "✅ أُرسل ${j.optInt("added")} إلى اللوحة (📥 وارد التطبيق)" else "❌ " + j.optString("err", "فشل الإرسال")
                    } catch (e: Throwable) { "❌ تعذّر الاتصال بالموقع" }
                    runOnUiThread { Toast.makeText(this, msg, Toast.LENGTH_LONG).show() } }.start()
            }.show()
        }.show()
    }
    private fun channelMenu(i: Int) = editGate {
        val c = shown.getOrNull(i) ?: return@editGate
        val fav = Repo.isFav(this, c.url)
        val items = arrayOf("✏️ تغيير الاسم", "⬆ نقل للأعلى", "⬇ نقل للأسفل", "⏫ نقل للبداية", if (fav) "💔 إزالة من المفضلة" else "⭐ إضافة للمفضلة", "🖼 تعديل الشعار", "🗑 حذف (إخفاء)", "📂 نقل إلى مجموعة أخرى", "☑ تحديد متعدد (نقل أو حذف جماعي)")
        AlertDialog.Builder(this).setTitle("📺 " + c.clean).setItems(items) { _, w ->
            val o = localCustom()
            when (w) {
                0 -> { prompt("الاسم الجديد", c.clean) { v -> val r = o.optJSONObject("ren") ?: JSONObject(); if (v.isBlank()) r.remove("c:" + c.url) else r.put("c:" + c.url, v); o.put("ren", r); saveCustom(o); load() }; return@setItems }
                4 -> { val on = Repo.toggleFav(this, c); Toast.makeText(this, if (on) "أُضيف للمفضلة" else "حُذف من المفضلة", Toast.LENGTH_SHORT).show(); return@setItems }
                5 -> { prompt("رابط صورة الشعار", c.logo) { v -> val r = o.optJSONObject("logo") ?: JSONObject(); if (v.isBlank()) r.remove(c.url) else r.put(c.url, v); o.put("logo", r); saveCustom(o); load() }; return@setItems }
                6 -> { val h = o.optJSONArray("hidden") ?: JSONArray(); h.put("c:" + c.url); o.put("hidden", h) }
                8 -> { selStart(c.url); return@setItems }
                7 -> { pickGroup("نقل «${c.clean}» إلى:", c.group) { t -> val m = o.optJSONObject("cmove") ?: JSONObject(); m.put(c.url, t); o.put("cmove", m); saveCustom(o); load() }; return@setItems }
                else -> { val co = o.optJSONObject("corder") ?: JSONObject(); co.put(curGroup, JSONArray(move(shown.map { it.url }.toMutableList(), c.url, when (w) { 1 -> -1; 2 -> 1; else -> 0 }))); o.put("corder", co) }
            }
            saveCustom(o); load()
        }.show()
    }
    /** Manager: a link that does not work at all is selected automatically for deletion (press «🗑 حذف المحدد» to confirm). */
    private fun deadPick(u: String) {
        if (!Repo.isManager(this) || LinkCheck.state(u) != false || shown.none { it.url == u }) return
        if (sel == null) { sel = mutableSetOf(); selBar.visibility = View.VISIBLE }
        if (sel!!.add(u)) { selUpd(); selInfo.text = "🔴 ${sel!!.size} رابط لا يعمل — محدد للحذف • اضغط «🗑 حذف المحدد»" }
    }
    private fun selStart(url: String) { sel = mutableSetOf(url); selBar.visibility = View.VISIBLE; selUpd() }
    private fun selUpd() { selInfo.text = "☑ محدد: ${sel?.size ?: 0} قناة — اضغط القنوات للتحديد"; cAdapter.notifyDataSetChanged() }
    private fun selEnd() { sel = null; selBar.visibility = View.GONE; cAdapter.notifyDataSetChanged() }
    private fun selAll() { val s = sel ?: return; if (s.size == shown.size) s.clear() else s.addAll(shown.map { it.url }); selUpd() }
    private fun selMove() { val s = sel ?: return; if (s.isEmpty()) return
        pickGroup("نقل ${s.size} قناة إلى:", curGroup) { t -> val o = localCustom(); val m = o.optJSONObject("cmove") ?: JSONObject(); s.forEach { m.put(it, t) }; o.put("cmove", m); saveCustom(o)
            Toast.makeText(this, "✅ نُقلت ${s.size} قناة إلى «$t»", Toast.LENGTH_SHORT).show(); selEnd(); load() } }
    private fun selHide() { val s = sel ?: return; if (s.isEmpty()) return
        AlertDialog.Builder(this).setMessage("حذف (إخفاء) ${s.size} قناة؟").setPositiveButton("حذف") { _, _ ->
            val o = localCustom(); val h = o.optJSONArray("hidden") ?: JSONArray(); s.forEach { h.put("c:$it") }; o.put("hidden", h); saveCustom(o); selEnd(); load() }.setNegativeButton("إلغاء", null).show() }

    /** Choose an existing group or type a new one. */
    private fun pickGroup(title: String, except: String, ok: (String) -> Unit) {
        val gs = groups.map { it.first }.filter { it != except }
        val labels = (listOf("➕ مجموعة جديدة…") + gs.map { Repo.groupLabel(this, it) }).toTypedArray()
        AlertDialog.Builder(this).setTitle(title).setItems(labels) { _, w ->
            if (w == 0) prompt("اسم المجموعة الجديدة", "") { v -> if (v.isNotBlank()) ok(v.trim()) } else ok(gs[w - 1])
        }.show()
    }
    private fun prompt(t: String, v: String, ok: (String) -> Unit) {
        val et = EditText(this).apply { setText(v); setSelection(v.length) }
        AlertDialog.Builder(this).setTitle(t).setView(et).setPositiveButton("حفظ") { _, _ -> ok(et.text.toString().trim()) }.setNegativeButton("إلغاء", null).show()
    }

    private fun focusCurGroup() { val i = rows.indexOfFirst { it.key == curGroup }.coerceAtLeast(0); gList.scrollToPosition(i)
        gList.postDelayed({ (gList.findViewHolderForAdapterPosition(i)?.itemView ?: gList.getChildAt(0))?.requestFocus() }, 60) }
    // ---------- keys ----------
    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (sel != null && e.keyCode == KeyEvent.KEYCODE_BACK) { if (e.action == KeyEvent.ACTION_UP) selEnd(); return true }
        // leaving the channels: always go back to the group you came from (not to another one)
        val inGrid = currentFocus?.let { f -> var p = f.parent; while (p != null && p !== cGrid) p = p.parent; p === cGrid } == true
        if (inGrid && e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) {
            val toGroups = e.keyCode == KeyEvent.KEYCODE_BACK || (e.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT && currentFocus?.focusSearch(View.FOCUS_RIGHT)?.let { n -> var p = n.parent; while (p != null && p !== gList) p = p.parent; p === gList } == true)
            if (toGroups) { focusCurGroup(); return true }
        }
        if (inGrid && e.keyCode == KeyEvent.KEYCODE_BACK) return true
        if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 3) {
            when (e.keyCode) {
                KeyEvent.KEYCODE_DPAD_RIGHT -> { val i = rows.indexOfFirst { it.key == curGroup }.coerceAtLeast(0); gList.scrollToPosition(i); gList.postDelayed({ gList.findViewHolderForAdapterPosition(i)?.itemView?.requestFocus() }, 60); return true }
                KeyEvent.KEYCODE_DPAD_UP -> { val inG = currentFocus?.parent == gList; val rv = if (inG) gList else cGrid; rv.scrollToPosition(0); rv.postDelayed({ rv.findViewHolderForAdapterPosition(0)?.itemView?.requestFocus() }, 60); return true }
            }
        }
        if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount > 0 && (e.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT || e.keyCode == KeyEvent.KEYCODE_DPAD_UP)) return true
        return super.dispatchKeyEvent(e)
    }

    // auto update every minute: when the admin changed something, this screen reloads by itself
    private var syncVer = AutoSync.version
    private val syncTick = object : Runnable { override fun run() {
        if (AutoSync.version != syncVer && sel == null && search.text.isNullOrEmpty()) { syncVer = AutoSync.version; load() }
        cGrid.postDelayed(this, 15_000) } }
    private val onNew: () -> Unit = { if (!isFinishing && AutoSync.version != syncVer && sel == null && search.text.isNullOrEmpty()) { syncVer = AutoSync.version; load() } }
    override fun onPause() { super.onPause(); VInfo.hide(); AutoSync.listeners.remove(onNew); if (::cGrid.isInitialized) cGrid.removeCallbacks(syncTick); LinkCheck.cancelAll() }
    // isolation: a section you left keeps nothing in memory (pictures are reloaded from disk when you come back)
    override fun onDestroy() { super.onDestroy(); VInfo.detach() }
    override fun onStop() { super.onStop(); try { coil.Coil.imageLoader(this).memoryCache?.clear() } catch (_: Throwable) {} }
    override fun onResume() {
        super.onResume(); Presence.channel = ""
        AutoSync.listeners.add(onNew); onNew()
        AutoSync.poke()   // one tiny check when you come back to the list — no checks while you browse or watch
        if (::cGrid.isInitialized) { cGrid.removeCallbacks(syncTick); cGrid.postDelayed(syncTick, 15_000) }
        if (MainActivity.openGroups) { MainActivity.openGroups = false; val i = rows.indexOfFirst { it.key == curGroup }.coerceAtLeast(0); gList.scrollToPosition(i); gList.postDelayed({ gList.findViewHolderForAdapterPosition(i)?.itemView?.requestFocus() }, 120) }
        else if (::cGrid.isInitialized && section in listOf("recent", "favorites", "top")) load()
        else if (::cGrid.isInitialized) cAdapter.notifyDataSetChanged()   // update «watched» bars
    }

    // ---------- adapters ----------
    // folders with parts: a group named «مسلسل / الجزء 2» shows as «مسلسل» with its parts underneath
    private data class GRow(val key: String, val label: String, val n: Int, val parent: String, val child: Boolean)
    private var openParent = ""
    private fun gRows(): List<GRow> {
        val labs = groups.map { (g, n) -> Triple(g, Repo.groupLabel(this, g), n) }
        val sums = HashMap<String, Int>()
        labs.forEach { (_, lab, n) -> val k = lab.indexOf(" / "); if (k > 0) { val p = lab.substring(0, k).trim(); sums[p] = (sums[p] ?: 0) + n } }
        val out = ArrayList<GRow>(labs.size); val seen = HashSet<String>()
        labs.forEach { (g, lab, n) -> val k = lab.indexOf(" / ")
            if (k > 0) { val par = lab.substring(0, k).trim()
                if (seen.add(par)) out.add(GRow("P:$par", par, sums[par] ?: 0, par, false))
                if (openParent == par) out.add(GRow(g, lab.substring(k + 3).trim(), n, par, true))
            } else out.add(GRow(g, lab, n, "", false)) }
        return out
    }
    private var rows: List<GRow> = emptyList()
    private lateinit var partsBox: android.widget.ScrollView; private lateinit var partsList: LinearLayout
    /** left panel: the parts of the series you are in (shown only when the series has parts) */
    private fun showParts() {
        if (!::partsBox.isInitialized) return
        val lab = Repo.groupLabel(this, curGroup); val k = lab.indexOf(" / ")
        val parent = if (k > 0) lab.substring(0, k).trim() else ""
        val parts = if (parent.isEmpty()) emptyList() else groups.filter { Repo.groupLabel(this, it.first).startsWith("$parent / ") }
        if (parts.size < 2) { partsBox.visibility = View.GONE; return }
        partsBox.visibility = View.VISIBLE; partsList.removeAllViews()
        partsList.addView(Ui.text(this, "📂 $parent", 17f, Ui.GOLD, true).apply { typeface = Ui.HEAVY; gravity = Gravity.CENTER; maxLines = 2; setPadding(0, 0, 0, Ui.dp(context, 8f)) })
        parts.forEach { (g, n) -> val on = g == curGroup
            partsList.addView(Ui.text(this, Repo.groupLabel(this, g).substringAfter(" / ").trim() + "\n" + n + " حلقة", 16f, if (on) Color.BLACK else Color.WHITE, true).apply {
                gravity = Gravity.CENTER; isFocusable = true; isClickable = true; typeface = Ui.HEAVY
                setPadding(Ui.dp(context, 8f), Ui.dp(context, 12f), Ui.dp(context, 8f), Ui.dp(context, 12f))
                background = Ui.focusBg(context, if (on) Ui.GOLD else 0x1AFFFFFF, 0x66D9B44A, Ui.GOLD, Ui.dp(context, 12f).toFloat())
                setOnClickListener { curGroup = g; openParent = parent; search.setText(""); refreshRows(); gAdapter.notifyDataSetChanged(); renderChannels(false); showParts()
                    cGrid.postDelayed({ cGrid.getChildAt(0)?.requestFocus() }, 120) }
            }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = Ui.dp(this@ListActivity, 8f) }) }
    }
    /** OK on a series folder → an elegant list of its parts (poster, name, episodes); OK on a part → opens it. */
    private fun pickPart(parent: String) {
        val parts = groups.filter { Repo.groupLabel(this, it.first).startsWith("$parent / ") }
        if (parts.isEmpty()) return
        val d = { f: Float -> Ui.dp(this, f) }
        val dlg = android.app.Dialog(this)
        val box = Ui.row(this, true).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(d(22f), d(20f), d(22f), d(18f))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF241A5E.toInt(), 0xFF0B0828.toInt())).apply { cornerRadius = d(24f).toFloat(); setStroke(d(2f), Ui.GOLD) } }
        box.addView(Ui.text(this, "📂  $parent", 24f, Ui.GOLD, true).apply { typeface = Ui.HEAVY; gravity = Gravity.CENTER })
        box.addView(Ui.text(this, "${parts.size} أجزاء • ${parts.sumOf { it.second }} حلقة", 14f, 0xFFB9B3E0.toInt()).apply { gravity = Gravity.CENTER; setPadding(0, d(4f), 0, d(14f)) })
        box.addView(View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0x00D9B44A, Ui.GOLD, 0x00D9B44A)) }, LinearLayout.LayoutParams(-1, d(2f)).apply { bottomMargin = d(14f) })
        val list = Ui.row(this, true); var focusMe: View? = null
        parts.forEachIndexed { i, (g, n) ->
            val first = all.firstOrNull { it.group == g }
            val pic = first?.let { it.logo.ifEmpty { YouTube.thumb(it.url) } } ?: ""
            val on = g == curGroup
            val r = Ui.row(this).apply { isFocusable = true; isClickable = true; layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(d(12f), d(10f), d(12f), d(10f))
                background = Ui.focusBg(this@ListActivity, if (on) 0x33D9B44A else 0x14FFFFFF, 0x55D9B44A, Ui.GOLD, d(16f).toFloat())
                setOnFocusChangeListener { v, f -> v.animate().scaleX(if (f) 1.03f else 1f).scaleY(if (f) 1.03f else 1f).setDuration(90).start() } }
            val img = android.widget.ImageView(this).apply { scaleType = android.widget.ImageView.ScaleType.CENTER_CROP; clipToOutline = true; background = Ui.round(0xFF1A1150.toInt(), d(10f).toFloat()) }
            if (pic.startsWith("http")) img.load(pic) { crossfade(false); size(320) }
            r.addView(img, LinearLayout.LayoutParams(d(112f), d(64f)))
            val col = Ui.row(this, true).apply { setPadding(d(14f), 0, d(8f), 0) }
            col.addView(Ui.text(this, Repo.groupLabel(this, g).substringAfter(" / ").trim(), 19f, Color.WHITE, true).apply { typeface = Ui.HEAVY; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
            col.addView(Ui.text(this, "🎞  $n حلقة" + if (on) "   •   ▶ تشاهده الآن" else "", 13f, if (on) Ui.GOLD else 0xFFB9B3E0.toInt()))
            r.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(Ui.text(this, "‹", 30f, Ui.GOLD, true))
            r.setOnClickListener { dlg.dismiss()
                openParent = parent; curGroup = g; search.setText("")
                refreshRows(); gAdapter.notifyDataSetChanged(); renderChannels(false)
                cGrid.postDelayed({ cGrid.getChildAt(0)?.requestFocus() }, 120) }
            list.addView(r, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = d(10f) })
            if (on || focusMe == null) focusMe = r
        }
        box.addView(android.widget.ScrollView(this).apply { isFillViewport = true; addView(list) }, LinearLayout.LayoutParams(-1, 0, 1f))
        box.addView(Ui.text(this, "✕  إغلاق", 16f, Ui.GOLD, true).apply { gravity = Gravity.CENTER; isFocusable = true; isClickable = true; setPadding(0, d(12f), 0, d(4f))
            background = Ui.focusBg(this@ListActivity, 0x00000000, 0x33D9B44A, Ui.GOLD, d(12f).toFloat()); setOnClickListener { dlg.dismiss() } }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(6f) })
        dlg.setContentView(box)
        dlg.window?.apply { setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0)); setDimAmount(0.75f)
            val w = resources.displayMetrics.widthPixels; val h = resources.displayMetrics.heightPixels
            setLayout(minOf((w * 0.9).toInt(), d(620f)), minOf((h * 0.86).toInt(), d(140f) + parts.size * d(96f) + d(60f))) }
        dlg.show(); focusMe?.post { focusMe?.requestFocus() }
    }
    private fun refreshRows() { rows = gRows() }
    inner class GAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun getItemCount() = rows.size
        override fun onCreateViewHolder(p: ViewGroup, t: Int): RecyclerView.ViewHolder {
            val v = Ui.row(p.context).apply {
                isFocusable = true; isClickable = true; layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(Ui.dp(context, 12f), Ui.dp(context, 11f), Ui.dp(context, 12f), Ui.dp(context, 11f))
                addView(Ui.text(context, "", 18f).apply { id = 1 })
                addView(ImageView(context).apply { id = 4; visibility = View.GONE; scaleType = ImageView.ScaleType.CENTER_CROP; clipToOutline = true
                    background = Ui.round(0xFF1A1150.toInt(), Ui.dp(context, 26f).toFloat(), Ui.GOLD, Ui.dp(context, 2f)) }, LinearLayout.LayoutParams(Ui.dp(context, 52f), Ui.dp(context, 52f)))
                val col = Ui.row(context, true)
                col.addView(Ui.text(context, "", 16f, Color.WHITE, true).apply { id = 2; maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END; typeface = Ui.HEAVY })
                col.addView(Ui.text(context, "", 13f, 0xFFB9B3E0.toInt()).apply { id = 5; visibility = View.GONE })
                addView(col, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = Ui.dp(context, 10f) })
                addView(Ui.pill(context, "", Ui.GOLD).apply { id = 3 })
                layoutParams = RecyclerView.LayoutParams(-1, -2).apply { bottomMargin = Ui.dp(context, 6f) }
            }
            return object : RecyclerView.ViewHolder(v) {}
        }
        override fun onBindViewHolder(h: RecyclerView.ViewHolder, i: Int) {
            val r = rows.getOrNull(i) ?: return; val g = r.key; val n = r.n; val v = h.itemView as LinearLayout
            val isPar = g.startsWith("P:")
            v.findViewById<TextView>(1).text = when { isPar -> if (openParent == r.parent) "📂" else "📁"; r.child -> "   ▸"; else -> Repo.FLAGS[g] ?: if (section == "series" || section == "movies" || section == "radio") "📁" else "📺" }
            v.findViewById<TextView>(2).text = if (r.child) r.label else Ui.stretch(r.label, 7)
            v.findViewById<TextView>(3).text = n.toString()
            val av = v.findViewById<ImageView>(4); val sub = v.findViewById<TextView>(5)
            if (section == "radio" && !isPar) {   // طرب: singer photo + «N أغنية»
                v.findViewById<TextView>(1).visibility = View.GONE; av.visibility = View.VISIBLE
                val f = all.firstOrNull { it.group == g }; val pic = f?.let { it.logo.ifEmpty { YouTube.thumb(it.url) } }.orEmpty()
                if (pic.startsWith("http")) av.load(pic) { crossfade(false); size(160) } else av.setImageDrawable(null)
                sub.visibility = View.VISIBLE; sub.text = "$n أغنية • طرب"
                v.findViewById<TextView>(2).text = r.label.replace(RE_GRP, " ").trim()
            } else { v.findViewById<TextView>(1).visibility = View.VISIBLE; av.visibility = View.GONE; sub.visibility = View.GONE }
            val sel = if (isPar) Repo.groupLabel(v.context, curGroup).startsWith(r.parent + " / ") else g == curGroup
            if (isPar) { v.background = Ui.focusBg(v.context, if (sel) 0x44D9B44A else 0x0DFFFFFF, 0x66D9B44A, Ui.GOLD, Ui.dp(v.context, 12f).toFloat())
                v.setOnClickListener {
                    if (section == "series") { startActivity(android.content.Intent(this@ListActivity, SeriesActivity::class.java).putExtra("parent", r.parent)); return@setOnClickListener }   // 🎞 all parts merged
                    val parts = groups.filter { Repo.groupLabel(this@ListActivity, it.first).startsWith(r.parent + " / ") }
                    val pick = parts.firstOrNull { it.first == curGroup } ?: parts.firstOrNull() ?: return@setOnClickListener
                    openParent = r.parent; curGroup = pick.first; search.setText(""); refreshRows(); notifyDataSetChanged(); renderChannels(false); showParts()
                    partsBox.postDelayed({ partsList.getChildAt(1 + maxOf(0, parts.indexOf(pick)))?.requestFocus() }, 120) }
                v.setOnLongClickListener(null); return }
            v.background = Ui.focusBg(v.context, if (sel) 0x44D9B44A else 0x0DFFFFFF, 0x66D9B44A, Ui.GOLD, Ui.dp(v.context, 12f).toFloat())
            v.setOnClickListener { curGroup = g; search.setText("")
                if (section == "series") { startActivity(android.content.Intent(this@ListActivity, SeriesActivity::class.java).putExtra("group", g)); return@setOnClickListener }   // 🎞 merged series page
                if (section == "radio") { startActivity(android.content.Intent(this@ListActivity, AlbumActivity::class.java).putExtra("group", g)); return@setOnClickListener }   // 🎵 album page
                renderChannels(false); cGrid.postDelayed({ cGrid.getChildAt(0)?.requestFocus() }, 80) }
            v.setOnLongClickListener { groupMenu(g); true }
        }
    }

    private val CAP = 46f
    /** Short film name: «فيلم بخيت وعديلة كامل HD | عادل إمام» → «بخيت وعديلة». */
    private val ACTORS = listOf("عادل إمام","عادل امام","عادل أمام","الزعيم","محمد سعد","اللمبي","أحمد حلمي","احمد حلمي","محمد هنيدي","أحمد السقا","احمد السقا","أحمد مكي","احمد مكي","يسرا","ليلى علوي","ليلي علوي","شيريهان","شيرين","سعاد حسني","نور الشريف","محمود عبد العزيز","فريد شوقي","إسماعيل ياسين","اسماعيل ياسين","دريد لحام","ياسر العظمة","أيمن زيدان","باسم ياخور","عمرو دياب","هاني رمزي","كريم عبد العزيز","أحمد عز","احمد عز","منى زكي","نيللي كريم","هند صبري","لبلبة","سمير غانم","يونس شلبي","سعيد صالح","رشدي أباظة","رشدي اباظة","عبد الحليم حافظ","عبد الكريم حمدان","صباح فخري","أم كلثوم","ام كلثوم","فيروز","وديع الصافي","جورج وسوف","ميادة الحناوي","كاظم الساهر","محمد عبده","عمرو دياب","ناظم الغزالي","صباح","وردة","نجاة","عبد الوهاب","ملحم بركات","راغب علامة","وائل كفوري","نانسي عجرم","حسين الجسمي")
    // compiled once (was re-built for every card → slow scrolling)
    private val titleCache = HashMap<String, String>()
    private val reCache = HashMap<String, Regex>()
    private val RE_TAG = Regex("#\\S+"); private val RE_BR = Regex("\\([^)]*\\)|\\[[^]]*]")
    private val RE_SPLIT = Regex("\\s[|\\-–—:]\\s|\\||\\.\\.|…")
    private val RE_EN = Regex("(?i)\\b(full\\s*movie|hd|fhd|4k|1080p|720p|official)\\b")
    private val RE_AR = Regex("(فيلم|الفيلم|مسلسل|اغنية|أغنية|حفل|كليب|فيديو كليب|كامل|كاملة|كامله|بجودة\\s*عالية|جودة\\s*عالية|حصريا|حصرياً|بطولة|اونلاين)")
    private val RE_SYM = Regex("[^\\p{L}\\p{N}\\s]"); private val RE_WS = Regex("\\s+"); private val RE_GRP = Regex("\\s*(طرب|أغاني|اغاني|حفلات)\\s*")
    private fun namesRe(group: String): Regex = reCache.getOrPut(group) {
        val names = (listOf(group.trim(), group.replace(RE_GRP, " ").trim()) + ACTORS).filter { it.length > 2 }.distinct().sortedByDescending { it.length }
        // tolerant to spelling: ى/ي/ئ, ا/أ/إ/آ, ة/ه
        fun fuzzy(n: String) = n.map { ch -> when (ch) { 'ا','أ','إ','آ' -> "[اأإآ]"; 'ى','ي','ئ' -> "[ىيئ]"; 'ة','ه' -> "[ةه]"; ' ' -> "\\s+"; else -> Regex.escape(ch.toString()) } }.joinToString("")
        Regex("(^|\\s|و)(" + names.joinToString("|") { fuzzy(it) } + ")(?=\\s|$|[^\\p{L}])") }
    private fun shortTitle(n: String, group: String = ""): String = titleCache.getOrPut(group + "\u0001" + n) {
        val nr = namesRe(group)
        val stop = setOf("و","في","مع","من","عن","على","علي","الى","إلى","ضد","يا","بين")
        fun clean(seg: String): String {
            var t = seg.replace(nr, " ").replace(RE_TAG, " ").replace(RE_BR, " ")
            t = t.replace(RE_EN, " ").replace(RE_AR, " ").replace(RE_SYM, " ").replace(RE_WS, " ").trim()
            var w = t.split(" ").filter { it.isNotEmpty() && it != "و" }
            while (w.isNotEmpty() && w.first() in stop) w = w.drop(1)
            if (w.size > 3) w = w.take(3)
            while (w.size > 1 && w.last() in stop) w = w.dropLast(1)
            return w.joinToString(" ")
        }
        // «المطرب - عنوان الأغنية (حفل…)»: take the first part that is not just the artist's name
        n.replace(RE_BR, " ").split(RE_SPLIT).map { clean(it) }.firstOrNull { it.isNotEmpty() } ?: ""
    }
    inner class CAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        private val poster get() = section == "movies" || section == "series"
        private val txt get() = section == "radio"   // طرب: bold text cards, no pictures
        private val cs by lazy { Design.dbl(this@ListActivity, "cardScale", 1.0).toFloat() }
        override fun getItemCount() = shown.size
        override fun getItemId(position: Int) = shown[position].url.hashCode().toLong()
        override fun onCreateViewHolder(p: ViewGroup, t: Int): RecyclerView.ViewHolder {
            val ctx = p.context; val d = { f: Float -> Ui.dp(ctx, f) }
            val card = FrameLayout(ctx).apply {
                isFocusable = true; isClickable = true
                background = Ui.focusBg(ctx, 0x12FFFFFF, 0x33D9B44A, acc, d(14f).toFloat())
                // movies / series: square cards (height = width of one column)
                val cols = ((p as? RecyclerView)?.layoutManager as? GridLayoutManager)?.spanCount ?: 4
                val sq = if (p.width > 0) p.width / cols - d(12f) else d(160f)
                layoutParams = RecyclerView.LayoutParams(-1, if (poster) sq + d(CAP) else if (txt) d(66f) else d(215f * cs)).apply { setMargins(d(6f), d(6f), d(6f), d(6f)) }
                clipToOutline = true
            }
            val sqH = run { val cols = ((p as? RecyclerView)?.layoutManager as? GridLayoutManager)?.spanCount ?: 4; if (p.width > 0) p.width / cols - d(12f) else d(160f) }
            val imgH = if (poster) sqH else if (txt) 0 else d(125f * cs)
            val ini = Ui.text(ctx, "", 34f, Ui.GOLD, true).apply { id = 10; gravity = Gravity.CENTER }
            card.addView(ini, FrameLayout.LayoutParams(-1, imgH))
            // movies / series: big poster filling the card; channels: logo
            val img = ImageView(ctx).apply { id = 11
                if (poster) { scaleType = ImageView.ScaleType.CENTER_CROP; setPadding(0, 0, 0, 0) } else { scaleType = ImageView.ScaleType.FIT_CENTER; setPadding(d(18f), d(16f), d(18f), d(6f)) } }
            card.addView(img, FrameLayout.LayoutParams(-1, imgH))
            val bottom = (if (txt) Ui.row(ctx).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL } else Ui.row(ctx, true)).apply { gravity = Gravity.CENTER_VERTICAL or if (txt) Gravity.START else Gravity.CENTER_HORIZONTAL; setPadding(d(if (txt) 18f else 8f), 0, d(if (txt) 14f else 8f), 0)
                // films / series: the name sits UNDER the poster on a dark-gold strip, short and bold
                if (poster) background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFF1C1548.toInt(), 0xFF0B0828.toInt())) else if (!txt) setPadding(d(6f), 0, d(6f), d(8f)) }
            if (txt) bottom.addView(Ui.text(ctx, "", 22f, 0xFF4ADE80.toInt(), true).apply { id = 20; typeface = Ui.HEAVY; minWidth = d(44f) })
            if (txt) card.background = Ui.focusBg(ctx, 0xFF1E165A.toInt(), 0x66D9B44A, acc, d(14f).toFloat())
            bottom.addView(Ui.text(ctx, "", (if (poster) 18f else if (txt) 23f else Design.dbl(ctx, "nameSize", 17.0).toFloat()), if (poster || txt) 0xFFFFE7A3.toInt() else Color.WHITE, true).apply { id = 12; maxLines = if (poster || txt) 1 else 3; ellipsize = android.text.TextUtils.TruncateAt.END; gravity = if (txt) Gravity.START or Gravity.CENTER_VERTICAL else Gravity.CENTER; setLineSpacing(0f, 0.95f)
                if (poster) setShadowLayer(6f, 0f, 2f, 0xFF000000.toInt()); if (txt) setTextColor(Color.WHITE) })
            if (txt) {
                bottom.addView(Ui.text(ctx, "", 17f, 0xFF9CA3C7.toInt()).apply { id = 21; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = d(12f) })
                bottom.addView(Ui.text(ctx, "▶ تشغيل", 15f, 0xFF9CA3C7.toInt()).apply { id = 25 })
                bottom.addView(Ui.text(ctx, "🪕", 24f).apply { id = 23; setPadding(d(14f), 0, d(10f), 0) })
                bottom.addView(Ui.text(ctx, "ıllıllıIllıllı", 18f, 0x66D9B44A).apply { id = 22 })
                bottom.addView(Ui.text(ctx, "▶", 18f, Ui.GOLD, true).apply { id = 24; gravity = Gravity.CENTER; background = Ui.round(0x33FFFFFF, d(22f).toFloat()) }, LinearLayout.LayoutParams(d(44f), d(44f)).apply { marginStart = d(10f) })
            }
            val tags = Ui.row(ctx).apply { gravity = Gravity.CENTER; if (txt) visibility = View.GONE }
            tags.addView(Ui.pill(ctx, "", Ui.GOLD).apply { id = 13 })
            tags.addView(Ui.text(ctx, "", 11f, 0xFFFF5A6A.toInt(), true).apply { id = 14; visibility = View.GONE })   // «مباشر» removed
            tags.addView(Ui.text(ctx, "", 13f, Ui.GOLD).apply { id = 15 })
            bottom.addView(tags)
            card.addView(bottom, FrameLayout.LayoutParams(-1, if (poster) d(CAP) else if (txt) -1 else -2, if (txt) Gravity.CENTER else Gravity.BOTTOM))
            if (poster) card.addView(View(ctx).apply { setBackgroundColor(Ui.GOLD) }, FrameLayout.LayoutParams(-1, d(2f), Gravity.BOTTOM).apply { bottomMargin = d(CAP) })
            // red bar = how much of this film / episode was watched (continues from there)
            val bar = android.widget.LinearLayout(ctx).apply { id = 18; visibility = View.GONE; setBackgroundColor(0x66FFFFFF)
                addView(View(ctx).apply { id = 19; setBackgroundColor(0xFFE50914.toInt()) }, android.widget.LinearLayout.LayoutParams(0, -1, 0f))
                addView(View(ctx), android.widget.LinearLayout.LayoutParams(0, -1, 1f)) }
            card.addView(bar, FrameLayout.LayoutParams(-1, d(5f), Gravity.BOTTOM).apply { if (poster) bottomMargin = d(CAP) + d(2f) })
            card.addView(View(ctx).apply { id = 17; background = Ui.round(0xFF6B7280.toInt(), d(7f).toFloat(), 0xFF0B1020.toInt(), d(2f)) }, FrameLayout.LayoutParams(d(14f), d(14f), Gravity.TOP or Gravity.END).apply { setMargins(d(10f), d(10f), d(10f), d(10f)) })
            card.addView(Ui.text(ctx, "✔", 18f, Color.WHITE, true).apply { id = 16; gravity = Gravity.CENTER; visibility = View.GONE; background = Ui.round(0xFF22C55E.toInt(), d(14f).toFloat()) }, FrameLayout.LayoutParams(d(28f), d(28f), Gravity.TOP or Gravity.START).apply { setMargins(d(6f), d(6f), d(6f), d(6f)) })
            card.setOnFocusChangeListener { v, f -> v.animate().scaleX(if (f) 1.05f else 1f).scaleY(if (f) 1.05f else 1f).setDuration(70).start()
                // focused: the full name scrolls inside the card; unfocused: the short title
                v.findViewById<TextView>(12)?.let { tv -> val full = tv.getTag(R.id.tag_full) as? String; val short = tv.getTag(R.id.tag_short) as? String
                    if (full != null && short != null && full != short) { tv.text = if (f) full else short
                        tv.ellipsize = if (f) android.text.TextUtils.TruncateAt.MARQUEE else android.text.TextUtils.TruncateAt.END
                        tv.marqueeRepeatLimit = -1; tv.isSingleLine = f || tv.maxLines == 1; tv.isSelected = f } }; if (f) { val i = (v.tag as? Int) ?: return@setOnFocusChangeListener; shown.getOrNull(i)?.let { Repo.putStr(v.context, "lastUrl_$section", it.url); if (section != "radio") VInfo.show(this@ListActivity, it) } } }
            return object : RecyclerView.ViewHolder(card) {}
        }
        private fun bindPic(img: ImageView, ini: TextView, u: String) =
            img.load(u) { crossfade(false); size(if (section == "movies" || section == "series") 400 else 240); listener(onSuccess = { _, _ -> ini.visibility = View.INVISIBLE }, onError = { _, _ -> ini.visibility = View.VISIBLE }) }
        override fun onBindViewHolder(h: RecyclerView.ViewHolder, i: Int) {
            val c = shown[i]; val v = h.itemView; v.tag = i
            val ini = v.findViewById<TextView>(10); val img = v.findViewById<ImageView>(11)
            ini.text = if (section == "radio") "📻" else Ui.initials(c.clean); ini.visibility = View.VISIBLE
            // picture from the link; if missing, found automatically from the name
            if (txt) { img.setImageDrawable(null); img.visibility = View.GONE; ini.visibility = View.GONE } else img.visibility = View.VISIBLE
            val pic = if (txt) "" else c.logo.ifEmpty { Epg.item(c.url)?.optString("poster") ?: "" }.ifEmpty { YouTube.thumb(c.url) }.ifEmpty { Posters.get(this@ListActivity, c) { u -> img.post { if (v.tag == i) bindPic(img, ini, u) } } }
            if (pic.startsWith("http")) bindPic(img, ini, pic) else img.setImageDrawable(null)
            v.findViewById<TextView>(12).apply { val shortT: String = if (epMode) label(i, c) else if (section == "movies" || section == "radio") shortTitle(c.clean, Repo.groupLabel(this@ListActivity, c.group).substringAfter(" / ")).ifEmpty { if (section == "radio") "وصلة طربية" else c.clean } else label(i, c)
                setTag(R.id.tag_short, shortT); setTag(R.id.tag_full, c.clean); isSelected = false; ellipsize = android.text.TextUtils.TruncateAt.END
                text = if (epMode) label(i, c) else if (section == "movies" || section == "radio") shortTitle(c.clean, Repo.groupLabel(this@ListActivity, c.group).substringAfter(" / ")).ifEmpty { if (section == "radio") "وصلة طربية" else c.clean } else label(i, c); typeface = Ui.HEAVY }
            if (txt) {
                v.findViewById<TextView>(20)?.text = String.format(java.util.Locale.US, "%02d", i + 1)
                v.findViewById<TextView>(21)?.text = ""
                val playing = Repo.getStr(this@ListActivity, "lastPlayed") == c.url
                v.findViewById<TextView>(23)?.text = if (playing) "🟢" else "🪕"
                v.findViewById<TextView>(20)?.setTextColor(if (playing) 0xFF4ADE80.toInt() else Ui.GOLD)
                val fr2 = resumeFrac(c.url); v.findViewById<TextView>(25)?.text = if (fr2 > 0f) "⏵ أكمل ${(fr2 * 100).toInt()}%" else ""
            }
            val fr = if (section == "live") 0f else resumeFrac(c.url)
            v.findViewById<View>(18).visibility = if (fr > 0f) View.VISIBLE else View.GONE
            v.findViewById<View>(19).layoutParams = (v.findViewById<View>(19).layoutParams as android.widget.LinearLayout.LayoutParams).apply { weight = fr }
            (v.findViewById<View>(18) as android.widget.LinearLayout).weightSum = 1f
            v.findViewById<TextView>(13).visibility = View.GONE   // quality (1080p…) hidden on cards
            Ui.gone(v.findViewById(14), section != "live")
            v.findViewById<TextView>(15).text = if (c.url in favSet) " ★" else ""
            // link status dot: grey = checking, green = works, red = not answering (checked as each card appears)
            if ((section == "live" || section == "radio") && !c.url.contains("youtu") && !Facebook.isFb(c.url) && !c.url.startsWith("ytlist:") && LinkCheck.state(c.url) == null) LinkCheck.check(listOf(c.url)) { u -> runOnUiThread { val j = shown.indexOfFirst { it.url == u }; if (j >= 0) notifyItemChanged(j) } }
            v.findViewById<View>(17).apply { val st = LinkCheck.state(c.url); visibility = if (c.url.startsWith("xtseries:") || txt) View.GONE else View.VISIBLE
                background = Ui.round(when (st) { true -> 0xFF22C55E.toInt(); false -> 0xFFEF4444.toInt(); else -> 0xFF6B7280.toInt() }, Ui.dp(this@ListActivity, 7f).toFloat(), 0xFF0B1020.toInt(), Ui.dp(this@ListActivity, 2f)) }
            val on = sel?.contains(c.url) == true
            v.findViewById<TextView>(16).visibility = if (on) View.VISIBLE else View.GONE
            v.alpha = if (sel != null && !on) 0.6f else 1f
            v.setOnClickListener { val s = sel; if (s != null) { if (!s.add(c.url)) s.remove(c.url); selUpd() } else play(i) }
            v.setOnLongClickListener { if (sel != null) selMove() else if (globalSearch && (searchFilter == "yt" || searchFilter == "ytk")) ytMenu(i) else channelMenu(i); true }
        }
    }
}
