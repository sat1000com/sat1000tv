package com.kazzaz.sat1000

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load
import org.json.JSONObject
import java.net.URLEncoder

/**
 * 🔴 YouTube search — private section (manager's device). Results are shown in the APP's own design
 * (official YouTube Data API, needs a free API key); a video plays in the official YouTube embedded player.
 */
class YtSearchActivity : Activity() {
    data class V(val id: String, val title: String, val ch: String, val pic: String)
    private lateinit var root: FrameLayout
    private lateinit var grid: RecyclerView
    private lateinit var info: TextView
    private var items: List<V> = emptyList()
    private var player: FrameLayout? = null
    private var web: WebView? = null
    private var full: View? = null

    private fun key() = Repo.getStr(this, "ytKey").ifEmpty { Repo.cfg.optString("ytKey") }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (!Repo.isManager(this)) { finish(); return }
        root = FrameLayout(this).apply { background = android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF16357A.toInt(), 0xFF0A1636.toInt(), 0xFF2A1450.toInt())) }
        val col = Ui.row(this, true).apply { setPadding(Ui.dp(context, 16f), Ui.dp(context, 12f), Ui.dp(context, 16f), 0) }
        val bar = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL }
        bar.addView(Ui.text(this, "🔴 يوتيوب", 24f, Ui.GOLD, true))
        val q = EditText(this).apply { hint = "🔍 ابحث عن فيديو، أغنية، مسلسل…"; isSingleLine = true; imeOptions = EditorInfo.IME_ACTION_SEARCH
            setTextColor(Color.WHITE); setHintTextColor(0x88FFFFFF.toInt()); textSize = 17f
            background = Ui.round(0x22FFFFFF, Ui.dp(context, 22f).toFloat(), 0x55D9B44A, Ui.dp(context, 1f)); setPadding(Ui.dp(context, 18f), Ui.dp(context, 10f), Ui.dp(context, 18f), Ui.dp(context, 10f)) }
        bar.addView(q, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = Ui.dp(this@YtSearchActivity, 14f) })
        bar.addView(Ui.text(this, "🔑", 22f, Color.WHITE).apply { setPadding(Ui.dp(context, 12f), 0, 0, 0); isClickable = true; setOnClickListener { askKey() } })
        col.addView(bar)
        info = Ui.text(this, "", 14f, 0xFFC9D1E3.toInt()).apply { setPadding(0, Ui.dp(context, 8f), 0, Ui.dp(context, 6f)) }
        col.addView(info)
        grid = RecyclerView(this).apply { layoutManager = GridLayoutManager(context, if (resources.configuration.screenWidthDp > 700) 4 else 2); adapter = A(); clipToPadding = false }
        col.addView(grid, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(col, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        q.setOnEditorActionListener { _, _, _ -> search(q.text.toString().trim()); true }
        if (key().isEmpty()) askKey() else info.text = "اكتب ما تريد واضغط بحث"
    }

    private fun askKey() {
        val et = EditText(this).apply { hint = "YouTube Data API key"; setText(key()); isSingleLine = true }
        AlertDialog.Builder(this).setTitle("🔑 مفتاح يوتيوب (مرة واحدة)")
            .setMessage("البحث داخل التطبيق يستخدم واجهة يوتيوب الرسمية، وتحتاج مفتاحاً مجانياً:\nconsole.cloud.google.com ← مشروع جديد ← تفعيل «YouTube Data API v3» ← Credentials ← Create API key\nثم الصقه هنا.")
            .setView(et).setPositiveButton("حفظ") { _, _ -> Repo.putStr(this, "ytKey", et.text.toString().trim()); info.text = "✅ حُفظ المفتاح — ابحث الآن" }
            .setNegativeButton("إلغاء", null).show()
    }

    private fun search(s: String) {
        if (s.isEmpty()) return
        if (key().isEmpty()) { askKey(); return }
        info.text = "⏳ جارِ البحث عن «$s»…"
        Thread {
            val r = try {
                val j = JSONObject(Repo.httpGet("https://www.googleapis.com/youtube/v3/search?part=snippet&type=video&maxResults=40&q=" + URLEncoder.encode(s, "UTF-8") + "&key=" + key()))
                val a = j.optJSONArray("items")
                if (a == null) Result.failure(Exception(j.optJSONObject("error")?.optString("message") ?: "تأكد من المفتاح"))
                else Result.success((0 until a.length()).mapNotNull { i -> val o = a.getJSONObject(i); val id = o.optJSONObject("id")?.optString("videoId").orEmpty(); val sn = o.optJSONObject("snippet") ?: return@mapNotNull null
                    if (id.isEmpty()) null else V(id, android.text.Html.fromHtml(sn.optString("title"), 0).toString(), sn.optString("channelTitle"),
                        sn.optJSONObject("thumbnails")?.let { t -> (t.optJSONObject("high") ?: t.optJSONObject("medium") ?: t.optJSONObject("default"))?.optString("url") }.orEmpty()) })
            } catch (e: Throwable) { Result.failure(e) }
            runOnUiThread {
                r.onSuccess { items = it; grid.adapter?.notifyDataSetChanged(); grid.scrollToPosition(0); info.text = "🔍 «$s» — ${it.size} نتيجة" }
                 .onFailure { info.text = "❌ تعذّر البحث: " + (it.message ?: "") }
            }
        }.start()
    }

    inner class A : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun getItemCount() = items.size
        override fun onCreateViewHolder(p: ViewGroup, t: Int): RecyclerView.ViewHolder {
            val d = { v: Float -> Ui.dp(this@YtSearchActivity, v) }
            val card = Ui.row(this@YtSearchActivity, true).apply { isFocusable = true; isClickable = true; setPadding(d(6f), d(6f), d(6f), d(8f))
                background = Ui.focusBg(context, 0x14FFFFFF, 0x33D9B44A, Ui.GOLD, d(16f).toFloat())
                layoutParams = RecyclerView.LayoutParams(-1, -2).apply { setMargins(d(6f), d(6f), d(6f), d(6f)) } }
            val fr = FrameLayout(this@YtSearchActivity)
            fr.addView(ImageView(this@YtSearchActivity).apply { id = 1; scaleType = ImageView.ScaleType.CENTER_CROP; clipToOutline = true; background = Ui.round(0xFF000000.toInt(), d(12f).toFloat()) }, FrameLayout.LayoutParams(-1, d(150f)))
            fr.addView(Ui.text(this@YtSearchActivity, "▶", 22f, Color.WHITE, true).apply { gravity = Gravity.CENTER; background = Ui.round(0xCCFF0000.toInt(), d(18f).toFloat()) }, FrameLayout.LayoutParams(d(44f), d(32f), Gravity.CENTER))
            card.addView(fr)
            card.addView(Ui.text(this@YtSearchActivity, "", 15f, Color.WHITE, true).apply { id = 2; maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(d(4f), d(6f), d(4f), 0) })
            card.addView(Ui.text(this@YtSearchActivity, "", 12f, 0xFFAAB4C8.toInt()).apply { id = 3; maxLines = 1; setPadding(d(4f), d(2f), d(4f), 0) })
            return object : RecyclerView.ViewHolder(card) {}
        }
        override fun onBindViewHolder(h: RecyclerView.ViewHolder, i: Int) {
            val v = items[i]; val c = h.itemView
            c.findViewById<ImageView>(1).load(v.pic) { crossfade(true) }
            c.findViewById<TextView>(2).text = v.title; c.findViewById<TextView>(3).text = "📺 " + v.ch
            c.setOnClickListener { play(v) }
        }
    }

    /** Official YouTube embedded player inside the app. */
    @SuppressLint("SetJavaScriptEnabled")
    private fun play(v: V) {
        close()
        val fr = FrameLayout(this).apply { setBackgroundColor(Color.BLACK); isClickable = true }
        val w = WebView(this).apply {
            settings.javaScriptEnabled = true; settings.domStorageEnabled = true; settings.mediaPlaybackRequiresUserGesture = false
            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(x: View, cb: CustomViewCallback) { full = x; fr.addView(x, FrameLayout.LayoutParams(-1, -1)) }
                override fun onHideCustomView() { full?.let { fr.removeView(it) }; full = null }
            }
            val html = "<html><body style='margin:0;background:#000'><iframe width='100%' height='100%' style='position:fixed;inset:0;border:0' " +
                "src='https://www.youtube.com/embed/${v.id}?autoplay=1&playsinline=1&rel=0' allow='autoplay; encrypted-media; fullscreen' allowfullscreen></iframe></body></html>"
            loadDataWithBaseURL("https://kazzaz.site/", html, "text/html", "utf-8", null)
        }
        fr.addView(w, FrameLayout.LayoutParams(-1, -1))
        fr.addView(Ui.text(this, "✕", 26f, Color.WHITE, true).apply { gravity = Gravity.CENTER; isClickable = true; isFocusable = true; background = Ui.round(0x88000000.toInt(), Ui.dp(context, 22f).toFloat()); setOnClickListener { close() } },
            FrameLayout.LayoutParams(Ui.dp(this, 44f), Ui.dp(this, 44f), Gravity.TOP or Gravity.START).apply { setMargins(Ui.dp(this@YtSearchActivity, 12f), Ui.dp(this@YtSearchActivity, 12f), 0, 0) })
        root.addView(fr, FrameLayout.LayoutParams(-1, -1)); player = fr; web = w
    }
    private fun close() { web?.destroy(); web = null; player?.let { root.removeView(it) }; player = null; full = null }
    override fun onKeyDown(k: Int, e: KeyEvent): Boolean {
        if (k == KeyEvent.KEYCODE_BACK && player != null) { close(); return true }
        return super.onKeyDown(k, e)
    }
    override fun onPause() { super.onPause(); web?.onPause() }
    override fun onResume() { super.onResume(); web?.onResume() }
    override fun onDestroy() { close(); super.onDestroy() }
}
