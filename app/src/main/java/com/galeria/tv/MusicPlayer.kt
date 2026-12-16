package com.galeria.tv

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper

/**
 * Música de fondo: reproduce una lista de pistas en bucle, con subida suave del volumen,
 * y recuerda la pista y la posición para continuar donde quedó.
 */
class MusicPlayer(private val prefs: Prefs) {

    private var player: MediaPlayer? = null
    private var tracks: List<String> = emptyList()
    private var index = 0
    private var failures = 0
    private var prepared = false
    private var stopped = false
    var isPaused = false
        private set

    private val handler = Handler(Looper.getMainLooper())
    private var volume = 0f
    private val fadeIn = object : Runnable {
        override fun run() {
            val p = player ?: return
            volume = (volume + 0.05f).coerceAtMost(1f)
            try { p.setVolume(volume, volume) } catch (e: Exception) { }
            if (volume < 1f) handler.postDelayed(this, 150)
        }
    }

    /** Empieza la lista. Si la última pista escuchada sigue ahí, continúa desde esa posición. */
    fun start(list: List<String>, shuffle: Boolean) {
        release(save = false)
        if (list.isEmpty()) return
        tracks = if (shuffle) list.shuffled() else list
        val last = prefs.musicTrack
        val i = tracks.indexOf(last)
        failures = 0
        isPaused = false
        if (i >= 0) {
            index = i
            play(prefs.musicPosMs)
        } else {
            index = 0
            play(0)
        }
    }

    val hasTracks get() = tracks.isNotEmpty()

    private fun play(startMs: Int) {
        player?.release()
        player = null
        prepared = false
        if (tracks.isEmpty()) return
        val path = tracks[index]
        val mp = MediaPlayer()
        player = mp
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.setDataSource(path)
            mp.setOnPreparedListener {
                if (player !== it) return@setOnPreparedListener
                failures = 0
                prepared = true
                if (startMs > 0 && startMs < it.duration - 5000) it.seekTo(startMs)
                volume = 0f
                it.setVolume(0f, 0f)
                if (!isPaused && !stopped) {
                    it.start()
                    handler.removeCallbacks(fadeIn)
                    handler.post(fadeIn)
                }
            }
            mp.setOnCompletionListener { nextTrack() }
            mp.setOnErrorListener { _, _, _ -> skipBroken(); true }
            mp.prepareAsync()
        } catch (e: Exception) {
            skipBroken()
        }
    }

    private fun skipBroken() {
        failures++
        if (failures >= tracks.size) {
            release(save = false)   // ninguna pista se puede leer (¿USB desconectado?)
        } else {
            handler.post { nextTrack() }
        }
    }

    fun nextTrack() {
        if (tracks.isEmpty()) return
        index = (index + 1) % tracks.size
        play(0)
    }

    fun togglePause(): Boolean {
        val p = player?.takeIf { prepared } ?: return false
        isPaused = !isPaused
        try {
            if (isPaused) p.pause() else { p.start(); volume = 0f; handler.post(fadeIn) }
        } catch (e: Exception) { }
        return isPaused
    }

    fun onStop() {
        stopped = true
        if (!prepared) return
        savePosition()
        try { player?.takeIf { it.isPlaying }?.pause() } catch (e: Exception) { }
    }

    fun onStart() {
        stopped = false
        if (isPaused || !prepared) return
        try { player?.start(); volume = 0f; handler.post(fadeIn) } catch (e: Exception) { }
    }

    private fun savePosition() {
        val p = player?.takeIf { prepared } ?: return
        try {
            prefs.musicTrack = tracks[index]
            prefs.musicPosMs = p.currentPosition
        } catch (e: Exception) { }
    }

    fun release(save: Boolean = true) {
        if (save) savePosition()
        handler.removeCallbacksAndMessages(null)
        try { player?.release() } catch (e: Exception) { }
        player = null
        prepared = false
        tracks = emptyList()
    }
}
