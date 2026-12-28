package site.kazzaz.app

import android.content.Context
import android.net.Uri
import android.os.Bundle

/** الرقم الأحمر على أيقونة التطبيق (هواوي وهونر): الرسائل غير المقروءة والإعلانات الجديدة منذ آخر زيارة */
object IconBadge {
    private const val KEY = "lastAd"
    fun fresh(l: List<AdCard>, last: Int): Int = if (last <= 0) 0 else l.map { it.id }.distinct().count { it > last }
    /** فتح الرئيسية يعني أن الجديد شوهد */
    fun seen(c: Context, l: List<AdCard>) { val m = l.maxOfOrNull { it.id } ?: 0; if (m > Store.sp.getInt(KEY, 0)) Store.sp.edit().putInt(KEY, m).apply(); set(c, Store.unread) }
    fun last() = Store.sp.getInt(KEY, 0)
    fun set(c: Context, n: Int) { val b = Bundle().apply { putString("package", c.packageName); putString("class", "site.kazzaz.app.MainActivity"); putInt("badgenumber", n.coerceIn(0, 99)) }
        for (a in listOf("com.huawei.android.launcher.settings", "com.hihonor.android.launcher.settings")) if (runCatching { c.contentResolver.call(Uri.parse("content://$a/badge/"), "change_badge", null, b) }.isSuccess) return }
}
