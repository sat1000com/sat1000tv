package com.kazzaz.sat1000

/**
 * Smart search: Arabic or Latin, with or without "ال", hamza/taa-marbuta variants, Arabic digits,
 * and Arabic <-> Latin by sound (الجزيرة finds "Al Jazeera", "mbc" finds "ام بي سي").
 */
object SmartSearch {
    private val tr = mapOf('ا' to "a", 'أ' to "a", 'إ' to "a", 'آ' to "a", 'ب' to "b", 'ت' to "t", 'ث' to "th", 'ج' to "j", 'ح' to "h", 'خ' to "kh",
        'د' to "d", 'ذ' to "th", 'ر' to "r", 'ز' to "z", 'س' to "s", 'ش' to "sh", 'ص' to "s", 'ض' to "d", 'ط' to "t", 'ظ' to "z", 'ع' to "a", 'غ' to "gh",
        'ف' to "f", 'ق' to "q", 'ك' to "k", 'ل' to "l", 'م' to "m", 'ن' to "n", 'ه' to "h", 'ة' to "h", 'و' to "w", 'ي' to "y", 'ى' to "a", 'ئ' to "y", 'ؤ' to "w", 'ء' to "")
    /** Plain form: lower case, Arabic letter variants unified, tashkeel/kashida removed, Arabic digits -> 0-9. */
    fun norm(s: String): String {
        val b = StringBuilder()
        for (ch in s.lowercase()) when (ch) {
            in '\u064B'..'\u065F', '\u0640' -> {}
            'أ', 'إ', 'آ' -> b.append('ا'); 'ة' -> b.append('ه'); 'ى' -> b.append('ي')
            in '٠'..'٩' -> b.append('0' + (ch - '٠'))
            else -> b.append(ch)
        }
        return b.toString().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
    }
    /** Sound skeleton: Arabic -> Latin, "al"/"el" removed, vowels and spaces dropped, similar sounds merged. */
    fun skel(s: String): String {
        val b = StringBuilder()
        for (w in norm(s).split(" ")) {
            var x = w.map { c -> tr[c] ?: c.toString() }.joinToString("")
            if (x.length > 3 && (x.startsWith("al") || x.startsWith("el"))) x = x.substring(2)
            b.append(x)
        }
        return b.toString().replace("q", "k").replace("c", "k").replace("x", "ks").replace("ph", "f").replace("th", "t").replace("kh", "h").replace("gh", "g")
            .replace("j", "g").replace("z", "s").replace(Regex("[aeiouyw]"), "").replace(Regex("(.)\\1+"), "$1")
    }
    /** Score for ordering results: 0 = no match, higher = better (exact > starts with > contains > sounds like). */
    private val cache = java.util.concurrent.ConcurrentHashMap<String, Pair<String, String>>()
    fun score(name: String, q: String): Int {
        val nq = norm(q); if (nq.isEmpty()) return 1
        val (nn, sk) = cache.getOrPut(name) { norm(name).let { it to skel(name) } }
        val nn2 = nn.removePrefix("ال")
        return when {
            nn == nq || nn2 == nq.removePrefix("ال") -> 100
            nn.startsWith(nq) || nn2.startsWith(nq.removePrefix("ال")) -> 80
            nn.split(" ").any { it.removePrefix("ال").startsWith(nq.removePrefix("ال")) } -> 60
            nn.contains(nq) || nn.replace(" ", "").contains(nq.replace(" ", "")) -> 40
            else -> { val sq = skel(q); if (sq.length >= 2 && sk.startsWith(sq)) 30 else if (sq.length >= 2 && sk.contains(sq)) 20 else 0 }
        }
    }
    /** fast version for searching thousands of names: the query is prepared once */
    class Q(q: String) { val nq = norm(q); val nq2 = nq.removePrefix("ال"); val nqs = nq.replace(" ", ""); val sq = skel(q) }
    fun score(name: String, q: Q): Int {
        if (q.nq.isEmpty()) return 1
        val (nn, sk) = cache.getOrPut(name) { norm(name).let { it to skel(name) } }
        val nn2 = nn.removePrefix("ال")
        return when {
            nn == q.nq || nn2 == q.nq2 -> 100
            nn.startsWith(q.nq) || nn2.startsWith(q.nq2) -> 80
            nn.split(" ").any { it.removePrefix("ال").startsWith(q.nq2) } -> 60
            nn.contains(q.nq) || nn.replace(" ", "").contains(q.nqs) -> 40
            q.sq.length >= 2 && sk.startsWith(q.sq) -> 30
            q.sq.length >= 2 && sk.contains(q.sq) -> 20
            else -> 0
        }
    }
    fun match(name: String, q: String): Boolean {
        val nq = norm(q); if (nq.isEmpty()) return true
        val nn = norm(name)
        if (nn.contains(nq) || nn.replace(" ", "").contains(nq.replace(" ", ""))) return true
        val sq = skel(q); return sq.length >= 2 && skel(name).contains(sq)
    }
}
