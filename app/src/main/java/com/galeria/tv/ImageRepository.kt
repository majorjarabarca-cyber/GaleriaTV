package com.galeria.tv

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.MediaStore
import java.io.File

/**
 * Busca imágenes en la memoria interna de la TV y en todas las memorias USB / tarjetas
 * conectadas. Combina un recorrido directo de carpetas con el índice de MediaStore,
 * porque cada fabricante de TV monta el USB de forma distinta.
 */
object ImageRepository {

    private val EXT = setOf("jpg", "jpeg", "png", "webp", "bmp", "gif", "heic", "heif", "avif")
    private val AUDIO_EXT = setOf("mp3", "m4a", "aac", "ogg", "oga", "opus", "flac", "wav")
    private val MUSIC_DIRS = setOf("musica", "música", "music", "musica de fondo", "música de fondo")
    private const val MAX_IMAGES = 50_000
    private const val MAX_DEPTH = 10
    private val SUGGESTED = setOf(
        "cuadros", "arte", "art", "obras", "galeria", "galería", "pinturas", "paintings", "museo"
    )

    data class Folder(val path: String, val label: String, val count: Int, val suggested: Boolean)
    data class ScanResult(val images: List<String>, val folders: List<Folder>, val audio: List<String>)

    @Volatile
    var lastScan: ScanResult? = null
        private set

    fun scan(ctx: Context): ScanResult {
        val roots = findRoots(ctx)
        val found = LinkedHashSet<String>()
        val audioFound = LinkedHashSet<String>()
        for (root in roots) walk(root, 0, found, audioFound)
        queryMediaStore(ctx, found)

        val images = found
            .filter { !it.contains("/.") && !it.contains("/Android/data/") && File(it).isFile }
            .sortedWith(String.CASE_INSENSITIVE_ORDER)

        // Cuenta imágenes por carpeta, incluyendo subcarpetas (y la raíz de cada memoria).
        val counts = HashMap<String, Int>()
        for (img in images) {
            val rootPath = rootOf(img, roots)?.absolutePath
            var dir = File(img).parentFile
            while (dir != null) {
                val p = dir.absolutePath
                if (rootPath != null && p != rootPath && !p.startsWith("$rootPath/")) break
                counts[p] = (counts[p] ?: 0) + 1
                if (rootPath == null || p == rootPath) break
                dir = dir.parentFile
            }
        }

        val folders = counts.map { (path, n) ->
            Folder(
                path = path,
                label = label(ctx, path, roots),
                count = n,
                suggested = File(path).name.lowercase() in SUGGESTED
            )
        }.sortedWith(compareBy<Folder>({ !it.suggested }, { it.label.lowercase() }))

        val audio = audioFound.sortedWith(String.CASE_INSENSITIVE_ORDER)
        return ScanResult(images, folders, audio).also { lastScan = it }
    }

    fun imagesFor(scan: ScanResult, folder: String): List<String> =
        if (folder.isEmpty()) scan.images
        else scan.images.filter { it.startsWith("$folder/") }

    /**
     * Música de fondo: archivos de audio dentro de una carpeta llamada "Musica" / "Música" /
     * "Music" (en la TV o en el USB), o dentro de la carpeta de obras elegida.
     */
    fun musicFor(scan: ScanResult, folder: String): List<String> = scan.audio.filter { path ->
        path.split('/').any { it.lowercase() in MUSIC_DIRS } ||
            (folder.isNotEmpty() && path.startsWith("$folder/"))
    }

    // ---------------------------------------------------------------------------------

    private fun findRoots(ctx: Context): List<File> {
        val set = LinkedHashMap<String, File>()
        fun add(f: File?) {
            if (f != null && f.isDirectory) set.putIfAbsent(f.absolutePath, f)
        }

        add(Environment.getExternalStorageDirectory())

        // Raíces de cada volumen a partir de las carpetas privadas de la app.
        ctx.getExternalFilesDirs(null).forEach { dir ->
            val p = dir?.absolutePath ?: return@forEach
            val idx = p.indexOf("/Android/")
            if (idx > 0) add(File(p.substring(0, idx)))
        }

        if (Build.VERSION.SDK_INT >= 30) {
            ctx.getSystemService(StorageManager::class.java)?.storageVolumes?.forEach { add(it.directory) }
        }

        // Puntos de montaje habituales en televisores.
        File("/storage").listFiles()?.forEach {
            if (it.name != "self" && it.name != "emulated") add(it)
        }
        listOf("/mnt/usb", "/mnt/media_rw", "/mnt/sdcard").forEach { base ->
            File(base).listFiles()?.forEach { add(it) }
        }
        return set.values.toList()
    }

    private fun walk(dir: File, depth: Int, out: MutableSet<String>, audio: MutableSet<String>) {
        if (depth > MAX_DEPTH || out.size >= MAX_IMAGES) return
        val children = try { dir.listFiles() } catch (e: SecurityException) { null } ?: return
        for (f in children) {
            val name = f.name
            if (name.startsWith(".")) continue
            if (f.isDirectory) {
                if (depth == 0 && name.equals("Android", ignoreCase = true)) continue
                if (name.equals("LOST.DIR", ignoreCase = true)) continue
                walk(f, depth + 1, out, audio)
            } else {
                val ext = name.substringAfterLast('.', "").lowercase()
                if (ext in EXT && f.length() > 0) out.add(f.absolutePath)
                else if (ext in AUDIO_EXT && f.length() > 0) audio.add(f.absolutePath)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun queryMediaStore(ctx: Context, out: MutableSet<String>) {
        val uris = mutableListOf<Uri>()
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                MediaStore.getExternalVolumeNames(ctx).forEach {
                    uris.add(MediaStore.Images.Media.getContentUri(it))
                }
            } catch (e: Exception) { /* ignorar */ }
        }
        if (uris.isEmpty()) uris.add(MediaStore.Images.Media.EXTERNAL_CONTENT_URI)

        for (uri in uris) {
            try {
                ctx.contentResolver.query(uri, arrayOf(MediaStore.Images.Media.DATA), null, null, null)
                    ?.use { c ->
                        val col = c.getColumnIndex(MediaStore.Images.Media.DATA)
                        if (col >= 0) {
                            while (c.moveToNext() && out.size < MAX_IMAGES) {
                                val p = c.getString(col) ?: continue
                                if (p.substringAfterLast('.', "").lowercase() in EXT) out.add(p)
                            }
                        }
                    }
            } catch (e: Exception) { /* ignorar */ }
        }
    }

    private fun rootOf(path: String, roots: List<File>): File? =
        roots.filter { path == it.absolutePath || path.startsWith(it.absolutePath + "/") }
            .maxByOrNull { it.absolutePath.length }

    private fun label(ctx: Context, path: String, roots: List<File>): String {
        val root = rootOf(path, roots) ?: return File(path).name
        val vol = volumeName(ctx, root)
        val rel = path.removePrefix(root.absolutePath).trim('/')
        return if (rel.isEmpty()) "$vol (todo)" else "$vol › ${rel.replace("/", " › ")}"
    }

    private fun volumeName(ctx: Context, root: File): String {
        if (root.absolutePath == Environment.getExternalStorageDirectory().absolutePath) return "Memoria TV"
        val desc = try {
            ctx.getSystemService(StorageManager::class.java)?.getStorageVolume(root)?.getDescription(ctx)
        } catch (e: Exception) { null }
        return if (desc.isNullOrBlank()) "USB" else "USB $desc"
    }
}
