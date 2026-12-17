package com.kazzaz.sat1000

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * App design chosen by the manager inside the app (sizes, columns, hidden / moved items) and published
 * to the website for every member. cfg.ui = published design; prefs "uiDraft" = manager's live preview.
 */
object Design {
    fun ui(c: Context): JSONObject {
        if (Repo.isManager(c)) Repo.getStr(c, "uiDraft").takeIf { it.startsWith("{") }?.let { return try { JSONObject(it) } catch (_: Exception) { JSONObject() } }
        return Repo.cfg.optJSONObject("ui") ?: JSONObject()
    }
    fun draft(c: Context) = try { JSONObject(Repo.getStr(c, "uiDraft").ifEmpty { (Repo.cfg.optJSONObject("ui") ?: JSONObject()).toString() }) } catch (_: Exception) { JSONObject() }
    fun saveDraft(c: Context, o: JSONObject) = Repo.putStr(c, "uiDraft", o.toString())
    fun int(c: Context, k: String, def: Int) = ui(c).optInt(k, def)
    fun dbl(c: Context, k: String, def: Double) = ui(c).optDouble(k, def)
    fun list(c: Context, k: String): List<String> = ui(c).optJSONArray(k)?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
    fun moved(c: Context): Map<String, String> = ui(c).optJSONObject("moveCards")?.let { o -> o.keys().asSequence().associateWith { o.optString(it) } } ?: emptyMap()

    /** Publish the draft for everyone (needs the panel password of manager mode). Blocking. */
    fun publish(c: Context): Boolean = try {
        val d = draft(c)
        val con = URL("https://kazzaz.site/sapro/admin/ui_apply.php").openConnection() as HttpURLConnection
        con.connectTimeout = 10000; con.readTimeout = 20000; con.doOutput = true; con.requestMethod = "POST"
        con.setRequestProperty("X-Pass", Repo.getStr(c, "mgrPass")); con.setRequestProperty("Content-Type", "application/json")
        con.outputStream.use { it.write(JSONObject().put("ui", d).toString().toByteArray()) }
        val ok = con.responseCode == 200
        if (ok) { Repo.cfg.put("ui", d); Repo.sp(c).edit().remove("uiDraft").putString("cfgCache", Repo.cfg.toString()).apply() }
        ok
    } catch (_: Throwable) { false }

    fun toggleIn(o: JSONObject, k: String, v: String) { val a = o.optJSONArray(k) ?: JSONArray(); val l = (0 until a.length()).map { a.optString(it) }.toMutableList(); if (!l.remove(v)) l.add(v); o.put(k, JSONArray(l)) }
}
