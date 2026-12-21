package site.kazzaz.sitr

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission
import org.mozilla.geckoview.GeckoSession.PromptDelegate
import org.mozilla.geckoview.GeckoSession.PromptDelegate.PromptResponse
import java.io.File
import java.util.Calendar

/** Everything a page may ask the person: permissions, dialogs, choices, files. */
class Asks(private val a: MainActivity) {
    private var permCb: GeckoSession.PermissionDelegate.Callback? = null
    private var filePrompt: Pair<PromptDelegate.FilePrompt, GeckoResult<PromptResponse>>? = null

    private fun has(x: String) = a.checkSelfPermission(x) == PackageManager.PERMISSION_GRANTED

    val permissions = object : GeckoSession.PermissionDelegate {
        override fun onAndroidPermissionsRequest(s: GeckoSession, ps: Array<out String>?, cb: GeckoSession.PermissionDelegate.Callback) {
            val need = (ps ?: emptyArray()).filterNot { has(it) }
            if (need.isEmpty()) { cb.grant(); return }
            permCb?.reject(); permCb = cb
            a.requestPermissions(need.toTypedArray(), REQ_PERM)
        }

        override fun onContentPermissionRequest(s: GeckoSession, perm: ContentPermission): GeckoResult<Int>? {
            val name = when (perm.permission) {
                GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION -> "معرفة موقعك الجغرافي"
                GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS -> "تشغيل فيديو محمي"
                GeckoSession.PermissionDelegate.PERMISSION_STORAGE_ACCESS -> "استخدام ملفات الارتباط بين المواقع"
                GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE -> return GeckoResult.fromValue(ContentPermission.VALUE_ALLOW)
                // Notifications need Google's push service, so they are never offered.
                else -> return GeckoResult.fromValue(ContentPermission.VALUE_DENY)
            }
            val r = GeckoResult<Int>()
            a.confirm("${Links.host(perm.uri)} يطلب $name", null, "سماح", "رفض") {
                r.complete(if (it) ContentPermission.VALUE_ALLOW else ContentPermission.VALUE_DENY)
            }
            return r
        }

        override fun onMediaPermissionRequest(s: GeckoSession, uri: String,
            video: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
            audio: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
            cb: GeckoSession.PermissionDelegate.MediaCallback) {
            val v = video?.firstOrNull(); val m = audio?.firstOrNull()
            val what = listOfNotNull(v?.let { "الكاميرا" }, m?.let { "الميكروفون" }).joinToString(" و")
            if ((v != null && !has(Manifest.permission.CAMERA)) || (m != null && !has(Manifest.permission.RECORD_AUDIO))) { cb.reject(); return }
            a.confirm("${Links.host(uri)} يطلب استخدام $what", null, "سماح", "رفض") { if (it) cb.grant(v, m) else cb.reject() }
        }
    }

    fun onPermissionResult(res: IntArray) {
        val ok = res.isNotEmpty() && res.all { it == PackageManager.PERMISSION_GRANTED }
        permCb?.let { if (ok) it.grant() else it.reject() }; permCb = null
    }

    /** Shows a dialog that always answers the page exactly once, also when dismissed. */
    private fun ask(p: PromptDelegate.BasePrompt, title: String?, msg: String?,
        build: AlertDialog.Builder.(answer: (PromptResponse) -> Unit) -> Unit): GeckoResult<PromptResponse> {
        val r = GeckoResult<PromptResponse>()
        var done = false
        val answer = { x: PromptResponse -> if (!done) { done = true; r.complete(x) } }
        val b = AlertDialog.Builder(a)
        if (!title.isNullOrBlank()) b.setTitle(title)
        if (!msg.isNullOrBlank()) b.setMessage(msg)
        b.build(answer)
        val d = b.create()
        d.setOnDismissListener { if (!done) { done = true; r.complete(p.dismiss()) } }
        d.show()
        return r
    }

    private fun field(hint: String?, value: String?, type: Int = InputType.TYPE_CLASS_TEXT) = EditText(a).apply {
        this.hint = hint; setText(value ?: ""); inputType = type
    }
    private fun box(vararg v: android.view.View) = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL; setPadding(a.dp(22), a.dp(8), a.dp(22), 0); v.forEach { addView(it, -1, -2) }
    }

    val prompts = object : PromptDelegate {
        override fun onAlertPrompt(s: GeckoSession, p: PromptDelegate.AlertPrompt) =
            ask(p, p.title, p.message) { _ -> setPositiveButton("حسناً", null) }

        override fun onButtonPrompt(s: GeckoSession, p: PromptDelegate.ButtonPrompt) = ask(p, p.title, p.message) { ans ->
            setPositiveButton("موافق") { _, _ -> ans(p.confirm(PromptDelegate.ButtonPrompt.Type.POSITIVE)) }
            setNegativeButton("إلغاء") { _, _ -> ans(p.confirm(PromptDelegate.ButtonPrompt.Type.NEGATIVE)) }
        }

        override fun onTextPrompt(s: GeckoSession, p: PromptDelegate.TextPrompt): GeckoResult<PromptResponse> {
            val e = field(null, p.defaultValue)
            return ask(p, p.title, p.message) { ans -> setView(box(e)); setPositiveButton("موافق") { _, _ -> ans(p.confirm(e.text.toString())) }; setNegativeButton("إلغاء", null) }
        }

        override fun onAuthPrompt(s: GeckoSession, p: PromptDelegate.AuthPrompt): GeckoResult<PromptResponse> {
            val onlyPass = p.authOptions.flags and PromptDelegate.AuthPrompt.AuthOptions.Flags.ONLY_PASSWORD != 0
            val u = field("اسم المستخدم", p.authOptions.username)
            val w = field("كلمة المرور", p.authOptions.password, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
            return ask(p, "تسجيل الدخول", p.message) { ans ->
                setView(if (onlyPass) box(w) else box(u, w))
                setPositiveButton("دخول") { _, _ -> ans(if (onlyPass) p.confirm(w.text.toString()) else p.confirm(u.text.toString(), w.text.toString())) }
                setNegativeButton("إلغاء", null)
            }
        }

        override fun onChoicePrompt(s: GeckoSession, p: PromptDelegate.ChoicePrompt): GeckoResult<PromptResponse> {
            val flat = ArrayList<PromptDelegate.ChoicePrompt.Choice>()
            fun add(cs: Array<out PromptDelegate.ChoicePrompt.Choice>) { for (c in cs) { val k = c.items; if (k != null) add(k) else if (!c.separator && !c.disabled) flat.add(c) } }
            add(p.choices)
            val names = flat.map { it.label }.toTypedArray<CharSequence>()
            return ask(p, p.title, null) { ans ->
                if (p.type == PromptDelegate.ChoicePrompt.Type.MULTIPLE) {
                    val on = BooleanArray(flat.size) { flat[it].selected }
                    setMultiChoiceItems(names, on) { _, i, v -> on[i] = v }
                    setPositiveButton("موافق") { _, _ -> ans(p.confirm(flat.filterIndexed { i, _ -> on[i] }.map { it.id }.toTypedArray())) }
                } else setSingleChoiceItems(names, flat.indexOfFirst { it.selected }) { d, i -> ans(p.confirm(flat[i].id)); d.dismiss() }
            }
        }

        override fun onDateTimePrompt(s: GeckoSession, p: PromptDelegate.DateTimePrompt): GeckoResult<PromptResponse> {
            val r = GeckoResult<PromptResponse>(); var done = false
            val fin = { x: PromptResponse -> if (!done) { done = true; r.complete(x) } }
            val n = Calendar.getInstance()
            val T = PromptDelegate.DateTimePrompt.Type.TIME; val L = PromptDelegate.DateTimePrompt.Type.DATETIME_LOCAL
            fun f(x: Int) = String.format(java.util.Locale.US, "%02d", x)
            fun time(pre: String) = TimePickerDialog(a, { _, h, m -> fin(p.confirm(pre + f(h) + ":" + f(m))) }, n[Calendar.HOUR_OF_DAY], n[Calendar.MINUTE], true)
                .apply { setOnCancelListener { fin(p.dismiss()) } }.show()
            if (p.type == T) time("") else DatePickerDialog(a, { _, y, m, d ->
                val day = "$y-${f(m + 1)}-${f(d)}"
                when (p.type) {
                    L -> time(day + "T")
                    PromptDelegate.DateTimePrompt.Type.MONTH -> fin(p.confirm("$y-${f(m + 1)}"))
                    PromptDelegate.DateTimePrompt.Type.WEEK -> {
                        val c = Calendar.getInstance().apply { firstDayOfWeek = Calendar.MONDAY; minimalDaysInFirstWeek = 4; set(y, m, d) }
                        fin(p.confirm("${c.weekYear}-W${f(c[Calendar.WEEK_OF_YEAR])}"))
                    }
                    else -> fin(p.confirm(day))
                }
            }, n[Calendar.YEAR], n[Calendar.MONTH], n[Calendar.DAY_OF_MONTH]).apply { setOnCancelListener { fin(p.dismiss()) } }.show()
            return r
        }

        override fun onColorPrompt(s: GeckoSession, p: PromptDelegate.ColorPrompt): GeckoResult<PromptResponse> {
            val e = field("#7FE3C4", p.defaultValue)
            return ask(p, "رمز اللون", null) { ans -> setView(box(e)); setPositiveButton("موافق") { _, _ ->
                val v = e.text.toString(); ans(if (Regex("^#[0-9a-fA-F]{6}$").matches(v)) p.confirm(v) else p.dismiss()) } }
        }

        override fun onFilePrompt(s: GeckoSession, p: PromptDelegate.FilePrompt): GeckoResult<PromptResponse>? {
            val r = GeckoResult<PromptResponse>()
            filePrompt?.let { it.second.complete(it.first.dismiss()) }
            filePrompt = p to r
            val types = p.mimeTypes?.filter { it.contains('/') }?.toTypedArray() ?: emptyArray()
            val i = Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType(if (types.size == 1) types[0] else "*/*")
                .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, p.type == PromptDelegate.FilePrompt.Type.MULTIPLE)
            if (types.size > 1) i.putExtra(Intent.EXTRA_MIME_TYPES, types)
            a.leaving = true
            try { a.startActivityForResult(i, REQ_FILE) } catch (e: Exception) { onFiles(Activity.RESULT_CANCELED, null) }
            return r
        }

        override fun onPopupPrompt(s: GeckoSession, p: PromptDelegate.PopupPrompt) = ask(p, "فتح نافذة جديدة؟", Links.host(p.targetUri)) { ans ->
            setPositiveButton("فتح") { _, _ -> ans(p.confirm(AllowOrDeny.ALLOW)) }
            setNegativeButton("منع") { _, _ -> ans(p.confirm(AllowOrDeny.DENY)) }
        }

        override fun onBeforeUnloadPrompt(s: GeckoSession, p: PromptDelegate.BeforeUnloadPrompt) = ask(p, "مغادرة الصفحة؟", "قد تضيع البيانات التي أدخلتها.") { ans ->
            setPositiveButton("مغادرة") { _, _ -> ans(p.confirm(AllowOrDeny.ALLOW)) }
            setNegativeButton("بقاء") { _, _ -> ans(p.confirm(AllowOrDeny.DENY)) }
        }

        override fun onRepostConfirmPrompt(s: GeckoSession, p: PromptDelegate.RepostConfirmPrompt) = ask(p, "إعادة إرسال النموذج؟", null) { ans ->
            setPositiveButton("إرسال") { _, _ -> ans(p.confirm(AllowOrDeny.ALLOW)) }
            setNegativeButton("إلغاء") { _, _ -> ans(p.confirm(AllowOrDeny.DENY)) }
        }
    }

    fun onFiles(code: Int, data: Intent?) {
        val (p, r) = filePrompt ?: return; filePrompt = null
        val src = ArrayList<Uri>()
        if (code == Activity.RESULT_OK) data?.clipData?.let { c -> for (i in 0 until c.itemCount) src.add(c.getItemAt(i).uri) } ?: data?.data?.let { src.add(it) }
        if (src.isEmpty()) { r.complete(p.dismiss()); return }
        Thread {
            // Gecko reads plain files, so picked documents are copied to the cache (cleared at start).
            val out = src.mapNotNull { copy(it) }
            a.main.post {
                r.complete(when {
                    out.isEmpty() -> p.dismiss()
                    p.type == PromptDelegate.FilePrompt.Type.MULTIPLE -> p.confirm(a, out.toTypedArray())
                    else -> p.confirm(a, out[0])
                })
            }
        }.start()
    }

    private fun copy(u: Uri): Uri? = try {
        var name = "file"
        a.contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) name = it.getString(0) ?: name }
        val dir = File(a.cacheDir, "up/" + System.nanoTime()).apply { mkdirs() }
        val f = File(dir, Downloads.clean(name))
        a.contentResolver.openInputStream(u)!!.use { i -> f.outputStream().use { i.copyTo(it) } }
        Uri.fromFile(f)
    } catch (e: Exception) { null }

    companion object { const val REQ_PERM = 11; const val REQ_FILE = 12 }
}
