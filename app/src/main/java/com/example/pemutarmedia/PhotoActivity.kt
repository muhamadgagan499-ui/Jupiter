package com.example.pemutarmedia

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.abs

class PhotoActivity : AppCompatActivity() {
    private lateinit var uris: List<String>
    private lateinit var names: List<String>
    private lateinit var iv: ImageView
    private lateinit var title: TextView
    private lateinit var count: TextView
    private lateinit var top: LinearLayout
    private var idx = 0
    private var sc = 1f; private var tx = 0f; private var ty = 0f; private var rot = 0f
    private var dims = ""
    private var slide = false
    private val h = Handler(Looper.getMainLooper())
    private val tick = object : Runnable { override fun run() { if (slide) { go(1); h.postDelayed(this, 3000) } } }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        immersive()
        uris = intent.getStringArrayListExtra("uris")!!
        names = intent.getStringArrayListExtra("names")!!
        idx = intent.getIntExtra("i", 0)
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        iv = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
        title = label("", 15f).apply { gravity = Gravity.START; maxLines = 1 }
        count = label("", 13f)
        val play = label("Slideshow").apply { setOnClickListener { slide = !slide; text = if (slide) "Berhenti" else "Slideshow"; h.removeCallbacks(tick); if (slide) h.postDelayed(tick, 3000) } }
        val rotate = label("Putar").apply { setOnClickListener { rot += 90f; apply() } }
        val info = label("Info").apply {
            setOnClickListener { AlertDialog.Builder(this@PhotoActivity).setTitle(names[idx]).setMessage(dims).setPositiveButton("Tutup", null).show() }
        }
        top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(0x99000000.toInt()); setPadding(0, dp(12), 0, 0) }
        top.addView(label("←", 20f).apply { setOnClickListener { finish() } })
        top.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        listOf(count, play, rotate, info).forEach { top.addView(it) }
        root.addView(iv, FrameLayout.LayoutParams(-1, -1))
        root.addView(top, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        setContentView(root)

        val sd = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(d: ScaleGestureDetector): Boolean { sc = (sc * d.scaleFactor).coerceIn(1f, 6f); clampPan(); apply(); return true }
        })
        val gd = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true
            override fun onScroll(e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float): Boolean {
                if (sc > 1f && !sd.isInProgress) { tx -= dx; ty -= dy; clampPan(); apply() }
                return true
            }
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
                if (sc <= 1.01f && abs(vx) > 900 && abs(vx) > abs(vy)) go(if (vx < 0) 1 else -1)
                return true
            }
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (sc > 1f) { sc = 1f; tx = 0f; ty = 0f } else sc = 2.5f
                apply(); return true
            }
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                top.visibility = if (top.visibility == View.VISIBLE) View.GONE else View.VISIBLE; return true
            }
        })
        root.setOnTouchListener { _, ev -> sd.onTouchEvent(ev); gd.onTouchEvent(ev); true }
        go(0)
    }

    private fun clampPan() {
        val mx = (sc - 1f) * iv.width / 2f; val my = (sc - 1f) * iv.height / 2f
        tx = tx.coerceIn(-mx, mx); ty = ty.coerceIn(-my, my)
    }

    private fun apply() { iv.scaleX = sc; iv.scaleY = sc; iv.translationX = tx; iv.translationY = ty; iv.rotation = rot }

    private fun go(d: Int) {
        idx = (idx + d + uris.size) % uris.size
        sc = 1f; tx = 0f; ty = 0f; rot = 0f; apply()
        title.text = names[idx]; count.text = "${idx + 1}/${uris.size}"
        val u = Uri.parse(uris[idx]); val mine = idx
        Thread {
            try {
                val bm = ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, u)) { dec, info, _ ->
                    val s = maxOf(info.size.width, info.size.height) / 2048
                    if (s > 1) dec.setTargetSampleSize(s)
                }
                runOnUiThread { if (mine == idx) { iv.setImageBitmap(bm); dims = "${bm.width} × ${bm.height} piksel" } }
            } catch (e: Exception) { }
        }.start()
    }

    override fun onDestroy() { super.onDestroy(); slide = false; h.removeCallbacks(tick) }
}
