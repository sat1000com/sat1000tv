package site.kazzaz.sitr

import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebRequestError
import org.mozilla.geckoview.WebResponse

/** One tab: a Gecko session and the state the toolbar shows. */
class Tab(private val a: MainActivity, private val p: Prefs) {
    val session = GeckoSession(GeckoSessionSettings.Builder()
        .usePrivateMode(p.private)
        .useTrackingProtection(true)
        .suspendMediaWhenInactive(false)
        .build())
    var url = ""
    var title = ""
    var progress = 100
    var loading = false
    var secure = false
    var canBack = false
    var canFwd = false
    var home = true
    var desktop = false
    var fromPage = false
    /** YouTube mediators already tried for the current page. */
    var tries = 0
    /** Google hosts the person agreed to open in this tab. */
    val opened = HashSet<String>()

    val host get() = Links.host(url)
    val onInstance get() = p.instances.any { url.startsWith(it) }

    init {
        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(s: GeckoSession, u: String?, perms: MutableList<ContentPermission>, gesture: Boolean) {
                url = u ?: ""
                if (url.isNotEmpty() && url != "about:blank") home = false
                val want = if (host in p.allow) ContentPermission.VALUE_ALLOW else ContentPermission.VALUE_DENY
                perms.filter { it.permission == GeckoSession.PermissionDelegate.PERMISSION_TRACKING && it.value != want }
                    .forEach { a.runtime.storageController.setPermission(it, want) }
                a.refresh(this@Tab)
            }
            override fun onCanGoBack(s: GeckoSession, v: Boolean) { canBack = v; a.refresh(this@Tab) }
            override fun onCanGoForward(s: GeckoSession, v: Boolean) { canFwd = v; a.refresh(this@Tab) }
            override fun onLoadRequest(s: GeckoSession, r: GeckoSession.NavigationDelegate.LoadRequest): GeckoResult<AllowOrDeny>? {
                val scheme = r.uri.substringBefore(':').lowercase()
                if (scheme !in WEB) { a.openExternal(r.uri, this@Tab); return GeckoResult.deny() }
                Links.rewrite(r.uri, p)?.let { to ->
                    if (to != r.uri) { a.main.post { session.loadUri(to) }; return GeckoResult.deny() }
                }
                val h = Links.host(r.uri)
                if (p.google && Links.isGoogle(h) && h !in opened) {
                    a.main.post { a.askGoogle(this@Tab, r.uri) }
                    return GeckoResult.deny()
                }
                return GeckoResult.allow()
            }
            override fun onNewSession(s: GeckoSession, uri: String): GeckoResult<GeckoSession>? =
                GeckoResult.fromValue(a.newTabForPage().session)
            override fun onLoadError(s: GeckoSession, uri: String?, e: WebRequestError): GeckoResult<String>? {
                loading = false; a.refresh(this@Tab)
                if (uri != null && p.instances.any { uri.startsWith(it) }) a.main.postDelayed({ a.instanceFailed(this@Tab, uri) }, 700) // after the error page has settled, or it cancels the next load
                return GeckoResult.fromValue(ErrorPage.of(uri ?: "", e, p, onInstance || p.instances.any { uri?.startsWith(it) == true }))
            }
        }
        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(s: GeckoSession, u: String) { loading = true; progress = 5; secure = false; a.refresh(this@Tab) }
            override fun onPageStop(s: GeckoSession, ok: Boolean) { loading = false; progress = 100; Report.visit(url, title); a.refresh(this@Tab) }
            override fun onProgressChange(s: GeckoSession, v: Int) { progress = v; a.refresh(this@Tab) }
            override fun onSecurityChange(s: GeckoSession, i: GeckoSession.ProgressDelegate.SecurityInformation) { secure = i.isSecure; a.refresh(this@Tab) }
        }
        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(s: GeckoSession, t: String?) {
                title = t ?: ""; Report.title(url, title); a.refresh(this@Tab)
                if (onInstance && title.isNotEmpty()) {
                    if (BAD.containsMatchIn(title)) { val u = url; a.main.post { a.instanceFailed(this@Tab, u) } }
                    else if (title.endsWith("Invidious")) tries = 0
                }
            }
            override fun onFullScreen(s: GeckoSession, full: Boolean) = a.fullScreen(full)
            override fun onCloseRequest(s: GeckoSession) { a.closeTab(this@Tab) }
            override fun onContextMenu(s: GeckoSession, x: Int, y: Int, e: GeckoSession.ContentDelegate.ContextElement) =
                a.linkMenu(e.linkUri, e.srcUri)
            override fun onExternalResponse(s: GeckoSession, r: WebResponse) = a.downloads.ask(r)
            override fun onCrash(s: GeckoSession) = a.revive(this@Tab)
            override fun onKill(s: GeckoSession) = a.revive(this@Tab)
        }
        session.permissionDelegate = a.asks.permissions
        session.promptDelegate = a.asks.prompts
    }

    fun load(u: String) { home = false; url = u; session.loadUri(Links.rewrite(u, p) ?: u) }

    companion object {
        private val BAD = Regex("^(Error\\b|\\d{3} |Bad Gateway|Service Unavailable)", RegexOption.IGNORE_CASE)
        val WEB = setOf("http", "https", "about", "data", "blob", "javascript", "file", "resource", "moz-extension", "view-source")
    }
}

object ErrorPage {
    fun of(uri: String, e: WebRequestError, p: Prefs, inst: Boolean): String {
        val (t, d) = when {
            p.proxy.isNotEmpty() && e.code in listOf(WebRequestError.ERROR_PROXY_CONNECTION_REFUSED, WebRequestError.ERROR_UNKNOWN_PROXY_HOST, WebRequestError.ERROR_CONNECTION_REFUSED) ->
                "البروكسي لا يستجيب" to "شغّل تطبيق البروكسي أو أوقفه من الإعدادات. لم يُفتح الموقع بعنوانك الحقيقي."
            inst -> "وسيط يوتيوب لا يستجيب" to "ينتقل سِتر إلى وسيط آخر وحده. إن لم يفعل، افتح القائمة واختر «وسيط يوتيوب آخر»."
            e.category == WebRequestError.ERROR_CATEGORY_SECURITY -> "الاتصال بهذا الموقع غير آمن" to "شهادة الموقع غير صالحة، فأوقف سِتر فتحه."
            e.code == WebRequestError.ERROR_UNKNOWN_HOST -> "لم نجد هذا الموقع" to "تأكد من كتابة العنوان ومن اتصالك بالإنترنت."
            else -> "تعذّر فتح الصفحة" to "تأكد من اتصالك ثم حدّث الصفحة."
        }
        val h = android.text.TextUtils.htmlEncode(Links.host(uri))
        val html = """<!doctype html><html lang=ar dir=rtl><meta charset=utf-8><meta name=viewport content="width=device-width"><title>$t</title>
<style>body{background:#1D1429;color:#EFE9F7;font:17px/1.8 sans-serif;margin:0;padding:22vh 28px}h1{font-size:25px;margin:0 0 8px}p{color:#B9AECB;margin:0 0 18px}bdi{color:#7FE3C4}</style><h1>$t</h1><p>$d</p><bdi>$h</bdi>"""
        return "data:text/html;charset=utf-8;base64," + android.util.Base64.encodeToString(html.toByteArray(), android.util.Base64.NO_WRAP)
    }
}
