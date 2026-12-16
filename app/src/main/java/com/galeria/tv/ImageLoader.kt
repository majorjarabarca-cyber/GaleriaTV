package com.galeria.tv

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import kotlin.math.max

/** Decodifica imágenes al tamaño de la pantalla (para no agotar la memoria de la TV). */
object ImageLoader {

    fun decode(path: String, reqW: Int, reqH: Int, framed: Boolean): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            null
        } else {
            val rotation = exifRotation(path)
            val w = if (rotation == 90 || rotation == 270) bounds.outHeight else bounds.outWidth
            val h = if (rotation == 90 || rotation == 270) bounds.outWidth else bounds.outHeight
            var sample = 1
            while (w / (sample * 2) >= reqW && h / (sample * 2) >= reqH) sample *= 2

            var bmp = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
            if (bmp != null && rotation != 0) {
                val m = Matrix().apply { postRotate(rotation.toFloat()) }
                val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
                if (rotated != bmp) bmp.recycle()
                bmp = rotated
            }
            if (bmp != null && framed) frame(bmp) else bmp
        }
    } catch (e: OutOfMemoryError) {
        null
    } catch (e: Exception) {
        null
    }

    private fun exifRotation(path: String): Int = try {
        when (ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    } catch (e: Exception) {
        0
    }

    /** Dibuja un marco de madera con filete dorado y paspartú alrededor de la obra. */
    private fun frame(src: Bitmap): Bitmap {
        val longSide = max(src.width, src.height)
        val mat = (longSide * 0.07f).toInt()
        val wood = max(4, (longSide * 0.025f).toInt())
        val off = wood + mat
        val w = src.width + 2 * off
        val h = src.height + 2 * off

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        p.color = 0xFF3B2A1E.toInt()                         // madera
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.color = 0xFF4E3A2A.toInt()                         // brillo de la moldura
        val b = wood * 0.3f
        c.drawRect(b, b, w - b, h - b, p)
        p.color = 0xFFB8934A.toInt()                         // filete dorado
        val g = wood * 0.78f
        c.drawRect(g, g, w - g, h - g, p)
        p.color = 0xFFF1ECE2.toInt()                         // paspartú
        c.drawRect(wood.toFloat(), wood.toFloat(), (w - wood).toFloat(), (h - wood).toFloat(), p)
        p.color = 0x40000000                                  // sombra del bisel
        c.drawRect(off - 3f, off - 3f, off + src.width + 3f, off + src.height + 3f, p)

        c.drawBitmap(src, off.toFloat(), off.toFloat(), null)
        src.recycle()
        return out
    }
}
