package com.kazzaz.sat1000

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.widget.RemoteViews

/** 🌤 home-screen weather widget with the SAT 1000 logo */
class WxWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        updateAll(c)
        val pr = goAsync(); Thread { try { Weather.load(c); updateAll(c) } finally { pr.finish() } }.start()
    }
    companion object {
        fun updateAll(c: Context) {
            val m = AppWidgetManager.getInstance(c); val ids = m.getAppWidgetIds(ComponentName(c, WxWidget::class.java)); if (ids.isEmpty()) return
            val v = RemoteViews(c.packageName, R.layout.wx_widget)
            Weather.cached(c)?.let { w -> val (ic, tx) = Weather.look(w)
                v.setTextViewText(R.id.wx_temp, "${w.temp}°")
                v.setTextViewText(R.id.wx_city, "$ic ${w.city}")
                v.setTextViewText(R.id.wx_info, (if (tx.isNotEmpty()) "$tx  •  " else "") + "↑${w.hi}°  ↓${w.lo}°\n💧${w.hum}%  •  ${w.wind} كم/س") }
            try { c.assets.open("home_logo.png").use { BitmapFactory.decodeStream(it) }?.let { v.setImageViewBitmap(R.id.wx_logo, it) } } catch (_: Exception) {}
            v.setOnClickPendingIntent(R.id.wx_root, PendingIntent.getActivity(c, 1, Intent(c, HomeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE))
            m.updateAppWidget(ids, v)
        }
    }
}
