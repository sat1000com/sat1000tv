package com.kazzaz.sat1000

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Instant updates: when the panel saves, the server sends a silent Firebase message to topic «sat1000»
 * and every device refreshes at once. The Firebase keys come from config.json («fcm»), set from the panel.
 * Devices without Google services simply keep the normal check (on open / back to the list).
 */
object Push {
    const val TOPIC = "sat1000"
    @Volatile private var ready = false
    fun init(c: Context) {
        if (ready) return
        try {
            val f = Repo.cfg.optJSONObject("fcm") ?: return
            val key = f.optString("apiKey"); val app = f.optString("appId"); val proj = f.optString("projectId"); val sender = f.optString("senderId")
            if (key.isEmpty() || app.isEmpty() || proj.isEmpty()) return
            val ctx = c.applicationContext
            if (FirebaseApp.getApps(ctx).isEmpty())
                FirebaseApp.initializeApp(ctx, FirebaseOptions.Builder().setApiKey(key).setApplicationId(app).setProjectId(proj).setGcmSenderId(sender).build())
            FirebaseMessaging.getInstance().subscribeToTopic(TOPIC)
            ready = true
        } catch (_: Throwable) { }
    }
}

class PushService : FirebaseMessagingService() {
    override fun onMessageReceived(m: RemoteMessage) {
        // «sync»: something was saved in the panel → download the new lists now
        Thread { try { if (Repo.refresh(applicationContext, false)) AutoSync.bump() } catch (_: Throwable) {}; try { Dev.fetch(applicationContext) } catch (_: Throwable) {} }.start()   // Dev.fetch = «received» receipt for the panel
    }
    override fun onNewToken(t: String) { try { FirebaseMessaging.getInstance().subscribeToTopic(Push.TOPIC) } catch (_: Throwable) {} }
}
