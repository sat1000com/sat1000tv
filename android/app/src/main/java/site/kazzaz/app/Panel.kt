package site.kazzaz.app

import android.annotation.SuppressLint
import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.webkit.*
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/** لوحة التحكم داخل التطبيق بجلسة العضو نفسها: من دخل التطبيق لا يُطلب منه الدخول مرة ثانية */
@SuppressLint("SetJavaScriptEnabled")
@Composable fun PanelScreen(s: Screen, nav: Nav) {
    var url by rememberSaveable { mutableStateOf(Uri.decode(Parse.param(s.url.replace("app:panel", "x"), "u").orEmpty()).ifBlank { Net.BASE + "admin.php" }) }
    var web by remember { mutableStateOf<WebView?>(null) }; var busy by remember { mutableStateOf(true) }; var back by remember { mutableStateOf(false) }
    var pick by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val files = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> pick?.onReceiveValue(if (r.resultCode == Activity.RESULT_OK) r.data?.let { d -> d.clipData?.let { c -> Array(c.itemCount) { i -> c.getItemAt(i).uri } } ?: d.data?.let { arrayOf(it) } } else null); pick = null }
    BackHandler(back) { web?.goBack() }
    // ما تغيّر في اللوحة يظهر فوراً في بقية التطبيق
    DisposableEffect(Unit) { onDispose { Net.fromWeb(); Net.clearPages(); Store.tick++; web?.destroy() } }
    Column(Modifier.fillMaxSize()) {
        TitleBar(L("لوحة التحكم"), nav) { BarIcon(Icons.Filled.Refresh, L("تحديث")) { web?.reload() }; BarIcon(Icons.Filled.OpenInBrowser, L("فتح في المتصفح")) { nav.external(url) } }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().height(3.dp), color = pal.gold)
        AndroidView({ c -> WebView(c).apply { web = this
            settings.apply { javaScriptEnabled = true; domStorageEnabled = true; userAgentString = Net.ua; allowFileAccess = false; allowContentAccess = true; mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW; useWideViewPort = true; loadWithOverviewMode = true }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean { val u = r.url.toString(); if (!r.isForMainFrame) return false
                    return when { Net.internal(u) -> { Net.fromWeb(); nav.open(u); true }; Net.own(u) -> false; u.startsWith("http") || u.startsWith("tel:") || u.startsWith("mailto:") -> { if (u.startsWith("http")) nav.external(u) else nav.open(u); true }; else -> true } }
                override fun onPageStarted(v: WebView, u: String, i: Bitmap?) { busy = true }
                override fun onPageFinished(v: WebView, u: String) { busy = false; if (Net.own(u)) url = u; back = v.canGoBack(); Net.fromWeb() } }
            webChromeClient = object : WebChromeClient() { override fun onShowFileChooser(v: WebView, cb: ValueCallback<Array<Uri>>, p: FileChooserParams): Boolean { pick?.onReceiveValue(null); pick = cb
                return runCatching { files.launch(p.createIntent().apply { if (p.mode == FileChooserParams.MODE_OPEN_MULTIPLE) putExtra(android.content.Intent.EXTRA_ALLOW_MULTIPLE, true) }) }.onFailure { pick = null }.isSuccess } }
            setDownloadListener { u, _, cd, mime, _ -> if (Net.own(u)) { save(c, u, URLUtil.guessFileName(u, cd, mime), mime); nav.say(L("بدأ التنزيل")) } else nav.external(u) }
            Net.toWeb(); loadUrl(url) } }, Modifier.fillMaxWidth().weight(1f)) } }

private fun save(c: Context, u: String, name: String, mime: String?) { runCatching { val r = DownloadManager.Request(Uri.parse(u)).setTitle(name).setMimeType(mime).addRequestHeader("User-Agent", Net.ua).setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
    CookieManager.getInstance().getCookie(u)?.let { r.addRequestHeader("Cookie", it) }
    if (Build.VERSION.SDK_INT >= 29) r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name) else r.setDestinationInExternalFilesDir(c, Environment.DIRECTORY_DOWNLOADS, name)
    (c.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(r) } }
