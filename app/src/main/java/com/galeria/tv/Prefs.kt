package com.galeria.tv

import android.content.Context

/** Preferencias guardadas de la app. */
class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE)

    /** Segundos que se muestra cada obra. */
    var intervalSec: Int
        get() = sp.getInt("interval", 60)
        set(v) = sp.edit().putInt("interval", v).apply()

    /** Orden aleatorio (true) o por nombre (false). */
    var shuffle: Boolean
        get() = sp.getBoolean("shuffle", true)
        set(v) = sp.edit().putBoolean("shuffle", v).apply()

    /** 0 = ajustar, 1 = llenar pantalla, 2 = galería con marco. */
    var fitMode: Int
        get() = sp.getInt("fit", FIT_GALLERY)
        set(v) = sp.edit().putInt("fit", v).apply()

    var showTitle: Boolean
        get() = sp.getBoolean("title", true)
        set(v) = sp.edit().putBoolean("title", v).apply()

    /** Reproducir música de fondo durante la exposición. */
    var music: Boolean
        get() = sp.getBoolean("music", true)
        set(v) = sp.edit().putBoolean("music", v).apply()

    /** Última pista y posición, para continuar donde quedó (útil con archivos largos). */
    var musicTrack: String
        get() = sp.getString("musicTrack", "") ?: ""
        set(v) = sp.edit().putString("musicTrack", v).apply()

    var musicPosMs: Int
        get() = sp.getInt("musicPos", 0)
        set(v) = sp.edit().putInt("musicPos", v).apply()

    var autoStart: Boolean
        get() = sp.getBoolean("auto", false)
        set(v) = sp.edit().putBoolean("auto", v).apply()

    /** Carpeta elegida; vacío = todas las imágenes. */
    var folder: String
        get() = sp.getString("folder", "") ?: ""
        set(v) = sp.edit().putString("folder", v).apply()

    /** true cuando el usuario ya eligió una carpeta a mano. */
    var folderChosen: Boolean
        get() = sp.getBoolean("folderChosen", false)
        set(v) = sp.edit().putBoolean("folderChosen", v).apply()

    companion object {
        const val FIT_CENTER = 0
        const val FIT_FILL = 1
        const val FIT_GALLERY = 2

        val FIT_NAMES = arrayOf(
            "Ajustar a la pantalla",
            "Llenar pantalla (recorta bordes)",
            "Galería (marco y paspartú)"
        )

        val INTERVALS = intArrayOf(10, 20, 30, 60, 120, 300, 600, 900, 1800, 3600)

        fun intervalLabel(sec: Int): String = when {
            sec < 60 -> "$sec segundos"
            sec == 60 -> "1 minuto"
            sec < 3600 -> "${sec / 60} minutos"
            sec == 3600 -> "1 hora"
            else -> "${sec / 3600} horas"
        }
    }
}
