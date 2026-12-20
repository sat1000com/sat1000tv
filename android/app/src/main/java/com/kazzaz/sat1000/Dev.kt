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
    fun key(c: Context): String = Repo.getStr(c, "devKey").ifEmpty { (100000 + java.security.SecureRandom().nextInt(900000)).toString().also { Repo.putStr(c, "devKey", it) } }
    fun link(c: Context) = "$PAGE?id=${id(c)}&k=${key(c)}"
    private fun q(c: Context) = "id=" + URLEncoder.encode(id(c), "UTF-8") + "&k=" + key(c) + "&app=1"

    /** this device's own playlists, as extra «sources» */
    fun sources(c: Context): JSONArray { val out = JSONArray(); val ext = Lic.extM3u(c)
        try { val a = JSONArray(Repo.getStr(c, "devLists").ifEmpty { "[]" })
            for (i in 0 until a.length()) a.optJSONObject(i)?.let { if (it.optBoolean("on", true) && it.optString("url") != ext) out.put(JSONObject().put("name", it.optString("name")).put("url", it.optString("url")).put("section", it.optString("section", "live")).put("on", true)) } } catch (_: Exception) {}
        return out }

    /** download this device's lists (+ restore the backup once on a fresh install). true = lists changed */
    fun fetch(c: Context): Boolean = try {
        val fresh = Repo.getArr(c, "favs").length() == 0 && Repo.getStr(c, "devRestored").isEmpty()
        val j = JSONObject(Repo.httpGet("$API?" + q(c) + if (fresh) "&withBackup=1" else ""))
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
            j.optJSONObject("backup")?.let { b -> restore(c, b); Repo.putStr(c, "devRestored", "1"); changed = true }
        }
        changed
    } catch (_: Exception) { false }

    private val KEYS = listOf("favs", "recent")
    private val STR = listOf("myCustom", "design", "quality", "uiStyle", "extM3u")
    fun backup(c: Context) { Thread { try {
        val b = JSONObject(); KEYS.forEach { b.put(it, Repo.getArr(c, it)) }; STR.forEach { k -> Repo.getStr(c, k).takeIf { it.isNotEmpty() }?.let { b.put(k, it) } }
        val sig = b.toString().hashCode().toString(); if (sig == Repo.getStr(c, "devBakSig")) return@Thread
        val con = URL("$API?" + q(c) + "&act=backup").openConnection() as HttpURLConnection
        con.connectTimeout = 10000; con.readTimeout = 15000; con.doOutput = true; con.requestMethod = "POST"; con.setRequestProperty("Content-Type", "application/json")
        con.outputStream.use { it.write(b.toString().toByteArray()) }
        if (con.responseCode == 200) Repo.putStr(c, "devBakSig", sig); con.disconnect()
    } catch (_: Exception) {} }.start() }
    private fun restore(c: Context, b: JSONObject) {
        KEYS.forEach { k -> b.optJSONArray(k)?.let { if (it.length() > 0 && Repo.getArr(c, k).length() == 0) Repo.putArr(c, k, it) } }
        STR.forEach { k -> b.optString(k).takeIf { it.isNotEmpty() && Repo.getStr(c, k).isEmpty() }?.let { Repo.putStr(c, k, it) } }
    }

    fun qr(text: String, size: Int): Bitmap? = try {
        val m = com.google.zxing.qrcode.QRCodeWriter().encode(text, com.google.zxing.BarcodeFormat.QR_CODE, size, size, mapOf(com.google.zxing.EncodeHintType.MARGIN to 1))
        val px = IntArray(size * size) { i -> if (m[i % size, i / size]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
        Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
    } catch (_: Exception) { null }
}
