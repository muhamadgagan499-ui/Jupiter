package com.example.pemutarmedia

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

fun Context.label(t: String, sp: Float = 14f) = TextView(this).apply {
    text = t; textSize = sp; setTextColor(Color.WHITE); gravity = Gravity.CENTER
    setPadding(dp(12), dp(10), dp(12), dp(10))
}

fun fmt(ms: Long): String {
    val t = ms / 1000; val h = t / 3600; val m = t % 3600 / 60; val s = t % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun fmtSize(b: Long): String = when {
    b > 1_000_000_000 -> "%.2f GB".format(b / 1e9)
    b > 1_000_000 -> "%.1f MB".format(b / 1e6)
    else -> "${b / 1000} KB"
}

fun AppCompatActivity.immersive() {
    WindowCompat.setDecorFitsSystemWindows(window, false)
    WindowInsetsControllerCompat(window, window.decorView).apply {
        hide(WindowInsetsCompat.Type.systemBars())
        systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }
}
