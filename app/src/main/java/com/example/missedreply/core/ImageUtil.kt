package com.example.missedreply.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File

object ImageUtil {

    /**
     * 선택한 이미지를 MMS 용량 제한에 맞게 줄여 JPEG 로 저장합니다.
     * (긴 변 1024px, 약 250KB 이하)
     */
    fun importAsJpeg(
        ctx: Context,
        uri: Uri,
        dest: File,
        maxPx: Int = 1024,
        maxBytes: Int = 250_000
    ): Boolean {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false

            var sample = 1
            while (bounds.outWidth / sample > maxPx * 2 || bounds.outHeight / sample > maxPx * 2) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return false

            val scale = minOf(1f, maxPx.toFloat() / maxOf(bmp.width, bmp.height))
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    bmp,
                    (bmp.width * scale).toInt().coerceAtLeast(1),
                    (bmp.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                bmp
            }

            var quality = 85
            var bytes: ByteArray
            do {
                val bos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, bos)
                bytes = bos.toByteArray()
                quality -= 10
            } while (bytes.size > maxBytes && quality >= 35)

            dest.parentFile?.mkdirs()
            dest.writeBytes(bytes)
            true
        } catch (e: Exception) {
            false
        }
    }
}
