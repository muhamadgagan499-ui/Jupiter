package com.example.pemutarmedia

import android.annotation.SuppressLint
import android.graphics.Color
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlin.math.abs

@androidx.annotation.OptIn(UnstableApi::class)
class PlayerActivity : AppCompatActivity() {
    private lateinit var player: ExoPlayer
    private lateinit var pv: PlayerView
    private lateinit var hud: TextView
    private lateinit var top: LinearLayout
    private lateinit var unlock: TextView
    private lateinit var heading: TextView
    private var locked = false
    private var bright = 0.5f
    private var mode = 0
    private var startPos = 0L
    private var target = 0L
    private var volAcc = 0f
    private var fit = 0
    private val resize = intArrayOf(AspectRatioFrameLayout.RESIZE_MODE_FIT, AspectRatioFrameLayout.RESIZE_MODE_ZOOM, AspectRatioFrameLayout.RESIZE_MODE_FILL)
    private val modeNames = arrayOf("Sesuaikan", "Isi layar", "Rentangkan")
    private val h = Handler(Looper.getMainLooper())
    private val hideHud = Runnable { hud.visibility = View.GONE }
    private val hideUnlock = Runnable { unlock.visibility = View.GONE }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        immersive()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val uris = intent.getStringArrayListExtra("uris")!!
        val nm = intent.getStringArrayListExtra("names")!!
        player = ExoPlayer.Builder(this).build()
        player.setMediaItems(
            uris.mapIndexed { i, u -> MediaItem.Builder().setUri(u).setMediaMetadata(MediaMetadata.Builder().setTitle(nm[i]).build()).build() },
            intent.getIntExtra("i", 0), 0L
        )
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(m: MediaItem?, r: Int) { heading.text = m?.mediaMetadata?.title ?: "" }
        })
        player.prepare(); player.playWhenReady = true

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        pv = PlayerView(this).apply { this.player = this@PlayerActivity.player; controllerShowTimeoutMs = 3500 }
        pv.setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { vis ->
            if (!locked) top.visibility = if (vis == View.VISIBLE) View.VISIBLE else View.GONE
        })
        heading = label("", 15f).apply { gravity = Gravity.START; maxLines = 1 }
        top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(0x99000000.toInt()); setPadding(0, dp(12), 0, 0); visibility = View.GONE }
        val back = label("←", 20f).apply { setOnClickListener { finish() } }
        val fitBtn = label(modeNames[0]).apply {
            setOnClickListener { fit = (fit + 1) % 3; pv.resizeMode = resize[fit]; text = modeNames[fit]; say(modeNames[fit]) }
        }
        val lockBtn = label("Kunci").apply {
            setOnClickListener { locked = true; pv.useController = false; this@PlayerActivity.top.visibility = View.GONE; say("Layar terkunci") }
        }
        top.addView(back); top.addView(heading, LinearLayout.LayoutParams(0, -2, 1f)); top.addView(fitBtn); top.addView(lockBtn)
        hud = label("", 22f).apply { setBackgroundColor(0xB8000000.toInt()); visibility = View.GONE }
        unlock = label("Buka kunci").apply {
            setBackgroundColor(0xB8000000.toInt()); visibility = View.GONE
            setOnClickListener { locked = false; pv.useController = true; visibility = View.GONE; pv.showController() }
        }
        root.addView(pv, FrameLayout.LayoutParams(-1, -1))
        root.addView(top, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        root.addView(hud, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        root.addView(unlock, FrameLayout.LayoutParams(-2, -2, Gravity.START or Gravity.CENTER_VERTICAL).apply { leftMargin = dp(16) })
        setContentView(root)

        val gd = android.view.GestureDetector(this, object : android.view.GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean { toggleUi(); return true }
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (locked) return true
                val w = pv.width
                when {
                    e.x < w / 3f -> seek(-10_000)
                    e.x > w * 2f / 3 -> seek(10_000)
                    else -> player.playWhenReady = !player.playWhenReady
                }
                return true
            }
            override fun onScroll(e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float): Boolean {
                if (locked || e1 == null) return true
                if (mode == 0) mode = if (abs(e2.x - e1.x) > abs(e2.y - e1.y)) 1 else if (e1.x < pv.width / 2) 2 else 3
                val dur = if (player.duration > 0) player.duration else 0L
                when (mode) {
                    1 -> { target = (startPos + (e2.x - e1.x) / pv.width * 120_000).toLong().coerceIn(0L, dur); say(fmt(target)) }
                    2 -> {
                        bright = (bright + dy / pv.height).coerceIn(0.05f, 1f)
                        window.attributes = window.attributes.apply { screenBrightness = bright }
                        say("Kecerahan ${(bright * 100).toInt()}%")
                    }
                    else -> {
                        val am = getSystemService(AUDIO_SERVICE) as AudioManager
                        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                        volAcc += dy / pv.height * max * 1.3f
                        if (abs(volAcc) >= 1f) {
                            val d = volAcc.toInt(); volAcc -= d
                            am.setStreamVolume(AudioManager.STREAM_MUSIC, (am.getStreamVolume(AudioManager.STREAM_MUSIC) + d).coerceIn(0, max), 0)
                        }
                        say("Volume ${am.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max}%")
                    }
                }
                return true
            }
        })
        pv.setOnTouchListener { _, ev ->
            if (ev.actionMasked == MotionEvent.ACTION_DOWN) { mode = 0; startPos = player.currentPosition }
            gd.onTouchEvent(ev)
            if (ev.actionMasked == MotionEvent.ACTION_UP) { if (mode == 1 && !locked) player.seekTo(target); mode = 0 }
            true
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { if (!locked) finish() }
        })
    }

    private fun say(t: String) { hud.text = t; hud.visibility = View.VISIBLE; h.removeCallbacks(hideHud); h.postDelayed(hideHud, 700) }

    private fun seek(ms: Long) {
        val end = if (player.duration > 0) player.duration else Long.MAX_VALUE
        player.seekTo((player.currentPosition + ms).coerceIn(0L, end))
        say((if (ms > 0) "+" else "−") + abs(ms / 1000) + " dtk")
    }

    private fun toggleUi() {
        if (locked) { unlock.visibility = View.VISIBLE; h.removeCallbacks(hideUnlock); h.postDelayed(hideUnlock, 2500) }
        else if (pv.isControllerFullyVisible) pv.hideController() else pv.showController()
    }

    override fun onStop() { super.onStop(); player.pause() }
    override fun onDestroy() { super.onDestroy(); player.release() }
}
