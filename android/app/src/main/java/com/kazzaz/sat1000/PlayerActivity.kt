package com.kazzaz.sat1000

import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

class PlayerActivity : AppCompatActivity() {
    private var player: ExoPlayer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val view = PlayerView(this)
        setContentView(view)
        view.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        val url = intent.getStringExtra("url") ?: return finish()
        Toast.makeText(this, intent.getStringExtra("title") ?: "", Toast.LENGTH_SHORT).show()
        player = ExoPlayer.Builder(this).build().also { p ->
            view.player = p
            p.setMediaItem(MediaItem.fromUri(url))
            p.addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    Toast.makeText(this@PlayerActivity, "تعذّر تشغيل البث", Toast.LENGTH_LONG).show()
                }
            })
            p.prepare(); p.playWhenReady = true
        }
    }

    override fun onStop() { super.onStop(); player?.pause() }
    override fun onStart() { super.onStart(); player?.play() }
    override fun onDestroy() { player?.release(); player = null; super.onDestroy() }
}
