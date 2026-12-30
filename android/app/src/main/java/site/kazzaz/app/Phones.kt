package site.kazzaz.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** الاسم التجاري من رمز الطراز: SM-A225F هو Galaxy A22. القائمة من android-device-list (MIT) */
object Phones {
    private var map: Map<String, String> = emptyMap()
    fun read(l: Sequence<String>): Map<String, String> = HashMap<String, String>().also { m -> l.forEach { val i = it.indexOf('\t'); if (i > 0) m[it.substring(0, i)] = it.substring(i + 1) } }
    suspend fun load(c: Context) { if (map.isEmpty()) map = withContext(Dispatchers.IO) { runCatching { c.assets.open("phones.txt").bufferedReader().useLines { read(it) } }.getOrDefault(emptyMap()) } }
    /** «Samsung SM-A225F» إلى «Samsung Galaxy A22». فارغ إن لم نعرفه */
    fun name(full: String, m: Map<String, String> = map): String { val maker = full.substringBefore(' '); val code = full.substringAfter(' ', ""); val a = code.lowercase(); val b = full.lowercase()
        val n = m[a] ?: m[b] ?: (if (a.length >= 7) m[a.take(7) + "*"] else null) ?: return ""; return if (n.startsWith(maker, true)) n else "$maker $n" }
}
