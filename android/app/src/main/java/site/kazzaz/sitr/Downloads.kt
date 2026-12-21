package site.kazzaz.sitr

import android.app.AlertDialog
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import android.widget.Toast
import org.mozilla.geckoview.WebResponse
import java.io.File
import java.io.InputStream
import java.net.URLDecoder

class Downloads(private val a: MainActivity) {
    class Item(val name: String, val mime: String, val total: Long) {
        @Volatile var got = 0L; @Volatile var state = 0 // 0 running, 1 done, 2 failed, 3 cancelled
        var uri: Uri? = null
    }
    val items = ArrayList<Item>()

    fun ask(r: WebResponse) {
        val body = r.body ?: return
        val hd = r.headers.entries.associate { it.key.lowercase() to it.value }
        val mime = (hd["content-type"] ?: "application/octet-stream").substringBefore(';').trim()
        val name = clean(nameFrom(hd["content-disposition"]) ?: Uri.parse(r.uri).lastPathSegment ?: "download", mime)
        val total = hd["content-length"]?.toLongOrNull() ?: -1
        val size = if (total > 0) " (" + android.text.format.Formatter.formatShortFileSize(a, total) + ")" else ""
        a.confirm("تنزيل الملف؟", "$name$size\nمن ${Links.host(r.uri)}", "تنزيل", "إلغاء") { yes ->
            if (yes) start(Item(name, mime, total), body) else Thread { runCatching { body.close() } }.start()
        }
    }

    private fun start(it: Item, body: InputStream) {
        items.add(0, it); toast("بدأ التنزيل: ${it.name}")
        Thread {
            var file: File? = null
            try {
                val cr = a.contentResolver
                val out = if (Build.VERSION.SDK_INT >= 29) {
                    val v = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, it.name); put(MediaStore.Downloads.MIME_TYPE, it.mime); put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    it.uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v)
                    cr.openOutputStream(it.uri!!)!!
                } else {
                    val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).apply { mkdirs() }
                    var f = File(dir, it.name); var n = 1
                    while (f.exists()) f = File(dir, "${n++}-${it.name}")
                    file = f; f.outputStream()
                }
                body.use { i -> out.use { o ->
                    val buf = ByteArray(65536)
                    while (it.state == 0) { val n = i.read(buf); if (n < 0) break; o.write(buf, 0, n); it.got += n }
                } }
                if (it.state == 3 || (it.total > 0 && it.got < it.total)) throw java.io.IOException("incomplete")
                if (Build.VERSION.SDK_INT >= 29) cr.update(it.uri!!, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
                it.state = 1; toast("اكتمل التنزيل: ${it.name}")
            } catch (e: Exception) {
                if (Build.VERSION.SDK_INT >= 29) it.uri?.let { u -> runCatching { a.contentResolver.delete(u, null, null) } } else file?.delete()
                it.uri = null
                if (it.state != 3) { it.state = 2; toast("فشل التنزيل: ${it.name}") }
            }
        }.start()
    }

    fun show() {
        if (items.isEmpty()) { toast("لا توجد تنزيلات في هذه الجلسة"); return }
        fun line(i: Item) = i.name + "\n" + when (i.state) {
            0 -> if (i.total > 0) "${i.got * 100 / i.total}%  جارٍ التنزيل، اضغط للإيقاف" else android.text.format.Formatter.formatShortFileSize(a, i.got) + "  جارٍ التنزيل، اضغط للإيقاف"
            1 -> if (i.uri != null) "اكتمل، اضغط للفتح" else "اكتمل، في مجلد التنزيلات"
            2 -> "فشل"; else -> "أُوقف"
        }
        AlertDialog.Builder(a).setTitle("التنزيلات").setItems(items.map { line(it) }.toTypedArray<CharSequence>()) { _, n ->
            val i = items[n]
            if (i.state == 0) i.state = 3
            else i.uri?.takeIf { _ -> i.state == 1 }?.let { u ->
                a.leaving = true
                try { a.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(u, i.mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }
                catch (e: Exception) { toast("لا يوجد تطبيق يفتح هذا الملف") }
            }
        }.setNegativeButton("إغلاق", null).show()
    }

    private fun toast(t: String) = a.main.post { Toast.makeText(a, t, Toast.LENGTH_SHORT).show() }

    companion object {
        fun nameFrom(cd: String?): String? {
            cd ?: return null
            Regex("filename\\*\\s*=\\s*[^']*'[^']*'([^;]+)", RegexOption.IGNORE_CASE).find(cd)?.let { m ->
                return runCatching { URLDecoder.decode(m.groupValues[1].trim().replace("+", "%2B"), "UTF-8") }.getOrNull() }
            return Regex("filename\\s*=\\s*\"?([^\";]+)", RegexOption.IGNORE_CASE).find(cd)?.groupValues?.get(1)?.trim()
        }
        fun clean(n: String, mime: String? = null): String {
            var x = n.substringAfterLast('/').substringAfterLast('\\').replace(Regex("[\\x00-\\x1f:*?\"<>|\\u202a-\\u202e\\u2066-\\u2069]"), "_").trim('.', ' ').takeLast(120)
            if (x.isEmpty()) x = "download"
            if (!x.contains('.') && mime != null) MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)?.let { x += ".$it" }
            return x
        }
    }
}
