package com.zykrave.toolixhub.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

object ImageUtils {

    fun applyExifOrientation(rawBytes: ByteArray, bitmap: Bitmap): Bitmap {
        return try {
            val exif = ExifInterface(ByteArrayInputStream(rawBytes))
            val orientation = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> {
                    matrix.postRotate(90f)
                    matrix.postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_TRANSVERSE -> {
                    matrix.postRotate(270f)
                    matrix.postScale(-1f, 1f)
                }
                else -> return bitmap
            }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (e: Exception) {
            bitmap
        }
    }

    fun detectMimeType(context: Context, uri: Uri?, rawBytes: ByteArray): String? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
        val fromBytes = boundsOpts.outMimeType?.takeIf { it.isNotBlank() }
        if (fromBytes != null) return fromBytes
        return if (uri != null) context.contentResolver.getType(uri)?.takeIf { it.isNotBlank() } else null
    }

    fun flattenAlphaOnWhite(bitmap: Bitmap): Bitmap {
        if (!bitmap.hasAlpha()) return bitmap
        return Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888).apply {
            val canvas = Canvas(this)
            canvas.drawColor(Color.WHITE)
            canvas.drawBitmap(bitmap, 0f, 0f, null)
        }
    }

    fun encodeForResizedOrCropped(
        bitmap: Bitmap,
        sourceMimeType: String?
    ): Triple<ByteArray, String, String> {
        val keepPng = sourceMimeType.equals("image/png", ignoreCase = true) ||
            sourceMimeType.equals("image/webp", ignoreCase = true)
        val stream = ByteArrayOutputStream()
        return if (keepPng) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            Triple(stream.toByteArray(), "png", "image/png")
        } else {
            val source = flattenAlphaOnWhite(bitmap)
            source.compress(Bitmap.CompressFormat.JPEG, 95, stream)
            Triple(stream.toByteArray(), "jpg", "image/jpeg")
        }
    }
}
