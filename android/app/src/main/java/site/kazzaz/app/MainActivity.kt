package site.kazzaz.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.net.*
import android.os.*
import android.provider.MediaStore
import android.view.*
import android.webkit.*
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.bottomnavigation.BottomNavigationView
import org.json.JSONObject
import java.io.File
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {
    companion object { const val HOME = "https://kazzaz.site/"; const val CONFIG = "https://kazzaz.site/tatbiq/config.json" }
    private lateinit var web: WebView
    private lateinit var swipe: SwipeRefreshLayout
    private lateinit var bar: ProgressBar
    private lateinit var nav: BottomNavigationView
    private lateinit var offline: LinearLayout
    private lateinit var splash: FrameLayout
    private var tabs = listOf(
        "الرئيسية" to HOME, "الروم" to "${HOME}room", "الأخبار" to "${HOME}akhbar",
        "الروابط" to "${HOME}123", "حسابي" to "${HOME}login.php")
    private var green = Color.parseColor("#0B7A3E")
    private var fileCb: ValueCallback<Array<Uri>>? = null
    private var camUri: Uri? = null
    private val prefs by lazy { getSharedPreferences("k", MODE_PRIVATE) }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        val root = FrameLayout(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100 }
        col.addView(bar, LinearLayout.LayoutParams(-1, dp(3)))
        swipe = SwipeRefreshLayout(this)
        web = WebView(this)
        swipe.addView(web, -1, -1)
        val content = FrameLayout(this); content.addView(swipe, -1, -1)
        offline = buildOffline(); content.addView(offline, -1, -1)
        col.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        nav = BottomNavigationView(this).apply { setBackgroundColor(Color.WHITE); labelVisibilityMode = 1 }
        col.addView(nav, -1, -2)
        root.addView(col, -1, -1)
        splash = buildSplash(); root.addView(splash, -1, -1)
        setContentView(root)

        web.settings.apply {
            javaScriptEnabled = true; domStorageEnabled = true; databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false; setSupportMultipleWindows(false)
            allowFileAccess = false; loadWithOverviewMode = true; useWideViewPort = true
            userAgentString = "$userAgentString KazzazApp/${BuildConfig.VERSION_NAME}"
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
        web.webViewClient = Client()
        web.webChromeClient = Chrome()
        web.setDownloadListener { url, ua, cd, mime, _ -> download(url, ua, cd, mime) }
        swipe.setColorSchemeColors(green)
        swipe.setOnRefreshListener { web.reload() }
        web.viewTreeObserver.addOnScrollChangedListener { swipe.isEnabled = web.scrollY == 0 }

        loadCachedConfig(); buildTabs()
        val start = intent?.data?.toString() ?: s?.let { null } ?: HOME
        if (s != null) web.restoreState(s) else web.loadUrl(start)
        fetchConfig()
        if (Build.VERSION.SDK_INT >= 33) ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (web.canGoBack()) web.goBack() else { isEnabled = false; onBackPressedDispatcher.onBackPressed() }
            }
        })
    }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); i.data?.let { web.loadUrl(it.toString()) } }
    override fun onSaveInstanceState(o: Bundle) { super.onSaveInstanceState(o); web.saveState(o) }
    override fun onPause() { super.onPause(); CookieManager.getInstance().flush() }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun buildSplash() = FrameLayout(this).apply {
        setBackgroundColor(green)
        val t = TextView(context).apply {
            text = "بلدنا\nللبيع والشراء"; textSize = 30f; setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
        }
        addView(t, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        addView(TextView(context).apply { text = "kazzaz.site"; setTextColor(Color.parseColor("#F2B705")) },
            FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(40) })
    }

    private fun buildOffline() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setBackgroundColor(Color.WHITE); visibility = View.GONE
        addView(TextView(context).apply { text = "📡"; textSize = 60f; gravity = Gravity.CENTER })
        addView(TextView(context).apply { text = "لا يوجد اتصال بالإنترنت"; textSize = 20f; setTextColor(Color.DKGRAY); gravity = Gravity.CENTER })
        addView(Button(context).apply {
            text = "إعادة المحاولة"; setBackgroundColor(green); setTextColor(Color.WHITE)
            setOnClickListener { this@MainActivity.offline.visibility = View.GONE; web.reload() }
        }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(20) })
    }

    private fun buildTabs() {
        nav.menu.clear()
        val icons = listOf(android.R.drawable.ic_menu_view, android.R.drawable.ic_btn_speak_now,
            android.R.drawable.ic_menu_agenda, android.R.drawable.ic_menu_share, android.R.drawable.ic_menu_myplaces)
        tabs.take(5).forEachIndexed { i, (n, _) -> nav.menu.add(0, i, i, n).setIcon(icons[i % icons.size]) }
        val st = android.content.res.ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(green, Color.GRAY))
        nav.itemIconTintList = st; nav.itemTextColor = st
        nav.setOnItemSelectedListener { web.loadUrl(tabs[it.itemId].second); true }
        nav.setOnItemReselectedListener { web.loadUrl(tabs[it.itemId].second) }
    }

    // ===== Remote config controlled from kazzaz.site/tatbiq/admin.php =====
    private fun loadCachedConfig() { prefs.getString("cfg", null)?.let { runCatching { applyConfig(JSONObject(it), false) } } }
    private fun fetchConfig() = thread {
        runCatching {
            val txt = URL(CONFIG + "?t=" + System.currentTimeMillis()).readText()
            val j = JSONObject(txt)
            prefs.edit().putString("cfg", txt).apply()
            runOnUiThread { applyConfig(j, true) }
        }
    }
    private fun applyConfig(j: JSONObject, fresh: Boolean) {
        j.optString("color").takeIf { it.startsWith("#") }?.let { runCatching { green = Color.parseColor(it); window.statusBarColor = green } }
        j.optJSONArray("tabs")?.let { a ->
            val l = (0 until a.length()).map { a.getJSONObject(it) }.filter { it.optBoolean("on", true) }
                .map { it.getString("title") to it.getString("url") }
            if (l.isNotEmpty()) { tabs = l; buildTabs() }
        }
        if (!fresh) return
        // notification / announcement
        val n = j.optJSONObject("notice")
        if (n != null && n.optString("id").isNotEmpty() && prefs.getString("notice", "") != n.optString("id")) {
            prefs.edit().putString("notice", n.optString("id")).apply()
            notify(n.optString("title", "بلدنا"), n.optString("text"), n.optString("url", HOME))
            AlertDialog.Builder(this).setTitle(n.optString("title", "بلدنا")).setMessage(n.optString("text"))
                .setPositiveButton("فتح") { _, _ -> n.optString("url").takeIf { it.isNotEmpty() }?.let { web.loadUrl(it) } }
                .setNegativeButton("إغلاق", null).show()
        }
        // update check
        val u = j.optJSONObject("update")
        if (u != null && u.optInt("versionCode") > BuildConfig.VERSION_CODE) {
            val b = AlertDialog.Builder(this).setTitle("تحديث جديد ${u.optString("versionName")}")
                .setMessage(u.optString("changelog", "يتوفر إصدار جديد من التطبيق"))
                .setPositiveButton("تحديث") { _, _ -> openExternal(u.optString("apk")) }
            if (u.optBoolean("force")) b.setCancelable(false) else b.setNegativeButton("لاحقاً", null)
            b.show()
        }
        if (j.optBoolean("maintenance")) AlertDialog.Builder(this).setMessage(j.optString("maintenanceText", "الموقع قيد الصيانة"))
            .setCancelable(false).setPositiveButton("خروج") { _, _ -> finish() }.show()
    }

    private fun notify(title: String, text: String, url: String) {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("news", "إشعارات بلدنا", NotificationManager.IMPORTANCE_DEFAULT))
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).setData(Uri.parse(url)), PendingIntent.FLAG_IMMUTABLE)
        runCatching { nm.notify(1, NotificationCompat.Builder(this, "news").setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(title).setContentText(text).setContentIntent(pi).setAutoCancel(true).build()) }
    }

    private fun openExternal(url: String) { runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }

    private fun download(url: String, ua: String, cd: String, mime: String) {
        runCatching {
            val name = URLUtil.guessFileName(url, cd, mime)
            val r = DownloadManager.Request(Uri.parse(url)).setMimeType(mime)
                .addRequestHeader("cookie", CookieManager.getInstance().getCookie(url)).addRequestHeader("User-Agent", ua)
                .setTitle(name).setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
            getSystemService(DownloadManager::class.java).enqueue(r)
            Toast.makeText(this, "جاري التحميل: $name", Toast.LENGTH_SHORT).show()
        }.onFailure { openExternal(url) }
    }

    inner class Client : WebViewClient() {
        override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
            val u = r.url; val h = u.host ?: ""
            if (u.scheme == "https" || u.scheme == "http") {
                if (h.endsWith("kazzaz.site") || h.contains("google.com") || h.contains("gstatic")) return false
                openExternal(u.toString()); return true
            }
            if (u.scheme == "intent") { runCatching { startActivity(Intent.parseUri(u.toString(), Intent.URI_INTENT_SCHEME)) }; return true }
            openExternal(u.toString()); return true   // tel:, whatsapp:, mailto:, sms:
        }
        override fun onPageFinished(v: WebView, url: String) {
            swipe.isRefreshing = false; splash.visibility = View.GONE
            tabs.indexOfFirst { url.trimEnd('/') == it.second.trimEnd('/') }.takeIf { it >= 0 }?.let { nav.menu.getItem(it).isChecked = true }
        }
        override fun onReceivedError(v: WebView, r: WebResourceRequest, e: WebResourceError) {
            if (r.isForMainFrame) { offline.visibility = View.VISIBLE; splash.visibility = View.GONE; swipe.isRefreshing = false }
        }
    }

    inner class Chrome : WebChromeClient() {
        private var full: View? = null
        override fun onProgressChanged(v: WebView, p: Int) { bar.progress = p; bar.visibility = if (p < 100) View.VISIBLE else View.GONE }
        override fun onPermissionRequest(r: PermissionRequest) {
            val need = mutableListOf<String>()
            if (r.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)) need += Manifest.permission.RECORD_AUDIO
            if (r.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) need += Manifest.permission.CAMERA
            val missing = need.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
            if (missing.isNotEmpty()) ActivityCompat.requestPermissions(this@MainActivity, missing.toTypedArray(), 2)
            runOnUiThread { r.grant(r.resources) }
        }
        override fun onGeolocationPermissionsShowPrompt(o: String, cb: GeolocationPermissions.Callback) {
            ActivityCompat.requestPermissions(this@MainActivity, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 3); cb.invoke(o, true, false)
        }
        override fun onShowFileChooser(v: WebView, cb: ValueCallback<Array<Uri>>, p: FileChooserParams): Boolean {
            fileCb?.onReceiveValue(null); fileCb = cb
            val pick = p.createIntent().apply { putExtra(Intent.EXTRA_ALLOW_MULTIPLE, p.mode == FileChooserParams.MODE_OPEN_MULTIPLE) }
            val extras = mutableListOf<Intent>()
            runCatching {
                val f = File.createTempFile("cam", ".jpg", cacheDir)
                camUri = FileProvider.getUriForFile(this@MainActivity, "site.kazzaz.app.files", f)
                extras += Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, camUri).addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(pick, "اختر ملف").putExtra(Intent.EXTRA_INITIAL_INTENTS, extras.toTypedArray())
            return runCatching { startActivityForResult(chooser, 9); true }.getOrElse { fileCb = null; false }
        }
        override fun onShowCustomView(view: View, cb: CustomViewCallback) {
            full = view; (window.decorView as FrameLayout).addView(view, -1, -1)
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        }
        override fun onHideCustomView() { full?.let { (window.decorView as FrameLayout).removeView(it) }; full = null; window.decorView.systemUiVisibility = 0 }
    }

    @Deprecated("") override fun onActivityResult(rc: Int, res: Int, d: Intent?) {
        super.onActivityResult(rc, res, d)
        if (rc != 9) return
        var out: Array<Uri>? = null
        if (res == RESULT_OK) {
            out = when {
                d?.clipData != null -> Array(d.clipData!!.itemCount) { d.clipData!!.getItemAt(it).uri }
                d?.data != null -> arrayOf(d.data!!)
                camUri != null -> arrayOf(camUri!!)
                else -> null
            }
        }
        fileCb?.onReceiveValue(out); fileCb = null
    }
}
