package com.nucmed.caselib.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.util.UUID

/** All images live privately inside the app: filesDir/images */
object ImageStore {

    fun dir(context: Context): File = File(context.filesDir, "images").apply { mkdirs() }

    fun newFile(context: Context): File = File(dir(context), "${UUID.randomUUID()}.jpg")

    fun copyFromUri(context: Context, uri: Uri): File? {
        return try {
            val file = newFile(context)
            val input = context.contentResolver.openInputStream(uri) ?: return null
            input.use { inp -> file.outputStream().use { out -> inp.copyTo(out) } }
            file
        } catch (e: Exception) {
            null
        }
    }

    /** Decodes an image, down-sampled to at most [maxDim] px, with EXIF rotation applied. */
    fun loadBitmap(path: String, maxDim: Int = 3000): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) sample *= 2
        val bmp = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return null
        val rotation = try {
            when (ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
            )) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } catch (e: Exception) {
            0f
        }
        if (rotation == 0f) return bmp
        val m = Matrix().apply { postRotate(rotation) }
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
    }

    fun folderSizeMb(context: Context): Double =
        (dir(context).listFiles()?.sumOf { it.length() } ?: 0L) / (1024.0 * 1024.0)
}
