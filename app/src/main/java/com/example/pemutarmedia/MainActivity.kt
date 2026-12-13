package com.example.pemutarmedia

import android.Manifest
import android.content.ContentUris
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.util.concurrent.Executors

class Item(val uri: Uri, val name: String, val size: Long, val dur: Long)

class MainActivity : AppCompatActivity() {
    private val vids = ArrayList<Item>()
    private val imgs = ArrayList<Item>()
    private var tab = 0
    private lateinit var body: FrameLayout
    private lateinit var tabs: List<TextView>
    private val pool = Executors.newFixedThreadPool(3)
    private val cache = LruCache<Uri, Bitmap>(300)
    private val req = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { load() }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(0xFF15171A.toInt()); fitsSystemWindows = true
        }
        val title = label("Pemutar Media", 20f).apply { gravity = Gravity.START; setPadding(dp(16), dp(14), dp(16), dp(6)) }
        val bar = LinearLayout(this)
        tabs = listOf("Video", "Foto").mapIndexed { i, t -> label(t, 15f).apply { setOnClickListener { tab = i; show() } } }
        tabs.forEach { bar.addView(it, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)) }
        body = FrameLayout(this)
        root.addView(title); root.addView(bar); root.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        req.launch(
            if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_IMAGES)
            else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        )
    }

    private fun load() {
        vids.clear(); imgs.clear()
        vids += query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true)
        imgs += query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, false)
        show()
    }

    private fun query(base: Uri, video: Boolean): List<Item> {
        val out = ArrayList<Item>()
        val proj = arrayOf(
            MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.SIZE,
            if (video) MediaStore.Video.Media.DURATION else MediaStore.MediaColumns.SIZE
        )
        try {
            contentResolver.query(base, proj, null, null, "date_added DESC")?.use { c ->
                while (c.moveToNext())
                    out.add(Item(ContentUris.withAppendedId(base, c.getLong(0)), c.getString(1) ?: "", c.getLong(2), if (video) c.getLong(3) else 0L))
            }
        } catch (e: SecurityException) { }
        return out
    }

    private fun bind(iv: ImageView, m: Item, w: Int, h: Int) {
        iv.tag = m.uri
        val c = cache.get(m.uri)
        if (c != null) { iv.setImageBitmap(c); return }
        iv.setImageDrawable(null)
        pool.execute {
            try {
                val bm = contentResolver.loadThumbnail(m.uri, Size(w, h), null)
                cache.put(m.uri, bm)
                runOnUiThread { if (iv.tag == m.uri) iv.setImageBitmap(bm) }
            } catch (e: Exception) { }
        }
    }

    private fun show() {
        tabs.forEachIndexed { i, t -> t.setTextColor(if (i == tab) 0xFF3D9BFF.toInt() else 0xFF8B949E.toInt()) }
        body.removeAllViews()
        val list = if (tab == 0) vids else imgs
        if (list.isEmpty()) {
            body.addView(label("Tidak ada file. Izinkan akses media di pengaturan aplikasi.").apply { setTextColor(0xFF8B949E.toInt()) })
            return
        }
        val open = { pos: Int ->
            startActivity(
                Intent(this, if (tab == 0) PlayerActivity::class.java else PhotoActivity::class.java)
                    .putStringArrayListExtra("uris", ArrayList(list.map { it.uri.toString() }))
                    .putStringArrayListExtra("names", ArrayList(list.map { it.name }))
                    .putExtra("i", pos)
            )
        }
        if (tab == 0) {
            val lv = ListView(this); lv.divider = null
            lv.adapter = object : BaseAdapter() {
                override fun getCount() = list.size
                override fun getItem(p: Int) = list[p]
                override fun getItemId(p: Int) = p.toLong()
                override fun getView(p: Int, v: View?, g: ViewGroup?): View {
                    val m = list[p]
                    val row = LinearLayout(this@MainActivity).apply { setPadding(dp(16), dp(8), dp(16), dp(8)); gravity = Gravity.CENTER_VERTICAL }
                    val iv = ImageView(this@MainActivity).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(Color.BLACK) }
                    row.addView(iv, LinearLayout.LayoutParams(dp(112), dp(64)))
                    val col = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0) }
                    col.addView(TextView(this@MainActivity).apply { text = m.name; maxLines = 2; setTextColor(0xFFECEFF1.toInt()); textSize = 15f })
                    col.addView(TextView(this@MainActivity).apply { text = "${fmt(m.dur)}   ${fmtSize(m.size)}"; setTextColor(0xFF8B949E.toInt()); textSize = 13f })
                    row.addView(col)
                    bind(iv, m, 240, 136)
                    return row
                }
            }
            lv.setOnItemClickListener { _, _, p, _ -> open(p) }
            body.addView(lv)
        } else {
            val gv = GridView(this).apply { numColumns = 3; horizontalSpacing = 2; verticalSpacing = 2 }
            gv.adapter = object : BaseAdapter() {
                override fun getCount() = list.size
                override fun getItem(p: Int) = list[p]
                override fun getItemId(p: Int) = p.toLong()
                override fun getView(p: Int, v: View?, g: ViewGroup?): View {
                    val iv = object : ImageView(this@MainActivity) {
                        override fun onMeasure(w: Int, h: Int) = super.onMeasure(w, w)
                    }.apply { scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(Color.BLACK) }
                    bind(iv, list[p], 320, 320)
                    return iv
                }
            }
            gv.setOnItemClickListener { _, _, p, _ -> open(p) }
            body.addView(gv)
        }
    }
}
