package com.kazzaz.sat1000

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import coil.load
import org.json.JSONArray
import org.json.JSONObject

/** قسم «فيسبوك»: QR ورمز لربط الهاتف بهذه الشاشة، والفيديوهات التي أُرسلت إليها. */
class FbActivity : AppCompatActivity() {
    private val phone by lazy { resources.configuration.smallestScreenWidthDp < 600 }
    private fun d(v: Float) = Ui.dp(this, v)
    private lateinit var box: LinearLayout
    private lateinit var list: LinearLayout
    private lateinit var status: TextView
    private var shownIp: String? = null
    private var ticket = 0

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        val sc = ScrollView(this).apply { isFillViewport = true; background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFF12284A.toInt(), 0xFF081324.toInt())) }
        val col = Ui.row(this, true).apply { gravity = Gravity.TOP; layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(d(if (phone) 16f else 40f), d(if (phone) 12f else 26f), d(if (phone) 16f else 40f), d(20f)) }
        sc.addView(col); setContentView(sc)
        col.addView(Ui.text(this, "فيسبوك على الشاشة", if (phone) 22f else 32f, Ui.GOLD, true).apply { typeface = Ui.HEAVY })
        box = Ui.row(this, false).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(d(18f), d(16f), d(18f), d(16f)); background = Ui.round(0xFF0F1F3A.toInt(), d(18f).toFloat(), 0x88D9B44A.toInt(), d(1f)) }
        col.addView(box, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(12f) })
        status = Ui.text(this, "", 17f, 0xFFF0CF74.toInt(), true).apply { visibility = View.GONE; setPadding(0, d(12f), 0, 0) }
        col.addView(status)
        val bar = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL }
        bar.addView(btn("✍ كتابة رابط") { typeLink() })
        bar.addView(btn("📤 إرسال إلى شاشة أخرى") { startActivity(Intent(this, FbShareActivity::class.java)) })
        bar.addView(btn("🔑 رمز جديد") { FbHub.newCode(this); fillBox() })
        col.addView(bar, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(14f) })
        list = Ui.row(this, true); col.addView(list, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(14f) })
        bar.getChildAt(0).post { bar.getChildAt(0).requestFocus() }
    }
    private fun btn(t: String, f: () -> Unit) = Ui.text(this, t, if (phone) 14f else 17f, Color.WHITE, true).apply {
        isFocusable = true; isClickable = true; gravity = Gravity.CENTER; setPadding(d(18f), d(11f), d(18f), d(11f))
        background = Ui.focusBg(context, 0xFF1C3558.toInt(), 0xFF2A4C80.toInt(), Ui.GOLD); setOnClickListener { f() }
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginEnd = d(10f) } }

    private fun fillBox() {
        val ip = FbHub.ip(); shownIp = ip; box.removeAllViews()
        val ok = ip != null && FbHub.start(this)
        if (!ok) { box.addView(Ui.text(this, if (ip == null) "هذه الشاشة غير متصلة بواي فاي أو كابل إنترنت.\nوصّلها بنفس شبكة الهاتف ثم افتح هذا القسم من جديد." else "تعذّر فتح الربط. أغلق التطبيق وافتحه من جديد.", 18f)); return }
        val code = FbHub.code(this); val info = Ui.row(this, true).apply { gravity = Gravity.START }
        info.addView(Ui.text(this, "1. وصّل الهاتف بنفس واي فاي الشاشة\n2. امسح المربع بكاميرا الهاتف\n3. الصق رابط فيديو فيسبوك واضغط تشغيل", if (phone) 15f else 20f).apply { setLineSpacing(0f, 1.35f) })
        info.addView(Ui.text(this, "أو افتح في متصفح الهاتف:  \u2066$ip:${FbHub.PORT}\u2069", if (phone) 14f else 17f, 0xFFC9D1E3.toInt()).apply { setPadding(0, d(10f), 0, 0) })
        info.addView(Ui.text(this, "الرمز:  \u2066${code.take(3)} ${code.drop(3)}\u2069", if (phone) 22f else 32f, Ui.GOLD, true).apply { setPadding(0, d(8f), 0, 0) })
        box.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
        Dev.qr("http://$ip:${FbHub.PORT}/#$code", 420)?.let { bm -> box.addView(ImageView(this).apply { setImageBitmap(bm); background = Ui.round(Color.WHITE, d(10f).toFloat()); setPadding(d(6f), d(6f), d(6f), d(6f)); contentDescription = "QR" },
            LinearLayout.LayoutParams(d(if (phone) 140f else 210f), d(if (phone) 140f else 210f)).apply { marginStart = d(16f) }) }
    }
    private fun fillList() {
        list.removeAllViews(); val h = FbHub.hist(this)
        if (h.length() == 0) return
        list.addView(Ui.text(this, "فيديوهات أُرسلت سابقاً", if (phone) 16f else 20f, Color.WHITE, true).apply { setPadding(0, 0, 0, d(8f)) })
        for (i in 0 until h.length()) { val o = h.optJSONObject(i) ?: continue
            val r = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; isFocusable = true; isClickable = true; setPadding(d(8f), d(8f), d(14f), d(8f)); background = Ui.focusBg(context, 0xFF0F1F3A.toInt(), 0xFF1E3A66.toInt(), Ui.GOLD)
                setOnClickListener { play(o.optString("u")) }
                setOnLongClickListener { AlertDialog.Builder(this@FbActivity).setMessage("حذف هذا الفيديو من القائمة؟").setPositiveButton("حذف") { _, _ -> FbHub.forget(this@FbActivity, o.optString("u")); fillList() }.setNegativeButton("إلغاء", null).show(); true } }
            r.addView(ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; background = Ui.round(0xFF1C3558.toInt(), d(8f).toFloat()); if (o.optString("l").startsWith("http")) load(o.optString("l")) }, LinearLayout.LayoutParams(d(112f), d(63f)))
            r.addView(Ui.text(this, o.optString("n"), if (phone) 14f else 18f).apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = d(14f) })
            list.addView(r, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = d(8f) }) }
    }
    private fun typeLink() {
        val e = EditText(this).apply { hint = "https://www.facebook.com/..."; inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI; textDirection = View.TEXT_DIRECTION_LTR }
        AlertDialog.Builder(this).setTitle("رابط فيديو فيسبوك").setView(e).setPositiveButton("تشغيل") { _, _ ->
            val u = Facebook.find(e.text.toString()); if (u == null) Toast.makeText(this, "هذا ليس رابط فيسبوك", Toast.LENGTH_LONG).show() else play(u) }.setNegativeButton("إلغاء", null).show()
    }

    /** يُستدعى من أي خيط: يجلب الفيديو ثم يفتحه (ويغلق الفيديو السابق إن كان يعمل). */
    private fun play(u: String) { runOnUiThread {
        val my = ++ticket; status.text = "⏳ جارِ فتح الفيديو..."; status.visibility = View.VISIBLE
        if (!FbHub.front) Toast.makeText(this, "⏳ وصل فيديو جديد من الهاتف", Toast.LENGTH_SHORT).show()
        Thread { val i = Facebook.info(u); FbHub.remember(this, u, i)
            runOnUiThread { if (my != ticket || isDestroyed || isFinishing) return@runOnUiThread
                status.visibility = View.GONE; fillList()
                if (!FbHub.front && FbHub.screen == null) return@runOnUiThread   // خرج المستخدم من التطبيق
                FbHub.screen?.fbClose()
                if (i.direct.isEmpty()) startActivity(Intent(this, FbWebActivity::class.java).putExtra("url", i.page).putExtra("title", i.title.ifEmpty { "فيديو فيسبوك" }))
                else { val a = JSONArray().put(JSONObject().put("u", u).put("n", i.title.ifEmpty { "فيديو فيسبوك" }).put("l", i.thumb).put("q", "").put("g", "").put("s", "movies"))
                    startActivity(Intent(this, PlayerActivity::class.java).putExtra("list", a.toString()).putExtra("idx", 0)) } } }.start()
    } }

    override fun onStart() { super.onStart(); FbHub.front = true }
    override fun onResume() { super.onResume(); FbHub.onVideo = { play(it) }
        if (box.childCount == 0 || shownIp != FbHub.ip()) fillBox() else FbHub.start(this); fillList() }
    override fun onStop() { super.onStop(); FbHub.front = false }
    override fun onDestroy() { super.onDestroy(); ticket++; FbHub.stop() }
}
