package site.kazzaz.sitr

import android.app.Activity
import android.app.AlertDialog
import android.app.KeyguardManager
import android.app.PictureInPictureParams
import android.app.role.RoleManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.text.TextUtils
import android.util.Rational
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.StorageController
import java.io.File
import kotlin.system.exitProcess

class MainActivity : Activity() {
    private val BG = Color.parseColor("#1D1429")
    private val CARD = Color.parseColor("#2F2242")
    private val INK = Color.parseColor("#EFE9F7")
    private val DIM = Color.parseColor("#B9AECB")
    private val MINT = Color.parseColor("#7FE3C4")

    val main = Handler(Looper.getMainLooper())
    lateinit var p: Prefs
    lateinit var runtime: GeckoRuntime
    lateinit var asks: Asks
    lateinit var downloads: Downloads
    /** Set before opening a picker or another app on the person's own tap, so the lock does not interrupt. */
    var leaving = false

    private val tabs = ArrayList<Tab>()
    private var cur: Tab? = null
    private var shown: Tab? = null
    private var pending: Pair<Tab, String>? = null
    private var locked = false
    private var asking = false
    private var full = false

    private lateinit var root: FrameLayout
    private lateinit var gecko: GeckoView
    private lateinit var homeView: ScrollView
    private lateinit var bar: LinearLayout
    private lateinit var url: EditText
    private lateinit var shield: TextView
    private lateinit var count: TextView
    private lateinit var prog: ProgressBar
    private lateinit var findBar: LinearLayout
    private lateinit var lockView: LinearLayout

    fun dp(v: Int) = (v * resources.displayMetrics.density + .5f).toInt()

    // ---------- lifecycle ----------
    override fun onCreate(b: Bundle?) {
        super.onCreate(null)
        p = Prefs(this); asks = Asks(this); downloads = Downloads(this)
        applySecure()
        Thread { File(cacheDir, "up").deleteRecursively() }.start()
        runtime = Engine.runtime(this, p)
        build()
        val go = { pending?.let { (t, u) -> pending = null; if (t in tabs) t.load(u) } }
        Engine.onReady = { main.post { go(); Unit } }
        Engine.onCounts = { main.post { cur?.let { refresh(it) } } }
        Engine.onPopup = { main.post {
            tabs.filter { it.fromPage && (it.url.isEmpty() || it.url == "about:blank") }.forEach { closeTab(it) }
            toast("حظر الدرع نافذة إعلانية")
        } }
        if (!Engine.ready) main.postDelayed({ go(); Unit }, 6000)
        val start = incoming(intent)
        select(newTab()); if (start != null) open(start)
        if (p.lock) lock()
    }

    override fun onNewIntent(i: Intent) {
        super.onNewIntent(i); setIntent(i)
        incoming(i)?.let { select(newTab()); open(it) }
    }

    private fun incoming(i: Intent?): String? = when (i?.action) {
        Intent.ACTION_VIEW -> i.dataString?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
        Intent.ACTION_SEND -> i.getStringExtra(Intent.EXTRA_TEXT)?.let { t -> Regex("https?://\\S+").find(t)?.value ?: Links.search(t.take(300), p) }
        else -> null
    }

    override fun onStop() {
        super.onStop()
        if (p.lock && !leaving && !asking && !isChangingConfigurations) lock()
    }
    override fun onResume() { super.onResume(); leaving = false; if (locked && !asking) unlock() }

    override fun onDestroy() {
        Engine.onReady = null; Engine.onPopup = null; Engine.onLists = null; Engine.onCounts = null
        gecko.releaseSession(); tabs.forEach { it.session.close() }
        super.onDestroy()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (full && !leaving && packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE))
            runCatching { enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()) }
    }

    private fun applySecure() {
        if (p.hideScreen) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    // ---------- lock ----------
    private fun lock() { locked = true; lockView.visibility = View.VISIBLE }
    private fun unlock() {
        val km = getSystemService(KeyguardManager::class.java)
        @Suppress("DEPRECATION") val i = km.createConfirmDeviceCredentialIntent("سِتر", "أكّد هويتك لفتح المتصفح")
        if (i == null) { locked = false; lockView.visibility = View.GONE; return }
        asking = true; startActivityForResult(i, REQ_LOCK)
    }

    override fun onActivityResult(req: Int, code: Int, data: Intent?) {
        super.onActivityResult(req, code, data)
        when (req) {
            REQ_LOCK -> { if (code == RESULT_OK) { locked = false; lockView.visibility = View.GONE; asking = false } else main.postDelayed({ asking = false }, 500) }
            Asks.REQ_FILE -> asks.onFiles(code, data)
        }
    }
    override fun onRequestPermissionsResult(req: Int, ps: Array<out String>, res: IntArray) { if (req == Asks.REQ_PERM) asks.onPermissionResult(res) }

    // ---------- views ----------
    private fun round(c: Int, r: Int) = GradientDrawable().apply { setColor(c); cornerRadius = dp(r).toFloat() }
    private fun press(c: Int, r: Int) = RippleDrawable(ColorStateList.valueOf(0x337FE3C4), round(c, r), round(Color.WHITE, r))
    private fun text(t: CharSequence, size: Float, c: Int = INK, bold: Boolean = false) = TextView(this).apply {
        text = t; textSize = size; setTextColor(c); if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private fun icon(res: Int, label: String, f: () -> Unit) = ImageView(this).apply {
        setImageResource(res); imageTintList = ColorStateList.valueOf(INK); contentDescription = label; tooltipText = label
        scaleType = ImageView.ScaleType.CENTER; background = press(Color.TRANSPARENT, 24); setOnClickListener { f() }
    }

    private fun build() {
        root = FrameLayout(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; setBackgroundColor(BG) }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val area = FrameLayout(this)
        gecko = GeckoView(this).apply { coverUntilFirstPaint(BG); layoutDirection = View.LAYOUT_DIRECTION_LTR }
        homeView = ScrollView(this).apply { setBackgroundColor(BG); isFillViewport = true }
        area.addView(gecko, -1, -1); area.addView(homeView, -1, -1)

        findBar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), dp(4), dp(4), dp(4)); visibility = View.GONE; setBackgroundColor(CARD) }
        val fe = EditText(this).apply { hint = "ابحث في الصفحة"; setHintTextColor(DIM); setTextColor(INK); background = null; isSingleLine = true; imeOptions = EditorInfo.IME_ACTION_SEARCH }
        fun find(flags: Int) { cur?.session?.finder?.find(fe.text.toString(), flags) }
        fe.setOnEditorActionListener { _, _, _ -> find(0); true }
        findBar.addView(fe, LinearLayout.LayoutParams(0, dp(48), 1f))
        findBar.addView(icon(R.drawable.i_fwd, "السابق") { find(GeckoSession.FINDER_FIND_BACKWARDS) }, dp(48), dp(48))
        findBar.addView(icon(R.drawable.i_back, "التالي") { find(0) }, dp(48), dp(48))
        findBar.addView(icon(R.drawable.i_stop, "إغلاق البحث") { closeFind() }, dp(48), dp(48))

        prog = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100; progressTintList = ColorStateList.valueOf(MINT); progressBackgroundTintList = ColorStateList.valueOf(BG) }

        bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(6), dp(4), dp(6), dp(6)); setBackgroundColor(BG) }
        shield = text("", 13f, MINT, true).apply {
            gravity = Gravity.CENTER; contentDescription = "الدرع"; background = press(Color.TRANSPARENT, 24)
            val d = getDrawable(R.drawable.i_shield)!!.mutate().apply { setTint(MINT); setBounds(0, 0, dp(22), dp(22)) }
            setCompoundDrawablesRelative(d, null, null, null); compoundDrawablePadding = dp(3); setPadding(dp(10), 0, dp(10), 0)
            setOnClickListener { shieldMenu() }
        }
        url = EditText(this).apply {
            hint = "ابحث أو اكتب عنواناً"; setHintTextColor(DIM); setTextColor(INK); textSize = 15.5f; isSingleLine = true
            background = round(CARD, 24); setPadding(dp(16), 0, dp(16), 0); setSelectAllOnFocus(true)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            // The keyboard is asked not to learn what is typed here.
            imeOptions = EditorInfo.IME_ACTION_GO or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            setOnEditorActionListener { v, id, e ->
                if (id == EditorInfo.IME_ACTION_GO || e?.keyCode == KeyEvent.KEYCODE_ENTER) {
                    val t = v.text.toString(); clearFocus(); hideKeys(); if (t.isNotBlank()) open(Links.fromInput(t, p)); true
                } else false
            }
            setOnFocusChangeListener { _, f -> if (f) { setText(cur?.takeUnless { it.home }?.url ?: ""); post { selectAll() } } else cur?.let { refresh(it) } }
        }
        count = text("1", 13f, INK, true).apply {
            gravity = Gravity.CENTER; contentDescription = "الصفحات المفتوحة"
            background = GradientDrawable().apply { setStroke(dp(2), INK); cornerRadius = dp(7).toFloat() }
        }
        val tabBtn = FrameLayout(this).apply { background = press(Color.TRANSPARENT, 24); addView(count, FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER)); setOnClickListener { tabsMenu() } }
        bar.addView(shield, -2, dp(48))
        bar.addView(url, LinearLayout.LayoutParams(0, dp(46), 1f))
        bar.addView(tabBtn, dp(46), dp(48))
        bar.addView(icon(R.drawable.i_more, "القائمة") { menu() }, dp(42), dp(48))

        col.addView(area, LinearLayout.LayoutParams(-1, 0, 1f))
        col.addView(findBar, -1, -2); col.addView(prog, -1, dp(3)); col.addView(bar, -1, -2)
        root.addView(col, -1, -1)

        lockView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setBackgroundColor(BG); visibility = View.GONE; isClickable = true
            addView(ImageView(context).apply { setImageResource(R.drawable.ic_eye) }, dp(150), dp(150))
            addView(text("سِتر مقفل", 22f, INK, true).apply { gravity = Gravity.CENTER })
            addView(text("فتح القفل", 16f, BG, true).apply { gravity = Gravity.CENTER; background = press(MINT, 26); setOnClickListener { if (!asking) unlock() } },
                LinearLayout.LayoutParams(dp(180), dp(52)).apply { topMargin = dp(24) })
        }
        root.addView(lockView, -1, -1)
        setContentView(root)
    }

    private fun buildHome() {
        val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(22), dp(20), dp(22), dp(20)); gravity = Gravity.CENTER_HORIZONTAL }
        c.addView(ImageView(this).apply { setImageResource(R.drawable.ic_eye) }, dp(132), dp(112))
        c.addView(text("سِتر", 40f, INK, true).apply { gravity = Gravity.CENTER })
        val state = when {
            p.private && p.google -> "لا سجلّ على هاتفك، ولا جوجل في الصفحات"
            p.private -> "لا سجلّ على هاتفك"
            else -> "تسجيلات الدخول محفوظة على هاتفك"
        }
        c.addView(text(state, 15f, DIM).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4); bottomMargin = dp(26) })
        c.addView(text("ابحث عبر ${p.engine} أو اكتب عنواناً", 16f, DIM).apply {
            gravity = Gravity.CENTER_VERTICAL; background = press(CARD, 28); setPadding(dp(20), 0, dp(20), 0)
            setOnClickListener { url.requestFocus(); getSystemService(InputMethodManager::class.java).showSoftInput(url, 0) }
        }, LinearLayout.LayoutParams(-1, dp(56)).apply { bottomMargin = dp(26) })
        val cols = if (resources.configuration.screenWidthDp >= 600) 6 else 4
        val g = GridLayout(this).apply { columnCount = cols }
        fun tile(letter: String, name: String, f: () -> Unit, long: (() -> Unit)?) {
            val t = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; background = press(Color.TRANSPARENT, 16); setPadding(0, dp(8), 0, dp(8))
                addView(text(letter, 21f, MINT, true).apply { gravity = Gravity.CENTER; background = round(CARD, 18) }, dp(56), dp(56))
                addView(text(name, 13f).apply { gravity = Gravity.CENTER; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(dp(2), dp(6), dp(2), 0) }, -1, -2)
                setOnClickListener { f() }; long?.let { l -> setOnLongClickListener { l(); true } }
            }
            g.addView(t, GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f)).apply { width = 0 })
        }
        val marks = p.marks
        marks.forEachIndexed { i, m -> tile(m.title.trim().take(1).uppercase(), m.title, { open(m.url) }) { markMenu(i) } }
        tile("+", "إضافة", { editMark(null) }, null)
        repeat((cols - (marks.size + 1) % cols) % cols) {
            g.addView(View(this), GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f)).apply { width = 0; height = 1 })
        }
        c.addView(g, -1, -2)
        homeView.removeAllViews(); homeView.addView(c, -1, -2)
    }

    // ---------- tabs ----------
    private fun newTab(open: Boolean = true): Tab = Tab(this, p).also { tabs.add(it); if (open) it.session.open(runtime) }
    /** Gecko opens this session itself, so it must be handed over closed. */
    fun newTabForPage(): Tab = newTab(false).also { t -> t.home = false; t.fromPage = true; main.post { if (t in tabs) select(t) } }

    private fun select(t: Tab) {
        if (full) cur?.session?.exitFullScreen()
        cur = t; closeFind(); refresh(t)
    }

    fun closeTab(t: Tab) {
        val i = tabs.indexOf(t); if (i < 0) return
        if (shown === t) { gecko.releaseSession(); shown = null }
        tabs.removeAt(i); t.session.close()
        if (cur === t || tabs.isEmpty()) select(tabs.getOrNull(minOf(i, tabs.size - 1)) ?: newTab()) else cur?.let { refresh(it) }
    }

    fun revive(t: Tab) {
        if (t !in tabs) return
        val u = t.url
        if (!t.session.isOpen) t.session.open(runtime)
        if (u.startsWith("http")) t.session.loadUri(u)
    }

    private fun open(u: String) {
        val t = cur ?: return
        if (p.google && Links.isGoogle(Links.host(u)) && Links.rewrite(u, p) == null) { askGoogle(t, u); return }
        t.home = false; t.url = u
        if (Engine.ready) t.load(u) else pending = t to u // Never load a page before the shield is up.
        refresh(t)
    }

    fun refresh(t: Tab) {
        if (t !== cur) { count.text = tabs.size.toString(); return }
        if (t.home) { if (homeView.visibility != View.VISIBLE || homeView.childCount == 0) buildHome(); homeView.visibility = View.VISIBLE }
        else homeView.visibility = View.GONE
        if (shown !== t && t.session.isOpen) {
            shown?.session?.setActive(false); gecko.releaseSession(); gecko.setSession(t.session); t.session.setActive(true); shown = t
        }
        if (!url.hasFocus()) url.setText(if (t.home) "" else when {
            t.onInstance -> "يوتيوب عبر وسيط"
            t.url.startsWith("data:") || t.url.startsWith("about:") -> t.title
            t.url.startsWith("http:") -> "غير مشفّر · " + t.host
            else -> t.host
        })
        val n = if (t.home) 0 else Engine.blocked(t.host)
        shield.text = if (n > 0) (if (n > 99) "99+" else n.toString()) else ""
        shield.alpha = if (t.host in p.allow) .4f else 1f
        count.text = tabs.size.toString()
        prog.progress = t.progress; prog.visibility = if (t.loading && !t.home) View.VISIBLE else View.INVISIBLE
    }

    fun fullScreen(on: Boolean) {
        full = on
        bar.visibility = if (on) View.GONE else View.VISIBLE; prog.visibility = if (on) View.GONE else View.INVISIBLE
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = if (on) View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY else 0
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onConfigurationChanged(c: Configuration) { super.onConfigurationChanged(c); if (cur?.home == true) buildHome() }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        val t = cur
        when {
            locked -> moveTaskToBack(true)
            full -> t?.session?.exitFullScreen()
            url.hasFocus() -> { url.clearFocus(); hideKeys() }
            findBar.visibility == View.VISIBLE -> closeFind()
            t == null -> finish()
            t.home -> if (t.url.isNotEmpty()) { t.home = false; refresh(t) } else if (tabs.size > 1) closeTab(t) else moveTaskToBack(true)
            t.canBack -> t.session.goBack()
            t.fromPage && tabs.size > 1 -> closeTab(t)
            else -> goHome(t)
        }
    }

    private fun goHome(t: Tab) {
        // A fresh session, so the page really stops instead of playing behind the home screen.
        val i = tabs.indexOf(t); if (i < 0) return
        val n = Tab(this, p); n.session.open(runtime); tabs[i] = n
        if (shown === t) { gecko.releaseSession(); shown = null }
        t.session.close(); select(n)
    }

    private fun hideKeys() { getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(root.windowToken, 0); root.requestFocus() }
    private fun closeFind() { if (findBar.visibility == View.VISIBLE) { findBar.visibility = View.GONE; cur?.session?.finder?.clear(); hideKeys() } }

    // ---------- dialogs ----------
    fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()

    fun confirm(title: String, msg: String?, yes: String, no: String, f: (Boolean) -> Unit) {
        var done = false
        val d = AlertDialog.Builder(this).setTitle(title).setMessage(msg)
            .setPositiveButton(yes) { _, _ -> if (!done) { done = true; f(true) } }.setNegativeButton(no, null).create()
        d.setOnDismissListener { if (!done) { done = true; f(false) } }
        d.show()
    }

    private fun list(title: String?, rows: List<Pair<String, () -> Unit>>) {
        AlertDialog.Builder(this).setTitle(title).setItems(rows.map { it.first }.toTypedArray<CharSequence>()) { _, i -> rows[i].second() }.show()
    }

    fun askGoogle(t: Tab, u: String) = confirm("هذه صفحة من جوجل", "إذا فتحتها سترى جوجل عنوان اتصالك وما تفعله داخلها.", "فتح هذه المرة", "عدم الفتح") {
        if (it && t in tabs) { t.opened.add(Links.host(u)); t.opened.add("accounts.google.com"); t.load(u); refresh(t) }
        else if (t.url == u && !t.canBack && t in tabs) goHome(t)
    }

    fun openExternal(u: String, t: Tab) = main.post {
        val i = runCatching { Intent.parseUri(u, Intent.URI_INTENT_SCHEME) }.getOrNull() ?: return@post
        i.addCategory(Intent.CATEGORY_BROWSABLE); i.component = null; i.selector = null
        i.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        val back = i.getStringExtra("browser_fallback_url")?.takeIf { it.startsWith("https://") }
        confirm("فتح تطبيق آخر؟", "تريد هذه الصفحة فتح تطبيق خارج سِتر.", "فتح", "بقاء هنا") { yes ->
            if (yes) { leaving = true; try { startActivity(i) } catch (e: Exception) { if (back != null) t.load(back) else toast("لا يوجد تطبيق يفتح هذا الرابط") } }
        }
    }.let { }

    fun linkMenu(link: String?, src: String?) {
        val r = ArrayList<Pair<String, () -> Unit>>()
        link?.takeIf { it.startsWith("http") }?.let { l ->
            r += "فتح في صفحة جديدة" to { select(newTab()); open(l) }
            r += "نسخ الرابط" to { copy(l) }
            r += "مشاركة الرابط" to { share(l) }
        }
        src?.takeIf { it.startsWith("http") }?.let { s ->
            r += "فتح الصورة أو الفيديو في صفحة جديدة" to { select(newTab()); open(s) }
            r += "نسخ رابط الصورة أو الفيديو" to { copy(s) }
        }
        val ad = src ?: link
        if (ad != null && ad.startsWith("http")) r += "حظر هذا الإعلان" to { blockAd(src, link) }
        if (r.isNotEmpty()) list(null, r)
    }

    /** Blocks the outside company behind an advert, or just this one picture when it comes from the site itself. */
    private fun blockAd(src: String?, link: String?) {
        val t = cur ?: return
        fun outside(u: String?) = u?.takeIf { it.startsWith("http") }?.let { Links.host(it) }?.takeIf { it.isNotEmpty() && it != t.host && !t.host.endsWith(".$it") && !it.endsWith("." + t.host) }
        val hosts = listOfNotNull(outside(src), outside(link)).distinct()
        val what = hosts.ifEmpty { listOf((src ?: link)!!.substringBefore('?').substringBefore('#')) }
        confirm("حظر هذا الإعلان؟", "لن يُحمّل بعد الآن في أي صفحة:\n" + what.joinToString("\n") + "\n\nيمكنك التراجع من الإعدادات.", "حظر", "إلغاء") {
            if (it) { what.forEach { x -> p.setMine(x, true) }; Engine.push(p); t.session.reload() }
        }
    }

    private fun mineMenu() {
        val rows = listOf<Pair<String, () -> Unit>>("إضافة موقع" to {
            input("حظر موقع", listOf("مثال: ads.example.com" to ""), "يُمنع تحميله داخل كل الصفحات.") { (v) ->
                val h = Links.host(if (v.contains("://")) v else "https://$v")
                if (h.contains('.')) { p.setMine(h, true); Engine.push(p); toast("حُظر $h") } else toast("اكتب عنوان موقع صحيحاً")
            }
        }) + p.mine.sorted().map { x -> x to { confirm("إلغاء حظره؟", x, "إلغاء الحظر", "إبقاؤه") { if (it) { p.setMine(x, false); Engine.push(p) } }; Unit } }
        list("مواقع حظرتها بنفسي", rows)
    }

    private fun listDate() = if (Engine.lists == 0L) "غير معروف" else android.text.format.DateFormat.getDateFormat(this).format(java.util.Date(Engine.lists))

    private fun copy(s: String) { getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("رابط", s)); toast("نُسخ الرابط") }
    private fun share(s: String) { leaving = true; startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, s), null)) }

    private fun tabsMenu() {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(dp(12), dp(8), dp(12), 0) }
        val d = AlertDialog.Builder(this).setTitle("الصفحات المفتوحة").setView(ScrollView(this).apply { addView(col) })
            .setPositiveButton("صفحة جديدة") { _, _ -> select(newTab()) }.setNegativeButton("إغلاق الكل") { _, _ -> closeAll() }.create()
        tabs.toList().forEach { t ->
            val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; background = press(if (t === cur) CARD else Color.TRANSPARENT, 14); setPadding(dp(14), 0, 0, 0); setOnClickListener { d.dismiss(); select(t) } }
            row.addView(text(if (t.home) "الرئيسية" else t.title.ifBlank { t.host }, 16f).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(icon(R.drawable.i_stop, "إغلاق الصفحة") { col.removeView(row); closeTab(t); if (col.childCount == 0) d.dismiss() }, dp(48), dp(52))
            col.addView(row, -1, dp(54))
        }
        d.show()
    }

    private fun closeAll() {
        gecko.releaseSession(); shown = null; cur = null
        tabs.forEach { it.session.close() }; tabs.clear(); select(newTab())
    }

    private fun wipe() {
        closeAll(); Engine.clearReport()
        runtime.storageController.clearData(StorageController.ClearFlags.ALL).accept({ toast("مُحي كل شيء") }, { toast("تعذّر المحو، أعد المحاولة") })
    }

    private fun shieldMenu() {
        val t = cur ?: return
        if (t.home) { settings(); return }
        val h = t.host; val off = h in p.allow
        AlertDialog.Builder(this).setTitle(h.ifEmpty { "الدرع" })
            .setMessage(if (off) "الدرع متوقف في هذا الموقع." else "مُنع ${Engine.blocked(h)} من طلبات الإعلانات والتتبع وجوجل في هذه الصفحة.\n\nإذا لم تعمل الصفحة، أوقف الدرع لهذا الموقع فقط.")
            .setPositiveButton(if (off) "تشغيل الدرع" else "إيقاف لهذا الموقع") { _, _ -> p.setAllow(h, !off); Engine.push(p); t.session.reload(); refresh(t) }
            .setNeutralButton("شرح الموقع") { _, _ -> explain(h) }
            .setNegativeButton("إغلاق", null).show()
    }

    private fun menu() {
        val t = cur ?: return
        val r = ArrayList<Pair<String, () -> Unit>>()
        r += "صفحة جديدة" to { select(newTab()) }
        if (!t.home) {
            r += (if (t.loading) "إيقاف التحميل" else "تحديث") to { if (t.loading) t.session.stop() else t.session.reload() }
            if (t.canFwd) r += "الأمام" to { t.session.goForward() }
            r += "الرئيسية" to { goHome(t) }
            if (t.onInstance || (p.ytProxy && Links.isYoutube(t.host))) {
                r += "وسيط يوتيوب آخر" to { nextInstance(t) }
                r += "فتح هذا الفيديو من يوتيوب مباشرة" to { directYoutube(t) }
            }
            r += "إضافة إلى الرئيسية" to { p.marks = p.marks + Mark(t.title.ifBlank { t.host }.take(40), t.url); toast("أُضيف إلى الرئيسية") }
            r += "بحث في الصفحة" to { findBar.visibility = View.VISIBLE; findBar.getChildAt(0).requestFocus(); getSystemService(InputMethodManager::class.java).showSoftInput(findBar.getChildAt(0), 0); Unit }
            r += (if (t.desktop) "نسخة الجوال" else "نسخة الكمبيوتر") to {
                t.desktop = !t.desktop
                t.session.settings.userAgentMode = if (t.desktop) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
                t.session.settings.viewportMode = if (t.desktop) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP else GeckoSessionSettings.VIEWPORT_MODE_MOBILE
                t.session.reload()
            }
            r += "مشاركة" to { share(t.url) }
        }
        r += "عرض على التلفاز" to { tvMenu() }
        r += "المواقع المحظورة" to { blockedSites() }
        r += "تقرير المواقع" to { reports() }
        r += "التنزيلات" to { downloads.show() }
        r += "محو كل شيء الآن" to { confirm("محو كل شيء؟", "تُغلق كل الصفحات وتُمحى تسجيلات الدخول وملفات الارتباط والذاكرة المؤقتة وتقرير المواقع. تبقى مواقع الرئيسية والملفات المنزّلة.", "محو", "إلغاء") { if (it) wipe() } }
        r += "الإعدادات" to { settings() }
        list(null, r)
    }

    // ---------- television ----------
    private fun tvMenu() {
        val t = cur ?: return
        val v = if (t.home) emptyList() else Engine.videosOn(t.host)
        val r = ArrayList<Pair<String, () -> Unit>>()
        v.forEachIndexed { i, u -> r += (if (v.size == 1) "إرسال الفيديو إلى التلفاز" else "إرسال الفيديو ${i + 1} (${Links.host(u)})") to { findTv(u, t.title) } }
        r += "عرض شاشة الهاتف كاملة" to { mirror() }
        list(if (v.isEmpty()) "شغّل الفيديو في الصفحة أولاً لإرساله وحده" else "عرض على التلفاز", r)
    }

    private fun mirror() {
        if (p.hideScreen) { toast("أوقف «إخفاء الشاشة» من الإعدادات أولاً، وإلا ظهرت الشاشة سوداء على التلفاز"); return }
        leaving = true
        for (a in listOf("com.samsung.wfd.LAUNCH_WFD_PICKER_DLG", "android.settings.WIFI_DISPLAY_SETTINGS", Settings.ACTION_CAST_SETTINGS))
            if (runCatching { startActivity(Intent(a)) }.isSuccess) return
        leaving = false; toast("لم أجد خاصية عرض الشاشة. افتح Smart View من لوحة الإعدادات السريعة.")
    }

    private fun tv(): Tv? {
        val cm = getSystemService(android.net.ConnectivityManager::class.java)
        @Suppress("DEPRECATION")
        val n = cm.allNetworks.firstOrNull { x -> cm.getNetworkCapabilities(x)?.let {
            (it.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) || it.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET)) && !it.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN) } == true } ?: return null
        return Tv({ n.bindSocket(it) }, { n.openConnection(it, java.net.Proxy.NO_PROXY) })
    }

    private fun findTv(u: String, title: String) {
        val tv = tv() ?: run { toast("وصّل هاتفك بشبكة Wi-Fi نفسها المتصل بها التلفاز"); return }
        val wait = AlertDialog.Builder(this).setMessage("أبحث عن التلفاز…").setNegativeButton("إلغاء", null).show()
        Thread {
            val found = runCatching { tv.find() }.getOrDefault(emptyList())
            main.post {
                if (isDestroyed || !wait.isShowing) return@post
                wait.dismiss()
                if (found.isEmpty()) confirm("لم أجد تلفازاً", "تأكد أن التلفاز مفتوح وعلى شبكة Wi-Fi نفسها، أو اعرض شاشة الهاتف كاملة.", "عرض الشاشة", "إغلاق") { if (it) mirror() }
                else list("اختر التلفاز", found.map { d -> d.name to { sendTv(tv, d, u, title) } })
            }
        }.start()
    }

    private fun onTv(work: () -> Unit, bad: String, ok: () -> Unit = {}) = Thread {
        val e = runCatching(work).isFailure
        main.post { if (!isDestroyed) { if (e) toast(bad) else ok() } }
    }.start()

    private fun sendTv(tv: Tv, d: Tv.Device, u: String, title: String) {
        toast("أرسل الفيديو إلى ${d.name}")
        onTv({ tv.play(d, u, title.ifBlank { "سِتر" }) }, "رفض التلفاز هذا الفيديو. جرّب عرض شاشة الهاتف كاملة.") { remote(tv, d) }
    }

    private fun remote(tv: Tv, d: Tv.Device) {
        val r = AlertDialog.Builder(this).setTitle(d.name).setMessage("أُرسل الفيديو إلى التلفاز.")
            .setPositiveButton("تشغيل", null).setNeutralButton("إيقاف مؤقت", null).setNegativeButton("إنهاء العرض", null).show()
        val bad = "لم يستجب التلفاز"
        r.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { onTv({ tv.resume(d) }, bad) }
        r.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener { onTv({ tv.pause(d) }, bad) }
        r.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener { onTv({ tv.stop(d) }, bad); r.dismiss() }
    }

    // ---------- site report ----------
    private fun page(title: String, fill: LinearLayout.(AlertDialog) -> Unit) {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(dp(22), dp(10), dp(22), dp(24)) }
        val d = AlertDialog.Builder(this, android.R.style.Theme_Material_NoActionBar).setView(ScrollView(this).apply { setBackgroundColor(BG); addView(col) }).create()
        col.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(icon(R.drawable.i_fwd, "رجوع") { d.dismiss() }, dp(48), dp(48))
            addView(this@MainActivity.text(title, 23f, INK, true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        }, -1, -2)
        col.fill(d)
        d.show(); d.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        if (p.hideScreen) d.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    private fun LinearLayout.line(t: CharSequence, size: Float = 15.5f, c: Int = INK, bold: Boolean = false, top: Int = 0) =
        addView(this@MainActivity.text(t, size, c, bold).apply { setLineSpacing(0f, 1.15f) }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) })

    private fun name(h: String) = if (p.instances.any { Links.host(it) == h }) "وسيط يوتيوب ($h)" else h

    private fun reports() = page("تقرير المواقع") { d ->
        val sites = Report.sites()
        if (sites.isEmpty()) { line("لم تفتح أي موقع بعد. افتح موقعاً ثم عد إلى هنا لترى من حاول تتبّعك فيه.", 16f, DIM, top = 12); return@page }
        line("${sites.size} من المواقع، ومُنع فيها ${sites.sumOf { it.blockedTotal }} من الطلبات. يبقى التقرير حتى تغلق سِتر أو تمسحه.", 14.5f, DIM, top = 4)
        sites.forEach { s ->
            val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL; background = press(CARD, 16); setPadding(dp(16), dp(12), dp(16), dp(12)); setOnClickListener { explain(s.host) } }
            row.line(name(s.host), 17f, INK, true)
            if (s.title.isNotBlank()) row.addView(this@MainActivity.text(s.title, 13.5f, DIM).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
            row.line(Report.summary(s), 14f, MINT, top = 4)
            addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        }
        addView(this@MainActivity.text("مسح التقرير", 16f, INK, true).apply { gravity = Gravity.CENTER; background = press(Color.TRANSPARENT, 24); setOnClickListener { Engine.clearReport(); d.dismiss(); toast("مُسح التقرير") } },
            LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(16) })
    }

    private fun blockedSites() = page("المواقع المحظورة") { _ ->
        val m = Report.blockedHosts()
        if (m.isEmpty()) { line("لم يحظر الدرع شيئاً بعد. افتح موقعاً ثم عد إلى هنا.", 16f, DIM, top = 12); return@page }
        line("حظر الدرع ${m.size} من المواقع الخفية التي حاولت صفحاتك الاتصال بها. الرقم بجانب كل اسم هو عدد المحاولات.", 14.5f, DIM, top = 4)
        Trackers.group(m).forEach { g ->
            val box = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL; background = round(CARD, 16); setPadding(dp(16), dp(12), dp(16), dp(12)) }
            box.line(g.name + "  ×" + g.count, 17f, INK, true)
            box.line(g.what, 14.5f, DIM, top = 2)
            box.line(g.hosts.joinToString("\n") { it + "  ×" + m[it] }, 14f, MINT, top = 6)
            val on = Report.seenOn(g.hosts)
            box.line("ظهر في: " + on.take(5).joinToString("، ") + if (on.size > 5) " و${on.size - 5} غيرها" else "", 13.5f, DIM, top = 6)
            addView(box, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        }
    }

    private fun explain(h: String) = page(name(h)) { _ ->
        val s = Report.site(h) ?: run { line("لا توجد معلومات عن هذا الموقع بعد. حدّث الصفحة ثم حاول مرة أخرى.", 16f, DIM, top = 12); return@page }
        if (s.title.isNotBlank()) line(s.title, 15f, DIM)
        val clock = android.text.format.DateFormat.getTimeFormat(this@MainActivity)
        line("فتحت منه ${s.pages} صفحة، آخرها ${clock.format(java.util.Date(s.last))}.", 15f, DIM, top = 4)
        line("الخلاصة", 15f, MINT, true, 20); line(Report.verdict(s, h in p.allow), 16.5f, top = 4)
        line("الاتصال", 15f, MINT, true, 20)
        line(if (s.secure) "مشفّر: مزوّد الإنترنت قد يعرف اسم الموقع، لكنه لا يرى ما تقرؤه أو تكتبه فيه." else "غير مشفّر: من على الشبكة نفسها يستطيع قراءة ما تفتحه. لا تكتب فيه كلمة مرور أو بيانات بطاقة.", 15.5f, top = 4)
        fun group(title: String, sub: String, m: Map<String, Int>, blocked: Boolean) {
            if (m.isEmpty()) return
            line(title, 15f, MINT, true, 20); line(sub, 14f, DIM, top = 2)
            Trackers.group(m, blocked).forEach { g ->
                line(g.name + "  ×" + g.count, 16.5f, INK, true, 12)
                line(g.what, 14.5f, DIM)
                line(g.hosts.take(4).joinToString("\n") + if (g.hosts.size > 4) "\nو${g.hosts.size - 4} غيرها" else "", 12.5f, DIM)
            }
        }
        group("مَن مُنع", "حاول الموقع الاتصال بهم من هاتفك، فأوقفهم الدرع.", s.blocked, true)
        group("جهات أخرى سُمح لها", "ليست في قائمة المنع. قد يحتاجها الموقع ليعمل، وهي ترى عنوان اتصالك.", s.allowed, false)
    }

    // ---------- YouTube ----------
    /** A mediator failed: move to the next one by itself, and ask only when all have been tried. */
    fun instanceFailed(t: Tab, u: String) {
        if (t !in tabs) return
        t.url = u
        if (t.tries < p.instances.size - 1) { t.tries++; nextInstance(t) }
        else { t.tries = 0; if (t === cur) directYoutube(t, "كل الوسطاء لا يعملون الآن") }
    }

    private fun nextInstance(t: Tab) {
        val old = p.instances.firstOrNull { t.url.startsWith(it) } ?: p.instance
        p.inst = p.instances.indexOf(p.instance) + 1
        Engine.push(p); toast("الوسيط الآن: " + Links.host(p.instance))
        t.load(if (t.url.startsWith(old)) p.instance + t.url.removePrefix(old) else t.url); refresh(t)
    }

    private fun directYoutube(t: Tab, title: String = "فتح يوتيوب مباشرة؟") = confirm(title, "سترى جوجل عنوان اتصالك والفيديو الذي تشاهده. لن يرتبط ذلك بحساب ما لم تسجّل الدخول. يتوقف الوسيط حتى تعيده من الإعدادات.", "فتح مباشرة", "إلغاء") {
        if (it) {
            val u = Uri.parse(t.url); val v = u.getQueryParameter("v")
            p.ytProxy = false; Engine.push(p)
            t.load(if (v != null) "https://www.youtube.com/watch?v=" + Uri.encode(v) else "https://www.youtube.com/"); refresh(t)
        }
    }

    // ---------- bookmarks ----------
    private fun markMenu(i: Int) { val m = p.marks[i]; list(m.title, listOf("تعديل" to { editMark(i) }, "حذف" to { p.marks = p.marks.filterIndexed { k, _ -> k != i }; buildHome() })) }
    private fun editMark(i: Int?) {
        val m = i?.let { p.marks[it] }
        input(if (m == null) "إضافة موقع" else "تعديل الموقع", listOf("الاسم" to (m?.title ?: ""), "العنوان" to (m?.url ?: ""))) { (n, u) ->
            if (u.isBlank()) return@input
            val x = Links.fromInput(u, p); val nm = Mark(n.ifBlank { Links.host(x) }, x)
            p.marks = if (i == null) p.marks + nm else p.marks.mapIndexed { k, o -> if (k == i) nm else o }
            buildHome()
        }
    }

    private fun input(title: String, f: List<Pair<String, String>>, msg: String? = null, ok: (List<String>) -> Unit) {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(22), dp(8), dp(22), 0) }
        val es = f.map { (h, v) -> EditText(this).apply { hint = h; setText(v); isSingleLine = true; imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING; col.addView(this, -1, dp(54)) } }
        AlertDialog.Builder(this).setTitle(title).setMessage(msg).setView(col).setPositiveButton("حفظ") { _, _ -> ok(es.map { it.text.toString().trim() }) }.setNegativeButton("إلغاء", null).show()
    }

    // ---------- settings ----------
    private fun settings() {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(dp(22), dp(10), dp(22), dp(10)) }
        val d = AlertDialog.Builder(this, android.R.style.Theme_Material_NoActionBar).setView(ScrollView(this).apply { setBackgroundColor(BG); addView(col) }).create()
        fun head(t: String) = col.addView(text(t, 14f, MINT, true), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(22); bottomMargin = dp(4) })
        fun sw(t: String, sub: String, v: Boolean, f: (Boolean) -> Unit) {
            val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(10), 0, dp(10)); isFocusable = true }
            val tx = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; addView(text(t, 17f)); addView(text(sub, 13.5f, DIM)) }
            val s = Switch(this).apply { isChecked = v; contentDescription = t; setOnCheckedChangeListener { _, x -> f(x) } }
            row.addView(tx, LinearLayout.LayoutParams(0, -2, 1f)); row.addView(s); row.setOnClickListener { s.toggle() }
            col.addView(row, -1, -2)
        }
        fun go(t: String, sub: String, f: (TextView) -> Unit) {
            val s = text(sub, 13.5f, DIM)
            col.addView(LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(10), 0, dp(10)); background = press(Color.TRANSPARENT, 8); addView(text(t, 17f)); addView(s); setOnClickListener { f(s) } }, -1, -2)
        }
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        top.addView(icon(R.drawable.i_fwd, "رجوع") { d.dismiss() }, dp(48), dp(48)); top.addView(text("الإعدادات", 24f, INK, true))
        col.addView(top)

        head("الدرع")
        sw("منع الإعلانات والتتبع", "الإعلانات ومربعاتها والنوافذ الإعلانية، مع قوائم عربية وتركية", p.ads) { p.ads = it; Engine.push(p); cur?.takeUnless { t -> t.home }?.session?.reload() }
        go("تحديث قوائم الإعلانات", "آخر تحديث: ${listDate()}. تتحدث وحدها كل أسبوع.") { s ->
            s.text = "جارٍ التحديث…"
            Engine.onLists = { bad -> main.post { s.text = if (bad) "تعذّر التحديث. تأكد من اتصالك ثم اضغط مجدداً." else "تم التحديث: ${listDate()}" } }
            Engine.refreshLists()
        }
        go("مواقع حظرتها بنفسي", "أضف موقعاً أو ألغِ حظره. لحظر إعلان، اضغط عليه مطوّلاً.") { mineMenu() }
        sw("منع جوجل", "يمنع طلبات جوجل المخفية داخل المواقع. قد يعطّل التحقق «أنا لست روبوتاً».", p.google) { p.google = it; Engine.push(p) }

        head("يوتيوب")
        sw("المشاهدة عبر وسيط", "ترى جوجل خادم الوسيط بدل هاتفك. صاحب الوسيط يستطيع معرفة ما تشاهده.", p.ytProxy) { p.ytProxy = it; Engine.push(p) }
        go("الوسيط", Links.host(p.instance)) { s ->
            val names = p.instances.map { Links.host(it) }
            list("اختر الوسيط", names.mapIndexed { i, n -> n to { p.inst = i; Engine.push(p); s.text = n } } + ("إضافة وسيط خاص بك" to {
                input("وسيط Invidious", listOf("https://" to p.customInst)) { (v) ->
                    if (v.isEmpty() || Regex("^https://[^/\\s]+/?$").matches(v)) { p.customInst = v.trimEnd('/'); p.inst = 0; Engine.push(p); s.text = Links.host(p.instance) } else toast("اكتب عنواناً يبدأ بـ https://")
                }
            }))
        }

        head("الخصوصية على الهاتف")
        sw("لا تحفظ شيئاً", "تختفي تسجيلات الدخول عند إغلاق المتصفح. إيقافه يبقيك مسجلاً في مواقعك.", p.private) { p.private = it; closeAll() }
        sw("قفل المتصفح", "ببصمة هاتفك أو رمزه", p.lock) {
            if (it && !getSystemService(KeyguardManager::class.java).isDeviceSecure) toast("فعّل قفل الشاشة في هاتفك أولاً")
            p.lock = it
        }
        sw("إخفاء الشاشة", "يمنع لقطات الشاشة ويخفي الصفحة من التطبيقات الأخيرة", p.hideScreen) { p.hideScreen = it; applySecure() }

        head("البحث والاتصال")
        go("محرك البحث", p.engine) { s -> list("محرك البحث", Prefs.ENGINES.keys.map { k -> k to { p.engine = k; s.text = k; if (cur?.home == true) buildHome() } }) }
        go("بروكسي", if (p.proxy.isEmpty()) "متوقف: المواقع ترى عنوان اتصالك" else p.proxy) { proxyMenu() }
        go("المتصفح الافتراضي", "فتح روابط الهاتف كلها في سِتر") { askDefault() }

        head("عن سِتر")
        col.addView(text("الإصدار ${packageManager.getPackageInfo(packageName, 0).versionName} · محرك Gecko ${org.mozilla.geckoview.BuildConfig.MOZILLA_VERSION}\nلا يحتوي خدمات جوجل ولا يرسل أي بيانات إلى صاحب التطبيق.\nقوائم المنع: StevenBlack وEasyList وuBlock وAdGuard. محرك المنع: Ghostery (MPL 2.0). المحرك: Mozilla GeckoView (MPL 2.0).", 13.5f, DIM))
        d.show(); d.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        if (p.hideScreen) d.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        d.setOnDismissListener { cur?.let { if (it.home) buildHome(); refresh(it) } }
    }

    private fun proxyMenu() {
        fun set(v: String) = confirm("إعادة تشغيل سِتر؟", "يحتاج تغيير البروكسي إلى إعادة التشغيل، وستُغلق الصفحات المفتوحة.", "إعادة التشغيل", "إلغاء") {
            if (it) { p.proxy = v; startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)); exitProcess(0) }
        }
        fun custom(type: String) = input(if (type == "socks") "بروكسي SOCKS5" else "بروكسي HTTP", listOf("العنوان" to "", "المنفذ" to "")) { (h, n) ->
            val port = n.toIntOrNull()
            if (Regex("^[A-Za-z0-9.-]+$").matches(h) && port != null && port in 1..65535) set("$type:$h:$port") else toast("تأكد من العنوان والمنفذ")
        }
        list("بروكسي", listOf(
            "بدون بروكسي" to { set("") },
            "شبكة Tor عبر تطبيق Orbot" to { set("socks:127.0.0.1:9050") },
            "SOCKS5 خاص" to { custom("socks") },
            "HTTP خاص" to { custom("http") }))
    }

    private fun askDefault() {
        leaving = true
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = getSystemService(RoleManager::class.java)
            if (rm.isRoleAvailable(RoleManager.ROLE_BROWSER) && !rm.isRoleHeld(RoleManager.ROLE_BROWSER)) { startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_BROWSER), 14); return }
        }
        runCatching { startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) }
    }

    companion object { private const val REQ_LOCK = 13 }
}
