package com.galeria.tv

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.min

/** Exposición a pantalla completa con transición suave entre obras. */
class SlideshowActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var views: Array<ImageView>
    private lateinit var caption: TextView
    private lateinit var center: TextView
    private var front = 0

    private val handler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()

    private var order: MutableList<String> = mutableListOf()
    private var pos = -1
    private var paused = false
    private var loadToken = 0
    private var failures = 0
    private var centerSticky = false
    private var started = false
    @Volatile private var preloaded: Pair<String, Bitmap>? = null

    private lateinit var music: MusicPlayer
    private var musicStarted = false

    private var reqW = 1920
    private var reqH = 1080
    private var framed = false

    private val tick = Runnable { next() }
    private val hideCaption = Runnable { caption.animate().alpha(0f).setDuration(800).start() }
    private val hideCenter = Runnable { center.animate().alpha(0f).setDuration(500).start() }

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            handler.removeCallbacks(reload)
            handler.postDelayed(reload, 2500)
        }
    }
    private val reload = Runnable { loadList(rescan = true) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        prefs = Prefs(this)
        music = MusicPlayer(prefs)
        framed = prefs.fitMode == Prefs.FIT_GALLERY

        val dm = resources.displayMetrics
        reqW = min(maxOf(dm.widthPixels, dm.heightPixels), 3840)
        reqH = min(minOf(dm.widthPixels, dm.heightPixels), 2160)

        buildUi()
        loadList(rescan = false)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun buildUi() {
        val root = FrameLayout(this)
        root.setBackgroundColor(if (framed) Color.parseColor("#24201C") else Color.BLACK)

        val pad = if (framed) (minOf(reqW, reqH) * 0.06f).toInt() else 0
        views = Array(2) {
            ImageView(this).apply {
                scaleType = if (prefs.fitMode == Prefs.FIT_FILL) ImageView.ScaleType.CENTER_CROP
                else ImageView.ScaleType.FIT_CENTER
                setPadding(pad, pad, pad, pad)
                alpha = 0f
            }
        }
        views.forEach { root.addView(it, FrameLayout.LayoutParams(-1, -1)) }

        caption = TextView(this).apply {
            textSize = 20f
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            setTextColor(Color.parseColor("#F3EEE6"))
            setPadding(dp(22), dp(12), dp(22), dp(12))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#99000000"))
                cornerRadius = dp(8).toFloat()
            }
            alpha = 0f
        }
        root.addView(caption, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.START).apply {
            setMargins(dp(40), 0, 0, dp(32))
        })

        center = TextView(this).apply {
            textSize = 24f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(dp(32), dp(20), dp(32), dp(20))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#AA000000"))
                cornerRadius = dp(12).toFloat()
            }
            alpha = 0f
        }
        root.addView(center, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))

        setContentView(root)
        root.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
    }

    // ---------------------------------------------------------------- lista de obras

    private fun loadList(rescan: Boolean) {
        executor.execute {
            val scan = if (rescan) ImageRepository.scan(this)
            else ImageRepository.lastScan ?: ImageRepository.scan(this)
            val list = ImageRepository.imagesFor(scan, prefs.folder)
            val tracks = if (prefs.music) ImageRepository.musicFor(scan, prefs.folder) else emptyList()
            runOnUiThread {
                applyList(list)
                applyMusic(tracks)
            }
        }
    }

    private fun applyList(list: List<String>) {
        if (isFinishing || isDestroyed) return
        val current = order.getOrNull(pos)
        if (list.isEmpty()) {
            order.clear()
            pos = -1
            handler.removeCallbacks(tick)
            showCenter("No hay obras para mostrar.\nConecta la memoria USB o elige otra carpeta.", sticky = true)
            return
        }
        order = if (prefs.shuffle) list.shuffled().toMutableList() else list.toMutableList()
        failures = 0
        preloaded = null
        if (current != null && order.contains(current)) {
            // Mantiene la obra actual y sigue desde ahí.
            order.remove(current)
            order.add(0, current)
            pos = 0
            scheduleNext()
            preloadNext()
        } else {
            pos = -1
            next()
        }
    }

    private fun applyMusic(tracks: List<String>) {
        if (isFinishing || isDestroyed) return
        if (tracks.isEmpty()) {
            music.release()
            musicStarted = false
        } else if (!musicStarted || !music.hasTracks) {
            music.start(tracks, prefs.shuffle)
            musicStarted = true
        }
    }

    // ---------------------------------------------------------------- navegación

    private fun next() {
        if (order.isEmpty()) return
        pos++
        if (pos >= order.size) {
            if (prefs.shuffle && order.size > 1) {
                val last = order.last()
                order.shuffle()
                if (order.first() == last) { order.removeAt(0); order.add(last) }
            }
            pos = 0
        }
        show(order[pos])
    }

    private fun prev() {
        if (order.isEmpty()) return
        pos = if (pos <= 0) order.size - 1 else pos - 1
        show(order[pos])
    }

    private fun show(path: String) {
        handler.removeCallbacks(tick)
        val token = ++loadToken
        executor.execute {
            val pre = preloaded
            val bmp = if (pre != null && pre.first == path) {
                preloaded = null
                pre.second
            } else {
                ImageLoader.decode(path, reqW, reqH, framed)
            }
            runOnUiThread {
                if (token != loadToken || isFinishing || isDestroyed) return@runOnUiThread
                if (bmp == null) {
                    failures++
                    if (failures >= order.size) {
                        showCenter("No se pudieron leer las imágenes.\n¿Se desconectó la memoria USB?", sticky = true)
                    } else if (!paused) {
                        handler.postDelayed(tick, 300)
                    }
                    return@runOnUiThread
                }
                failures = 0
                display(bmp)
                if (prefs.showTitle) showCaption(path, detailed = false)
                scheduleNext()
                preloadNext()
            }
        }
    }

    private fun preloadNext() {
        val nextPath = order.getOrNull(pos + 1) ?: return
        executor.execute {
            if (preloaded?.first != nextPath) {
                ImageLoader.decode(nextPath, reqW, reqH, framed)?.let { preloaded = nextPath to it }
            }
        }
    }

    private fun display(bmp: Bitmap) {
        if (centerSticky) {
            centerSticky = false
            handler.post(hideCenter)
        }
        val old = views[front]
        val nu = views[1 - front]
        nu.setImageBitmap(bmp)
        nu.alpha = 0f
        nu.animate().alpha(1f).setDuration(1500).start()
        old.animate().alpha(0f).setDuration(1500).withEndAction { old.setImageDrawable(null) }.start()
        front = 1 - front
        started = true
    }

    private fun scheduleNext() {
        handler.removeCallbacks(tick)
        if (!paused && order.isNotEmpty()) handler.postDelayed(tick, prefs.intervalSec * 1000L)
    }

    private fun togglePause() {
        paused = !paused
        if (paused) {
            handler.removeCallbacks(tick)
            showCenter("❚❚  En pausa")
        } else {
            showCenter("▶  Continuando")
            scheduleNext()
        }
    }

    // ---------------------------------------------------------------- textos

    private fun prettyName(path: String) =
        File(path).nameWithoutExtension.replace('_', ' ').replace(Regex("\\s+"), " ").trim()

    private fun showCaption(path: String, detailed: Boolean) {
        var text = prettyName(path)
        if (detailed) {
            val folder = File(path).parentFile?.name ?: ""
            text += "\n${pos + 1} de ${order.size}   ·   $folder" + if (paused) "   ·   en pausa" else ""
        }
        caption.text = text
        caption.animate().alpha(1f).setDuration(600).start()
        handler.removeCallbacks(hideCaption)
        handler.postDelayed(hideCaption, 6000)
    }

    private fun showCenter(text: String, sticky: Boolean = false) {
        center.text = text
        centerSticky = sticky
        center.animate().alpha(1f).setDuration(300).start()
        handler.removeCallbacks(hideCenter)
        if (!sticky) handler.postDelayed(hideCenter, 1500)
    }

    // ---------------------------------------------------------------- control remoto

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_NEXT,
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, KeyEvent.KEYCODE_CHANNEL_UP -> {
                next(); return true
            }
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_PREVIOUS,
            KeyEvent.KEYCODE_MEDIA_REWIND, KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                prev(); return true
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_SPACE -> {
                togglePause(); return true
            }
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PAUSE, KeyEvent.KEYCODE_MUTE -> {
                if (music.hasTracks) {
                    showCenter(if (music.togglePause()) "♪  Música en pausa" else "♪  Música")
                } else {
                    togglePause()
                }
                return true
            }
            KeyEvent.KEYCODE_MEDIA_STOP -> {
                if (music.hasTracks) { music.nextTrack(); showCenter("♪  Siguiente pista") }
                return true
            }
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_INFO -> {
                order.getOrNull(pos)?.let { showCaption(it, detailed = true) }
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    // ---------------------------------------------------------------- ciclo de vida

    override fun onStart() {
        super.onStart()
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_MEDIA_MOUNTED)
            addAction(Intent.ACTION_MEDIA_UNMOUNTED)
            addAction(Intent.ACTION_MEDIA_REMOVED)
            addAction(Intent.ACTION_MEDIA_EJECT)
            addDataScheme("file")
        }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(usbReceiver, f, Context.RECEIVER_EXPORTED)
        else registerReceiver(usbReceiver, f)
        if (started) scheduleNext()
        music.onStart()
    }

    override fun onStop() {
        super.onStop()
        handler.removeCallbacks(tick)
        music.onStop()
        try { unregisterReceiver(usbReceiver) } catch (e: Exception) { }
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        music.release()
        executor.shutdownNow()
    }
}
