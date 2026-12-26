package com.kazzaz.sat1000

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView

/** في الهاتف: «مشاركة» من فيسبوك ← «شاشة SAT 1000» ← الفيديو يعمل على التلفزيون. الرمز يُكتب مرة واحدة. */
class FbShareActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val d = { v: Float -> Ui.dp(this, v) }
        val shared = if (intent.action == Intent.ACTION_SEND) intent.getStringExtra(Intent.EXTRA_TEXT) ?: "" else ""
        val link = Facebook.find(shared)
        val col = Ui.row(this, true).apply { gravity = Gravity.TOP; layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(d(22f), d(20f), d(22f), d(20f)); background = Ui.round(0xFF0F1F3A.toInt(), d(18f).toFloat(), Ui.GOLD, d(1f)) }
        setContentView(ScrollView(this).apply { addView(col) }); window.setBackgroundDrawableResource(android.R.color.transparent); window.setLayout(minOf(d(420f), resources.displayMetrics.widthPixels - d(24f)), -2)
        col.addView(Ui.text(this, "إرسال إلى شاشة SAT 1000", 20f, Ui.GOLD, true))
        fun field(h: String, v: String, t: Int) = EditText(this).apply { hint = h; setText(v); inputType = t; textSize = 17f; setTextColor(Color.WHITE); setHintTextColor(0xFF8FA3C4.toInt()); textDirection = View.TEXT_DIRECTION_LTR
            background = Ui.focusBg(context, 0xFF081324.toInt(), 0xFF081324.toInt(), Ui.GOLD, d(12f).toFloat()); setPadding(d(12f), d(12f), d(12f), d(12f)) }.also { col.addView(it, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(12f) }) }
        val eu = field("رابط فيديو فيسبوك", link ?: shared, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        val saved = Repo.getStr(this, "fbTvCode")
        col.addView(Ui.text(this, "الرمز الظاهر في قسم «فيسبوك» على الشاشة", 14f, 0xFFC9D1E3.toInt()).apply { setPadding(0, d(12f), 0, 0) })
        val ek = field("000000", saved, InputType.TYPE_CLASS_NUMBER)
        val msg = Ui.text(this, "", 15f, 0xFFF0CF74.toInt()).apply { setPadding(0, d(10f), 0, 0) }
        var busy = false
        fun go() { if (busy) return
            val u = Facebook.find(eu.text.toString()); val k = ek.text.toString().filter { it.isDigit() }
            if (u == null) { msg.text = "هذا ليس رابط فيسبوك"; return }; if (k.length != 6) { msg.text = "الرمز 6 أرقام"; return }
            busy = true; msg.text = "⏳ جارِ الإرسال..."
            Thread { val e = FbHub.sendTo(applicationContext, u, k); runOnUiThread { busy = false; if (isFinishing) return@runOnUiThread
                msg.text = e.ifEmpty { "✅ وصل للشاشة" }; if (e.isEmpty()) msg.postDelayed({ finish() }, 1200) } }.start() }
        col.addView(Ui.text(this, "تشغيل على الشاشة", 18f, 0xFF2A1E05.toInt(), true).apply { gravity = Gravity.CENTER; isFocusable = true; isClickable = true; setPadding(0, d(13f), 0, d(13f))
            background = Ui.focusBg(context, Ui.GOLD, 0xFFF2CF62.toInt(), Color.WHITE, d(12f).toFloat()); setOnClickListener { go() } }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(14f) })
        col.addView(msg)
        if (link != null && saved.length == 6) go()   // مربوط من قبل: يُرسل مباشرة
    }
}
