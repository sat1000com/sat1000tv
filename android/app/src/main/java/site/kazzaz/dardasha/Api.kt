package site.kazzaz.dardasha

import android.content.Context
import android.graphics.*
import android.util.LruCache
import android.widget.ImageView
import org.json.JSONObject
import java.io.*
import java.net.*
import java.util.concurrent.Executors

object Api {
    const val BASE = "https://kazzaz.site/dardasha/api.php"
    var token = ""; var myId = 0; var myName = ""
    val pool = Executors.newFixedThreadPool(4)
    var cfg = JSONObject()

    fun load(c: Context) { val p = c.getSharedPreferences("dd", 0); token = p.getString("t", "")!!; myId = p.getInt("id", 0); myName = p.getString("n", "")!! }
    fun save(c: Context) { c.getSharedPreferences("dd", 0).edit().putString("t", token).putInt("id", myId).putString("n", myName).apply() }

    fun enc(m: Map<String, Any>) = m.entries.joinToString("&") { URLEncoder.encode(it.key, "UTF-8") + "=" + URLEncoder.encode(it.value.toString(), "UTF-8") }

    fun call(a: String, p: Map<String, Any> = emptyMap()): JSONObject = try {
        val c = URL(BASE).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 15000; c.readTimeout = 20000
        c.outputStream.use { it.write(enc(p + mapOf("a" to a, "token" to token)).toByteArray()) }
        JSONObject(c.inputStream.bufferedReader().readText())
    } catch (e: Exception) { JSONObject().put("ok", false).put("error", "تحقق من الاتصال بالإنترنت") }

    fun sendImage(to: Int, room: Int, bytes: ByteArray) = sendFile(to, room, "img", "p.jpg", "image/jpeg", bytes)
    fun sendFile(to: Int, room: Int, field: String, fname: String, mime: String, bytes: ByteArray, action: String = "send", extra: Map<String, Any> = emptyMap()): JSONObject = try {
        val b = "----dd" + System.currentTimeMillis()
        val c = URL(BASE).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.setRequestProperty("Content-Type", "multipart/form-data; boundary=$b")
        DataOutputStream(c.outputStream).use { o ->
            for ((k, v) in mapOf("a" to action, "token" to token, "to" to to, "room" to room) + extra)
                o.write("--$b\r\nContent-Disposition: form-data; name=\"$k\"\r\n\r\n$v\r\n".toByteArray())
            o.write("--$b\r\nContent-Disposition: form-data; name=\"$field\"; filename=\"$fname\"\r\nContent-Type: $mime\r\n\r\n".toByteArray())
            o.write(bytes); o.write("\r\n--$b--\r\n".toByteArray())
        }
        JSONObject(c.inputStream.bufferedReader().readText())
    } catch (e: Exception) { JSONObject().put("ok", false).put("error", "فشل الرفع") }

    private val cache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) { override fun sizeOf(k: String, v: Bitmap) = v.byteCount }
    fun image(v: ImageView, url: String) {
        v.tag = url; cache.get(url)?.let { v.setImageBitmap(it); return }
        v.setImageDrawable(null)
        pool.execute {
            runCatching {
                val bytes = URL(url).readBytes()
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
                var s = 1; while (o.outWidth / s > 800) s *= 2
                val bm = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = s })!!
                cache.put(url, bm); v.post { if (v.tag == url) v.setImageBitmap(bm) }
            }
        }
    }
}
