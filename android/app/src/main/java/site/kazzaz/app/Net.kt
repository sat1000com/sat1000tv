package site.kazzaz.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.jsoup.nodes.Document
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

class HostCheck(val url: String) : IOException("host check")
class Page(val url: String, val doc: Document, val offline: Boolean = false, val code: Int = 200)

object Net {
    const val BASE = BuildConfig.BASE
    private lateinit var ctx: Context
    lateinit var client: OkHttpClient; private set
    lateinit var ua: String; private set
    private lateinit var jar: Jar

    /** ملفات الجلسة محفوظة داخل التطبيق ليبقى العضو مسجَّلاً */
    class Jar(ctx: Context) : CookieJar {
        private val sp = ctx.getSharedPreferences("cookies", 0)
        private val map = LinkedHashMap<String, Cookie>()
        init { sp.all.values.forEach { v -> Cookie.parse(BASE.toHttpUrl(), v.toString())?.let { map[it.name] = it } } }
        @Synchronized override fun loadForRequest(url: HttpUrl): List<Cookie> =
            if (url.host != BASE.toHttpUrl().host) emptyList() else map.values.filter { !it.persistent || it.expiresAt > System.currentTimeMillis() }
        @Synchronized override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            if (url.host != BASE.toHttpUrl().host) return
            cookies.forEach { if (it.persistent && it.expiresAt < System.currentTimeMillis()) map.remove(it.name) else map[it.name] = it }; save()
        }
        @Synchronized fun put(name: String, value: String) { Cookie.parse(BASE.toHttpUrl(), "$name=$value; path=/")?.let { map[name] = it }; save() }
        @Synchronized fun all() = map.values.toList()
        @Synchronized fun value(n: String) = map[n]?.value
        @Synchronized fun clear() { map.clear(); save() }
        private fun save() { val e = sp.edit().clear(); map.values.forEach { e.putString(it.name, it.toString()) }; e.apply() }
    }

    fun init(c: Context) {
        if (::ctx.isInitialized) return
        ctx = c.applicationContext; jar = Jar(ctx)
        // الموقع يربط الجلسة بهوية المتصفح، فنثبّتها حتى لا يخرج العضو بعد كل تحديث
        val sp = ctx.getSharedPreferences("ua", 0)
        ua = sp.getString("ua", null) ?: (runCatching { WebSettings.getDefaultUserAgent(ctx) }.getOrDefault("Mozilla/5.0 (Linux; Android) Mobile") + " BaladnaApp/2").also { sp.edit().putString("ua", it).apply() }
        client = OkHttpClient.Builder().cookieJar(jar).dispatcher(Dispatcher().apply { maxRequestsPerHost = 10 }).connectionPool(ConnectionPool(6, 5, TimeUnit.MINUTES)).connectTimeout(20, TimeUnit.SECONDS).readTimeout(40, TimeUnit.SECONDS).writeTimeout(90, TimeUnit.SECONDS)
            .addInterceptor { ch -> ch.proceed(ch.request().newBuilder().header("User-Agent", ua).header("Accept-Language", "ar,tr;q=0.8,en;q=0.5").build()) }.build()
    }
    fun abs(h: String): String = when { h.startsWith("http") -> h; h.startsWith("//") -> "https:$h"; h.startsWith("?") -> BASE + "index.php" + h; h.startsWith("tel:") || h.startsWith("mailto:") -> h; else -> BASE + h.removePrefix("./").removePrefix("/") }
    fun internal(h: String): Boolean = runCatching { val u = abs(h).toHttpUrl(); u.host.removePrefix("www.") == BASE.toHttpUrl().host && u.encodedPath in setOf("/", "/index.php", "") }.getOrDefault(false)

    private fun cacheFile(u: String) = File(ctx.cacheDir, "pages").apply { mkdirs() }.let { File(it, MessageDigest.getInstance("MD5").digest(u.toByteArray()).joinToString("") { b -> "%02x".format(b) }) }
    fun clearPages() { File(ctx.cacheDir, "pages").deleteRecursively() }
    /** صفحة على موقعنا نفسه وباتصال محمي، ولو كانت خارج صفحات التطبيق مثل لوحة التحكم */
    fun own(h: String): Boolean = runCatching { val u = abs(h).toHttpUrl(); val b = BASE.toHttpUrl(); u.host == b.host && u.scheme == b.scheme && u.port == b.port }.getOrDefault(false)
    fun panel(h: String): Boolean = own(h) && runCatching { abs(h).toHttpUrl().encodedPath == "/admin.php" }.getOrDefault(false)
    /** لوحة التحكم تفتح بجلسة التطبيق نفسها */
    fun toWeb() { val m = CookieManager.getInstance(); m.setAcceptCookie(true); jar.all().forEach { m.setCookie(BASE, it.toString()) }; m.flush() }
    /** وإن جدّدت اللوحة الجلسة أو سجّلت الخروج يعرف التطبيق ذلك */
    fun fromWeb() { val m = CookieManager.getInstance(); m.getCookie(BASE)?.split(";")?.forEach { val i = it.indexOf('='); if (i > 0) { val n = it.substring(0, i).trim(); val v = it.substring(i + 1).trim(); if (jar.value(n) != v) jar.put(n, v) } }; m.flush() }
    private val KEEP = setOf("", "cats", "search", "ad", "seller", "region", "feed", "page")
    /** نسخة محفوظة من صفحة عامة تظهر فوراً ريثما تصل الجديدة. الصفحات الخاصة (الحساب والرسائل والنشر) لا تُعرض هكذا أبداً */
    suspend fun saved(href: String, maxMs: Long = 24 * 3600_000L): Pair<Page, Long>? = withContext(Dispatchers.IO) { runCatching { val url = abs(href); if (!internal(url) || Parse.page(url) !in KEEP) return@runCatching null
        val f = cacheFile(url); val age = System.currentTimeMillis() - f.lastModified(); if (!f.exists() || age !in 0..maxMs) null else Page(url, Parse.html(f.readText(), BASE), age > FRESH) to age }.getOrNull() }
    const val FRESH = 45_000L
    fun forget() { jar.clear(); clearPages(); runCatching { CookieManager.getInstance().removeAllCookies(null) } }
    /** بعد فحص الاستضافة الذي يُجريه المستخدم بنفسه على الشاشة */
    fun takeCookies(url: String) { CookieManager.getInstance().getCookie(url)?.split(";")?.forEach { val i = it.indexOf('='); if (i > 0) jar.put(it.substring(0, i).trim(), it.substring(i + 1).trim()) } }

    private fun checked(url: String, body: String) { if (body.length < 60_000 && (body.contains("wsidchk") || body.contains("being verified"))) throw HostCheck(url) }

    /** إن وصلت الصفحة كزائر والعضو لم يخرج بنفسه، نعيد جلسته ونطلبها مرة ثانية */
    suspend fun get(href: String, cache: Boolean = true): Page { val g = Stay.gen; val p = get1(href, cache); if (p.offline) return p
        return when (Parse.loggedIn(p.doc)) { true -> { Stay.ok(); p }; false -> if (Stay.on && internal(href) && Parse.page(href) != "logout" && Stay.back(g)) get1(href, cache) else p; else -> p } }
    private suspend fun get1(href: String, cache: Boolean): Page = withContext(Dispatchers.IO) {
        val url = abs(href); val f = cacheFile(url)
        try {
            client.newCall(Request.Builder().url(url).build()).execute().use { r ->
                val s = r.body?.string().orEmpty(); checked(url, s)
                if (r.code >= 500) throw IOException("HTTP ${r.code}")
                if (cache && r.isSuccessful) runCatching { f.writeText(s) }
                Page(r.request.url.toString(), Parse.html(s, BASE), code = r.code)
            }
        } catch (e: HostCheck) { throw e } catch (e: IOException) {
            if (cache && f.exists()) Page(url, Parse.html(f.readText(), BASE), true) else throw e
        }
    }
    suspend fun raw(url: String): String = withContext(Dispatchers.IO) { client.newCall(Request.Builder().url(abs(url)).build()).execute().use { it.body?.string().orEmpty() } }

    suspend fun post(href: String, fields: List<Pair<String, String>>, files: List<Pair<String, Uri>> = emptyList(), stamp: Boolean = false): Page = withContext(Dispatchers.IO) {
        val url = abs(href)
        val body: RequestBody = if (files.isEmpty()) FormBody.Builder().apply { fields.forEach { add(it.first, it.second) } }.build()
        else MultipartBody.Builder().setType(MultipartBody.FORM).apply {
            fields.forEach { addFormDataPart(it.first, it.second) }
            files.forEachIndexed { i, (n, u) -> jpeg(u, stamp)?.let { addFormDataPart(n, "photo$i.jpg", it.toRequestBody("image/jpeg".toMediaType())) } }
        }.build()
        client.newCall(Request.Builder().url(url).header("Referer", url).header("Origin", BASE.trimEnd('/')).post(body).build()).execute().use { r ->
            val s = r.body?.string().orEmpty(); checked(url, s)
            Page(r.request.url.toString(), Parse.html(s, BASE), code = r.code)
        }
    }

    suspend fun postRaw(href: String, fields: List<Pair<String, String>>, wait: Long = 0): String = withContext(Dispatchers.IO) {
        val url = abs(href)
        (if (wait > 0) client.newBuilder().readTimeout(wait, TimeUnit.SECONDS).build() else client).newCall(Request.Builder().url(url).header("Referer", BASE).post(FormBody.Builder().apply { fields.forEach { add(it.first, it.second) } }.build()).build()).execute().use { r -> r.body?.string().orEmpty().also { checked(url, it) } }
    }

    /** ينزّل ملفاً من الموقع إلى الجهاز */
    fun toFile(href: String, f: java.io.File, max: Long): Boolean = client.newCall(Request.Builder().url(abs(href)).header("Referer", BASE).build()).execute().use { r -> val b = r.body; if (!r.isSuccessful || b == null || b.contentLength() > max || (b.contentType()?.type == "text")) false else { f.outputStream().use { o -> b.byteStream().copyTo(o) }; f.length() > 0 } }

    /** نموذج مع صور وصوت، والرد كما هو */
    suspend fun postFiles(href: String, fields: List<Pair<String, String>>, files: List<Pair<String, Uri>>, sound: java.io.File? = null): String = if (files.isEmpty() && sound == null) postRaw(href, fields) else withContext(Dispatchers.IO) { val url = abs(href)
        val b = MultipartBody.Builder().setType(MultipartBody.FORM).apply { fields.forEach { addFormDataPart(it.first, it.second) }; files.forEach { (n, u) -> jpeg(u, false)?.let { addFormDataPart(n, "photo.jpg", it.toRequestBody("image/jpeg".toMediaType())) } }; sound?.let { addFormDataPart("snd", "voice.m4a", it.readBytes().toRequestBody("audio/mp4".toMediaType())) } }.build()
        client.newCall(Request.Builder().url(url).header("Referer", BASE).post(b).build()).execute().use { r -> r.body?.string().orEmpty().also { checked(url, it) } } }

    /** ختم صغير شفاف في الزاوية السفلى: الشعار الذهبي فوق ظل خفيف ليظهر على كل الألوان */
    private fun stamped(src: Bitmap): Bitmap = runCatching { val logo = BitmapFactory.decodeResource(ctx.resources, R.drawable.st_logo, BitmapFactory.Options().apply { inScaled = false }) ?: return src
        val b = if (src.isMutable && src.config == Bitmap.Config.ARGB_8888) src else src.copy(Bitmap.Config.ARGB_8888, true); val c = android.graphics.Canvas(b)
        val at = stampAt(b.width, b.height, logo.width, logo.height); val r = android.graphics.RectF(at[0], at[1], at[0] + at[2], at[1] + at[3]); val o = maxOf(1f, at[2] * .012f)
        val dark = android.graphics.Paint(3).apply { colorFilter = android.graphics.PorterDuffColorFilter(0xFF000000.toInt(), android.graphics.PorterDuff.Mode.SRC_IN); alpha = 95 }
        c.drawBitmap(logo, null, android.graphics.RectF(r.left + o, r.top + o, r.right + o, r.bottom + o), dark); c.drawBitmap(logo, null, r, android.graphics.Paint(3).apply { alpha = 170 }); b }.getOrDefault(src)
    /** مكان الختم وحجمه: س، ص، عرض، ارتفاع */
    fun stampAt(w: Int, h: Int, lw: Int, lh: Int): FloatArray { val s = minOf(w, h); val x = s * .27f; val y = x * lh / lw; val m = s * .03f; return floatArrayOf(m, h - m - y, x, y) }

    /** تصغير الصورة وتدويرها حسب الكاميرا قبل الرفع */
    private fun jpeg(u: Uri, stamp: Boolean): ByteArray? = runCatching {
        val cr = ctx.contentResolver; val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(u)!!.use { BitmapFactory.decodeStream(it, null, o) }
        var s = 1; while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= 1600) s *= 2
        var b = cr.openInputStream(u)!!.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s }) } ?: return null
        val rot = if (android.os.Build.VERSION.SDK_INT >= 24) cr.openInputStream(u)!!.use { when (android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) { 6 -> 90f; 3 -> 180f; 8 -> 270f; else -> 0f } } else 0f
        val k = minOf(1f, 1600f / maxOf(b.width, b.height))
        if (k < 1f || rot != 0f) b = Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postScale(k, k); postRotate(rot) }, true)
        if (stamp) b = stamped(b)
        ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 86, it) }.toByteArray()
    }.getOrNull()
}
