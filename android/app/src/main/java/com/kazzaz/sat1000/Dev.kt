package com.kazzaz.sat1000

import android.content.Context
import android.graphics.Bitmap
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** «جهازي»: each device has a MAC-style number + 6-digit code. Playlists added on kazzaz.site/sapro/device.php
 *  appear in the app; favourites, history and the user's own edits are backed up there and come back on a new install. */
object Dev {
    private const val API = "https://kazzaz.site/sapro/dev.php"
    const val PAGE = "https://kazzaz.site/sapro/device.php"
    fun id(c: Context): String {
        val a = android.provider.Settings.Secure.getString(c.contentResolver, android.provider.Settings.Secure.ANDROID_ID) ?: "sat1000"
        val h = java.security.MessageDigest.getInstance("MD5").digest(a.toByteArray())
        return (0 until 6).joinToString(":") { String.format("%02X", h[it].toInt() and 0xFF) }
    }
    private fun aid(c: Context) = android.provider.Settings.Secure.getString(c.contentResolver, android.provider.Settings.Secure.ANDROID_ID) ?: "sat1000"
    private fun sha(t: String) = java.security.MessageDigest.getInstance("SHA-256").digest(t.toByteArray()).joinToString("") { String.format("%02x", it.toInt() and 0xFF) }
    /** fixed per device (same after reinstall), so the code shown never stops matching the site */
    fun key(c: Context): String = (100000 + (sha("sat1000k|" + aid(c)).substring(0, 12).toLong(16) % 900000)).toString()
    private fun proof(c: Context) = sha("sat1000p|" + aid(c))
    fun link(c: Context) = "$PAGE?id=${id(c)}&k=${key(c)}"
    private fun q(c: Context) = "id=" + URLEncoder.encode(id(c), "UTF-8") + "&k=" + key(c) + "&app=1&p=" + proof(c)

    /** this device's own playlists, as extra «sources» */
    fun sources(c: Context): JSONArray { val out = JSONArray(); val ext = Lic.extM3u(c)
        try { val a = JSONArray(Repo.getStr(c, "devLists").ifEmpty { "[]" })
            for (i in 0 until a.length()) a.optJSONObject(i)?.let { if (it.optBoolean("on", true) && it.optString("url") != ext) out.put(JSONObject().put("name", it.optString("name")).put("url", it.optString("url")).put("section", it.optString("section", "live")).put("on", true)) } } catch (_: Exception) {}
        return out }

    /** download this device's lists (+ restore the backup once on a fresh install). true = lists changed */
    fun fetch(c: Context): Boolean = try {
        val fresh = Repo.getArr(c, "favs").length() == 0 && Repo.getStr(c, "devRestored").isEmpty()
        val j = JSONObject(Repo.httpGet("$API?" + q(c) + "&model=" + URLEncoder.encode(android.os.Build.MODEL ?: "", "UTF-8") + if (fresh) "&withBackup=1" else ""))
        var changed = false
        if (j.optBoolean("ok")) {
            // previous lists already typed inside the app → saved to the device page once
            val ext = Lic.extM3u(c); val arr = j.optJSONArray("playlists") ?: JSONArray()
            if (ext.startsWith("http") && (0 until arr.length()).none { arr.optJSONObject(it)?.optString("url") == ext }) try {
                val body = q(c) + "&act=add&section=live&name=" + URLEncoder.encode("قائمتي السابقة", "UTF-8") + "&url=" + URLEncoder.encode(ext, "UTF-8")
                val con = URL(API).openConnection() as HttpURLConnection
                con.connectTimeout = 10000; con.readTimeout = 10000; con.doOutput = true; con.requestMethod = "POST"
                con.setRequestProperty("Content-Type", "application/x-www-form-urlencoded"); con.outputStream.use { it.write(body.toByteArray()) }
                JSONObject(con.inputStream.bufferedReader().readText()).optJSONArray("playlists")?.let { j.put("playlists", it) }; con.disconnect()
            } catch (_: Exception) {}
            val pl = j.optJSONArray("playlists")?.toString() ?: "[]"
            if (pl != Repo.getStr(c, "devLists")) { Repo.putStr(c, "devLists", pl); changed = true }
            // 📦 packages: folders of packages this device doesn't have are hidden
            Repo.putStr(c, "devPkN", j.optJSONArray("pkNames")?.toString() ?: "[]")
            val dn = j.optJSONArray("deny")?.toString() ?: "[]"
            if (dn != Repo.getStr(c, "devDeny")) { Repo.putStr(c, "devDeny", dn); Repo.invalidateCustom(); changed = true }
            j.optJSONObject("backup")?.let { b -> restore(c, b, false); Repo.putStr(c, "devRestored", "1"); changed = true }
        }
        changed
    } catch (_: Exception) { false }

    private val KEYS = listOf("favs", "recent")
    /** never copied: caches, this device's identity, licence & paid flags (those come from the server) */
    private val SKIP = setOf("cfgCache", "counts", "dataTs", "srcOnly", "srcSig", "manUrls", "devKey", "devBakSig", "devLists", "devRestored", "devId", "devDeny", "devPkN",
        "wx", "wxT", "diagLog", "actChk", "actCode", "actExp", "actPass", "editOn", "ownM3u", "last", "recOn", "liveTrPaid", "fbCode", "fbTv", "fbTvCode")
    private val FILES = listOf("sat", "resume")
    private fun dump(c: Context): JSONObject { val all = JSONObject()
        for (f in FILES) { val o = JSONObject()
            c.getSharedPreferences(f, Context.MODE_PRIVATE).all.forEach { (k, v) ->
                if (k in SKIP || k.startsWith("seen_") || v == null) return@forEach
                val t = when (v) { is String -> if (v.length > 300_000) return@forEach else "s"; is Boolean -> "b"; is Int -> "i"; is Long -> "l"; is Float -> "f"; else -> return@forEach }
                o.put(k, JSONObject().put("t", t).put("v", v)) }
            all.put(f, o) }
        return JSONObject().put("v", 2).put("at", System.currentTimeMillis()).put("model", android.os.Build.MODEL ?: "").put("all", all) }
    /** full backup of everything the user did in the app (favourites, history, resume points, edits, design, lists, settings) */
    fun backup(c: Context, force: Boolean = false, done: ((Boolean) -> Unit)? = null) { Thread { var ok = false; try {
        val b = dump(c); val sig = b.optJSONObject("all").toString().hashCode().toString()
        if (!force && sig == Repo.getStr(c, "devBakSig")) { ok = true; return@Thread }
        val con = URL("$API?" + q(c) + "&act=backup").openConnection() as HttpURLConnection
        con.connectTimeout = 10000; con.readTimeout = 20000; con.doOutput = true; con.requestMethod = "POST"; con.setRequestProperty("Content-Type", "application/json")
        con.outputStream.use { it.write(b.toString().toByteArray()) }
        ok = con.responseCode == 200 && JSONObject(con.inputStream.bufferedReader().readText()).optBoolean("ok")
        if (ok) Repo.putStr(c, "devBakSig", sig); con.disconnect()
    } catch (_: Exception) {} finally { done?.invoke(ok) } }.start() }
    /** overwrite = full restore (button); otherwise only fills what is empty (fresh install) */
    private fun restore(c: Context, b: JSONObject, overwrite: Boolean = false): Int { var n = 0
        val all = b.optJSONObject("all")
        if (all == null) { // old format (18.6)
            KEYS.forEach { k -> b.optJSONArray(k)?.let { if (overwrite || Repo.getArr(c, k).length() == 0) { Repo.putArr(c, k, it); n++ } } }
            return n }
        for (f in FILES) { val o = all.optJSONObject(f) ?: continue; val sp = c.getSharedPreferences(f, Context.MODE_PRIVATE); val e = sp.edit()
            o.keys().forEach { k -> if (k in SKIP) return@forEach; if (!overwrite && sp.contains(k) && !(k in KEYS && Repo.getArr(c, k).length() == 0)) return@forEach
                val x = o.optJSONObject(k) ?: return@forEach
                when (x.optString("t")) { "s" -> e.putString(k, x.optString("v")); "b" -> e.putBoolean(k, x.optBoolean("v")); "i" -> e.putInt(k, x.optInt("v"))
                    "l" -> e.putLong(k, x.optLong("v")); "f" -> e.putFloat(k, x.optDouble("v").toFloat()) }; n++ }
            e.commit() }
        return n }
    /** button «استرجاع كامل»: returns number of restored items, -1 if no backup */
    fun restoreAll(c: Context): Int = try {
        val j = JSONObject(Repo.httpGet("$API?" + q(c) + "&withBackup=1")); val b = j.optJSONObject("backup")
        if (b == null) -1 else restore(c, b, true).also { Repo.putStr(c, "devRestored", "1") }
    } catch (_: Exception) { -1 }

    fun qr(text: String, size: Int): Bitmap? = try {
        val m = com.google.zxing.qrcode.QRCodeWriter().encode(text, com.google.zxing.BarcodeFormat.QR_CODE, size, size, mapOf(com.google.zxing.EncodeHintType.MARGIN to 1))
        val px = IntArray(size * size) { i -> if (m[i % size, i / size]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
        Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
    } catch (_: Exception) { null }
}
