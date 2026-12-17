package com.kazzaz.sat1000

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build

/**
 * Lock screen / notification player (previous channel, pause, next channel)
 * + automatic resume when the internet comes back.
 */
class LockControls(
    private val a: Activity,
    private val onPrev: () -> Unit,
    private val onNext: () -> Unit,
    private val onToggle: () -> Unit,
    private val onNetBack: () -> Unit,
) {
    private val nm = a.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val session = MediaSession(a, "sat1000")
    private var title = ""; private var playing = false
    private val act = a.packageName + ".LOCK"
    private val rx = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { a.runOnUiThread { when (i.getStringExtra("a")) { "prev" -> onPrev(); "next" -> onNext(); else -> onToggle() } } }
    }
    private val cm = a.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private var lost = false
    private val net = object : ConnectivityManager.NetworkCallback() {
        override fun onLost(n: Network) { lost = true }
        override fun onAvailable(n: Network) { if (lost) { lost = false; a.runOnUiThread { onNetBack() } } }
    }

    init {
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("play", "التشغيل", NotificationManager.IMPORTANCE_LOW).apply { lockscreenVisibility = Notification.VISIBILITY_PUBLIC; setShowBadge(false) })
        session.setCallback(object : MediaSession.Callback() {
            override fun onSkipToNext() = onNext()
            override fun onSkipToPrevious() = onPrev()
            override fun onPlay() = onToggle()
            override fun onPause() = onToggle()
        })
        session.isActive = true
        if (Build.VERSION.SDK_INT >= 33) a.registerReceiver(rx, IntentFilter(act), Context.RECEIVER_NOT_EXPORTED) else a.registerReceiver(rx, IntentFilter(act))
        try { if (Build.VERSION.SDK_INT >= 24) cm.registerDefaultNetworkCallback(net) } catch (_: Exception) {}
        if (Build.VERSION.SDK_INT >= 33) try { a.requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 77) } catch (_: Exception) {}
    }

    private fun pi(k: String, code: Int) = PendingIntent.getBroadcast(a, code, Intent(act).setPackage(a.packageName).putExtra("a", k), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /** "SAT 1000 TV · 📶 12.3 MB/ساعة": data used by the app in the last hour, beside the channel name. */
    private fun sub() = DataMeter.chanLine().ifEmpty { "SAT 1000 TV · 📶 " + DataMeter.fmt(DataMeter.lastHour(a)) + " /ساعة" }

    fun update(name: String = title, isPlaying: Boolean = playing) {
        title = name; playing = isPlaying
        session.setMetadata(MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, name).putString(MediaMetadata.METADATA_KEY_ARTIST, sub()).build())
        session.setPlaybackState(PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE)
            .setState(if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f).build())
        val open = PendingIntent.getActivity(a, 9, Intent(a, a.javaClass).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        @Suppress("DEPRECATION")
        val b = (if (Build.VERSION.SDK_INT >= 26) Notification.Builder(a, "play") else Notification.Builder(a))
            .setSmallIcon(R.drawable.ic_tv).setContentTitle(name).setContentText(sub()).setOnlyAlertOnce(true)
            .setSubText("📶 آخر ساعة: " + DataMeter.fmt(DataMeter.lastHour(a)))
            .setVisibility(Notification.VISIBILITY_PUBLIC).setOngoing(isPlaying).setContentIntent(open).setShowWhen(false)
            .addAction(Notification.Action.Builder(null, "◀ السابقة", pi("prev", 1)).build())
            .addAction(Notification.Action.Builder(null, if (isPlaying) "⏸ إيقاف" else "▶ تشغيل", pi("toggle", 2)).build())
            .addAction(Notification.Action.Builder(null, "التالية ▶", pi("next", 3)).build())
            .setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0, 1, 2))
        try { nm.notify(1000, b.build()) } catch (_: Exception) {}
    }

    fun release() {
        try { nm.cancel(1000) } catch (_: Exception) {}
        try { a.unregisterReceiver(rx) } catch (_: Exception) {}
        try { cm.unregisterNetworkCallback(net) } catch (_: Exception) {}
        session.isActive = false; session.release()
    }
}
