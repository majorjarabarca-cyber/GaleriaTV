package com.galeria.tv

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.util.concurrent.Executors

/** Pantalla principal: configuración de la exposición, pensada para el control remoto. */
class MainActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var status: TextView
    private lateinit var btnStart: Button
    private lateinit var btnSource: Button
    private lateinit var btnInterval: Button
    private lateinit var btnOrder: Button
    private lateinit var btnFit: Button
    private lateinit var btnTitle: Button
    private lateinit var btnAuto: Button
    private lateinit var btnMusic: Button

    private val executor = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())
    private var scan: ImageRepository.ScanResult? = null
    private var scanning = false
    private var allowAutoStart = false

    /** Vuelve a buscar cuando se conecta o desconecta una memoria USB. */
    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            handler.removeCallbacks(rescan)
            handler.postDelayed(rescan, 2500)
        }
    }
    private val rescan = Runnable { if (hasPermission()) scan() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        allowAutoStart = savedInstanceState == null && prefs.autoStart
        buildUi()
        refreshLabels()
        if (hasPermission() && hasAudioPermission()) scan() else requestPerms()
    }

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
    }

    override fun onStop() {
        super.onStop()
        try { unregisterReceiver(usbReceiver) } catch (e: Exception) { }
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        executor.shutdownNow()
    }

    // ---------------------------------------------------------------- permisos y búsqueda

    private fun permName() =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES
        else Manifest.permission.READ_EXTERNAL_STORAGE

    private fun hasPermission() = checkSelfPermission(permName()) == PackageManager.PERMISSION_GRANTED

    private fun hasAudioPermission() = Build.VERSION.SDK_INT < 33 ||
        checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun requestPerms() {
        val list = mutableListOf(permName())
        if (Build.VERSION.SDK_INT >= 33) list.add(Manifest.permission.READ_MEDIA_AUDIO)
        requestPermissions(list.toTypedArray(), 1)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (hasPermission()) scan()
        else status.text = "Sin permiso para leer imágenes.\nPulsa «Buscar imágenes de nuevo» y acepta el permiso."
    }

    private fun scan() {
        if (scanning) return
        scanning = true
        status.text = "Buscando obras en la TV y en memorias USB…"
        executor.execute {
            val result = ImageRepository.scan(this)
            runOnUiThread {
                scanning = false
                if (isFinishing || isDestroyed) return@runOnUiThread
                scan = result
                // La primera vez, elige sola una carpeta llamada "Cuadros", "Arte", etc.
                if (!prefs.folderChosen && prefs.folder.isEmpty()) {
                    result.folders.firstOrNull { it.suggested }?.let { prefs.folder = it.path }
                }
                refreshLabels()
                btnStart.requestFocus()
                if (allowAutoStart && selectedCount() > 0) {
                    allowAutoStart = false
                    startShow()
                }
            }
        }
    }

    private fun selectedCount(): Int {
        val s = scan ?: return 0
        return if (prefs.folder.isEmpty()) s.images.size
        else s.folders.firstOrNull { it.path == prefs.folder }?.count ?: 0
    }

    // ---------------------------------------------------------------- interfaz

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#16130F"))
            setPadding(dp(56), dp(36), dp(56), dp(36))
        }

        val left = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        left.addView(TextView(this).apply {
            text = "Galería TV"
            textSize = 42f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            setTextColor(Color.parseColor("#D9B46A"))
        })
        left.addView(TextView(this).apply {
            text = "Tu televisor convertido en un cuadro"
            textSize = 17f
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            setTextColor(Color.parseColor("#BFB6A8"))
        })
        status = TextView(this).apply {
            textSize = 16f
            setTextColor(Color.parseColor("#E8E1D5"))
            setPadding(0, dp(28), 0, dp(20))
        }
        left.addView(status)
        left.addView(TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#8F877B"))
            setLineSpacing(0f, 1.25f)
            text = "Consejo: guarda tus obras en una carpeta llamada «Cuadros» (en la memoria USB " +
                "o en la TV). El nombre del archivo se muestra como título, por ejemplo " +
                "«Monet - Nenúfares.jpg».\n\n" +
                "Durante la exposición:\n" +
                "◀ ▶  obra anterior / siguiente\n" +
                "OK  pausar o continuar\n" +
                "▲ ▼  ver título de la obra\n" +
                "Play/Pausa  pausar o seguir la música\n" +
                "Atrás  volver a este menú\n\n" +
                "Música: copia tus MP3 en una carpeta llamada «Musica»."
        })
        root.addView(left, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))

        val right = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        btnStart = makeButton(right, primary = true) { startShow() }
        btnSource = makeButton(right) { chooseFolder() }
        btnInterval = makeButton(right) { chooseInterval() }
        btnOrder = makeButton(right) { prefs.shuffle = !prefs.shuffle; refreshLabels() }
        btnFit = makeButton(right) { chooseFit() }
        btnTitle = makeButton(right) { prefs.showTitle = !prefs.showTitle; refreshLabels() }
        btnMusic = makeButton(right) { prefs.music = !prefs.music; refreshLabels() }
        btnAuto = makeButton(right) { prefs.autoStart = !prefs.autoStart; refreshLabels() }
        makeButton(right) {
            if (hasPermission() && hasAudioPermission()) scan() else requestPerms()
        }.text = "↻   Buscar imágenes de nuevo"

        val scroll = ScrollView(this).apply { isFillViewport = true }
        scroll.addView(right, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        root.addView(scroll, LinearLayout.LayoutParams(dp(440), MATCH_PARENT).apply { leftMargin = dp(40) })

        setContentView(root)
        btnStart.requestFocus()
    }

    private fun makeButton(parent: LinearLayout, primary: Boolean = false, onClick: () -> Unit): Button {
        val b = Button(this)
        b.isAllCaps = false
        b.textSize = if (primary) 20f else 15f
        b.setTextColor(resources.getColorStateList(R.color.btn_text, theme))
        b.background = getDrawable(if (primary) R.drawable.btn_primary else R.drawable.btn_bg)
        b.stateListAnimator = null
        b.gravity = Gravity.CENTER_VERTICAL or Gravity.START
        b.setPadding(dp(22), dp(12), dp(22), dp(12))
        b.isFocusable = true
        b.setOnClickListener { onClick() }
        parent.addView(b, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(10) })
        return b
    }

    private fun yesNo(b: Boolean) = if (b) "Sí" else "No"

    private fun sourceLabel(): String {
        val s = scan
        if (prefs.folder.isEmpty()) return "Todas las imágenes" + (s?.let { " (${it.images.size})" } ?: "")
        val f = s?.folders?.firstOrNull { it.path == prefs.folder }
        return f?.let { "${it.label} (${it.count})" }
            ?: "${File(prefs.folder).name}" + if (s != null) " (no conectada)" else ""
    }

    private fun refreshLabels() {
        btnStart.text = "▶   Iniciar exposición"
        btnSource.text = "Obras:  " + sourceLabel()
        btnInterval.text = "Cambiar cada:  " + Prefs.intervalLabel(prefs.intervalSec)
        btnOrder.text = "Orden:  " + if (prefs.shuffle) "Aleatorio" else "Por nombre"
        btnFit.text = "Presentación:  " + Prefs.FIT_NAMES[prefs.fitMode.coerceIn(0, 2)]
        btnTitle.text = "Mostrar título de la obra:  " + yesNo(prefs.showTitle)
        val nMusic = scan?.let { ImageRepository.musicFor(it, prefs.folder).size }
        btnMusic.text = "Música de fondo:  " + when {
            !prefs.music -> "No"
            nMusic == null -> "Sí"
            nMusic == 0 -> "Sí (sin pistas; crea la carpeta «Musica»)"
            nMusic == 1 -> "Sí (1 pista)"
            else -> "Sí ($nMusic pistas)"
        }
        btnAuto.text = "Iniciar exposición al abrir la app:  " + yesNo(prefs.autoStart)

        val s = scan
        if (s != null && !scanning) {
            status.text = when {
                s.images.isEmpty() ->
                    "No se encontraron imágenes.\nConecta una memoria USB con tus obras y espera unos segundos."
                selectedCount() == 0 ->
                    "${s.images.size} imágenes encontradas, pero la carpeta elegida no está disponible.\nElige otra en «Obras»."
                else -> "${s.images.size} imágenes encontradas · ${selectedCount()} en la exposición"
            }
        }
    }

    // ---------------------------------------------------------------- diálogos

    private fun chooseFolder() {
        val s = scan
        if (s == null || s.images.isEmpty()) {
            Toast.makeText(this, "No hay imágenes. Conecta una memoria USB y pulsa «Buscar de nuevo».", Toast.LENGTH_LONG).show()
            return
        }
        val names = listOf("Todas las imágenes  (${s.images.size})") +
            s.folders.map { "${it.label}  (${it.count})" }
        val paths = listOf("") + s.folders.map { it.path }
        val checked = paths.indexOf(prefs.folder).coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle("¿Qué obras mostrar?")
            .setSingleChoiceItems(names.toTypedArray(), checked) { d, which ->
                prefs.folder = paths[which]
                prefs.folderChosen = true
                refreshLabels()
                d.dismiss()
            }
            .show()
    }

    private fun chooseInterval() {
        val labels = Prefs.INTERVALS.map { Prefs.intervalLabel(it) }.toTypedArray()
        val checked = Prefs.INTERVALS.indexOf(prefs.intervalSec).coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle("Tiempo entre obras")
            .setSingleChoiceItems(labels, checked) { d, which ->
                prefs.intervalSec = Prefs.INTERVALS[which]
                refreshLabels()
                d.dismiss()
            }
            .show()
    }

    private fun chooseFit() {
        AlertDialog.Builder(this)
            .setTitle("Presentación de las obras")
            .setSingleChoiceItems(Prefs.FIT_NAMES, prefs.fitMode.coerceIn(0, 2)) { d, which ->
                prefs.fitMode = which
                refreshLabels()
                d.dismiss()
            }
            .show()
    }

    private fun startShow() {
        if (scanning) {
            Toast.makeText(this, "Espera, todavía estoy buscando imágenes…", Toast.LENGTH_SHORT).show()
            return
        }
        if (selectedCount() == 0) {
            Toast.makeText(this, "No hay obras para mostrar en la carpeta elegida.", Toast.LENGTH_LONG).show()
            return
        }
        startActivity(Intent(this, SlideshowActivity::class.java))
    }
}
