package com.example.cargo.ui.adapter

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import androidx.exifinterface.media.ExifInterface
import java.io.File

/**
 * Decodes a photo scaled down to roughly [maxSide] px and rotated per its EXIF data.
 * Loading full-size camera photos (12+ MP) into every grid cell wastes ~50 MB each
 * and quickly leads to OutOfMemoryError.
 */
fun loadThumbnail(path: String, maxSide: Int): Bitmap? {
    if (path.isEmpty() || !File(path).exists()) return null
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)

        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2

        val bmp = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return null

        val degrees = when (
            ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        ) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) bmp
        else Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(degrees) }, true)
    } catch (e: Exception) {
        null
    }
}

/**
 * Resizes the photo (max 800 px), fixes its rotation and returns it as Base64 JPEG.
 * Result is ~100-200 KB, well under Firestore's 1 MB document limit.
 */
suspend fun photoToBase64(path: String, maxSide: Int = 800, quality: Int = 70): String =
    withContext(Dispatchers.IO) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)

        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2

        val bmp = BitmapFactory.decodeFile(
            path, BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: throw IllegalStateException("Cannot read photo at $path")

        val scale = maxSide.toFloat() / maxOf(bmp.width, bmp.height)
        val degrees = when (
            ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
            )
        ) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        val matrix = Matrix().apply {
            if (scale < 1f) postScale(scale, scale)
            postRotate(degrees)
        }
        val result = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)

        val out = ByteArrayOutputStream()
        result.compress(Bitmap.CompressFormat.JPEG, quality, out)
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

/**
 * Writes a photo that came from the cloud (Base64 JPEG) to [file].
 * Returns false if the data is invalid. Used to bring photos back after a reinstall.
 */
suspend fun savePhotoFromBase64(base64: String, file: File): Boolean = withContext(Dispatchers.IO) {
    try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        if (BitmapFactory.decodeByteArray(bytes, 0, bytes.size) == null) return@withContext false
        file.parentFile?.mkdirs()
        file.writeBytes(bytes)
        true
    } catch (e: IllegalArgumentException) {
        false
    }
}
