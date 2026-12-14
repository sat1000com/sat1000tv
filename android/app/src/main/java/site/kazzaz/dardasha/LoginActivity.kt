package site.kazzaz.dardasha

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class LoginActivity : AppCompatActivity() {
    private var register = false
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        Api.load(this); Ui.applyTheme(this)
        if (Api.token.isNotEmpty()) { startActivity(Intent(this, MainActivity::class.java)); finish(); return }
        val d = { v: Int -> Ui.dp(this, v) }
        val root = ScrollView(this).apply { setBackgroundColor(Ui.green); isFillViewport = true }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(d(28), d(40), d(28), d(40)) }
        root.addView(col)
        col.addView(Ui.flag(this, 90).apply { layoutParams = LinearLayout.LayoutParams(d(150), d(90)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = d(18) } })
        col.addView(Ui.text(this, "دردشة بلدنا", 30f, Color.WHITE, true).apply { gravity = Gravity.CENTER })
        col.addView(Ui.text(this, "بيتك وأهلك — دردشة أهل بلدنا", 14f, Color.parseColor("#D8F0E0")).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, d(26)) })
        fun field(h: String, type: Int) = EditText(this).apply {
            hint = h; inputType = type; setPadding(d(16), d(14), d(16), d(14)); background = Ui.round(Color.WHITE, d(12).toFloat())
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = d(12) } }
        val name = field("الاسم", InputType.TYPE_CLASS_TEXT)
        val phone = field("رقم الهاتف", InputType.TYPE_CLASS_PHONE)
        val pass = field("كلمة السر", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        col.addView(name); col.addView(phone); col.addView(pass)
        val btn = Button(this).apply { setTextColor(Ui.green); textSize = 17f; background = Ui.round(Color.WHITE, d(12).toFloat()) }
        col.addView(btn, LinearLayout.LayoutParams(-1, d(54)))
        val sw = Ui.text(this, "", 15f, Color.WHITE).apply { gravity = Gravity.CENTER; setPadding(0, d(20), 0, 0) }
        col.addView(sw)
        fun mode() { name.visibility = if (register) 0 else 8; btn.text = if (register) "إنشاء حساب" else "دخول"
            sw.text = if (register) "عندك حساب؟ سجّل الدخول" else "ما عندك حساب؟ أنشئ حساب جديد" }
        mode(); sw.setOnClickListener { register = !register; mode() }
        btn.setOnClickListener {
            btn.isEnabled = false
            val p = mutableMapOf<String, Any>("phone" to phone.text.toString(), "pass" to pass.text.toString())
            if (register) p["name"] = name.text.toString()
            Api.pool.execute {
                val r = Api.call(if (register) "register" else "login", p)
                runOnUiThread {
                    btn.isEnabled = true
                    if (r.optBoolean("ok")) {
                        Api.token = r.getString("token"); Api.myId = r.getInt("id"); Api.myName = r.getString("name"); Api.save(this)
                        startActivity(Intent(this, MainActivity::class.java)); finish()
                    } else Toast.makeText(this, r.optString("error"), Toast.LENGTH_LONG).show()
                }
            }
        }
        setContentView(root)
    }
}
