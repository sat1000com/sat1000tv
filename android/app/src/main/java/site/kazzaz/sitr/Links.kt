package site.kazzaz.sitr

import android.net.Uri

/** Pure address logic: what the person typed, and where Google/YouTube addresses really go. */
object Links {
    private val GOOGLE = Regex("(^|\\.)google\\.(com?\\.)?[a-z]{2,3}$")
    fun host(u: String?): String = (Uri.parse(u ?: "").host ?: "").lowercase().removePrefix("www.")
    private fun under(h: String, d: String) = h == d || h.endsWith(".$d")
    fun isYoutube(h: String) = under(h, "youtube.com") || h == "youtu.be" || under(h, "youtube-nocookie.com")
    fun isGoogle(h: String) = GOOGLE.containsMatchIn(h)

    fun search(q: String, p: Prefs) = Prefs.ENGINES.getValue(p.engine).replace("%s", Uri.encode(q))

    fun fromInput(raw: String, p: Prefs): String {
        val t = raw.trim()
        if (Regex("^(https?|about|data|file|blob):", RegexOption.IGNORE_CASE).containsMatchIn(t)) return t
        val looksLikeHost = !t.contains(' ') &&
            Regex("^([\\p{L}\\p{N}-]+\\.)+[\\p{L}]{2,}(:\\d+)?([/?#].*)?$|^localhost(:\\d+)?(/.*)?$|^\\d{1,3}(\\.\\d{1,3}){3}(:\\d+)?(/.*)?$").matches(t)
        return if (looksLikeHost) "https://$t" else search(t, p)
    }

    /** Returns the private replacement for [url], or null when it can load as it is. */
    fun rewrite(url: String, p: Prefs): String? {
        val u = Uri.parse(url)
        if (u.scheme != "https" && u.scheme != "http") return null
        val h = host(url)
        if (p.ytProxy && isYoutube(h)) return toInstance(u, h, p.instance)
        if (p.ytProxy && url.startsWith(p.instance) && u.path == "/watch" && u.getQueryParameter("local") == null)
            return u.buildUpon().appendQueryParameter("local", "true").build().toString()
        if (p.google && isGoogle(h)) {
            val path = u.path ?: ""
            if (path == "/search") u.getQueryParameter("q")?.let { return search(it, p) }
            if (path == "/url") (u.getQueryParameter("q") ?: u.getQueryParameter("url"))
                ?.takeIf { it.startsWith("http") }?.let { return rewrite(it, p) ?: it }
        }
        return null
    }

    private fun toInstance(u: Uri, h: String, inst: String): String {
        val seg = u.pathSegments
        val t = (u.getQueryParameter("t") ?: u.getQueryParameter("start"))?.let { "&t=" + Uri.encode(it) } ?: ""
        val id = when {
            h == "youtu.be" -> seg.firstOrNull()
            seg.firstOrNull() in listOf("shorts", "live", "embed", "v") -> seg.getOrNull(1)
            u.path == "/watch" -> u.getQueryParameter("v")
            else -> null
        }
        val list = u.getQueryParameter("list")?.let { "&list=" + Uri.encode(it) } ?: ""
        if (id != null) return "$inst/watch?v=${Uri.encode(id)}$list$t&local=true"
        u.getQueryParameter("search_query")?.let { return "$inst/search?q=" + Uri.encode(it) }
        val path = u.encodedPath ?: "/"
        return when {
            path == "/playlist" -> "$inst/playlist?" + (u.encodedQuery ?: "")
            path.startsWith("/@") || path.startsWith("/channel/") || path.startsWith("/c/") || path.startsWith("/user/") -> inst + path
            else -> "$inst/feed/popular"
        }
    }
}
