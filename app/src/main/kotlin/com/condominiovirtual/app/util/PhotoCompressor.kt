package com.condominiovirtual.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream

object PhotoCompressor {
  fun compressAndEncode(context: Context, uri: Uri): Result<String> {
    return try {
      val contentResolver = context.contentResolver

      // 1. Check EXIF orientation
      val orientation = try {
        contentResolver.openInputStream(uri)?.use { stream ->
          val exif = ExifInterface(stream)
          exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
      } catch (_: Exception) {
        ExifInterface.ORIENTATION_NORMAL
      }

      // 2. Decode bounds first to calculate sample size
      val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, options)
      }

      val origWidth = options.outWidth
      val origHeight = options.outHeight
      if (origWidth <= 0 || origHeight <= 0) {
        return Result.failure(Exception("Não foi possível carregar a imagem."))
      }

      val maxDimension = 1024
      var sampleSize = 1
      while (origWidth / sampleSize > maxDimension || origHeight / sampleSize > maxDimension) {
        sampleSize *= 2
      }

      // 3. Decode scaled bitmap
      val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
      val originalBitmap = contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, decodeOptions)
      } ?: return Result.failure(Exception("Não foi possível carregar a imagem."))

      // 4. Rotate bitmap if needed
      val matrix = Matrix()
      when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
      }

      var currentBitmap = if (!matrix.isIdentity) {
        Bitmap.createBitmap(
          originalBitmap,
          0,
          0,
          originalBitmap.width,
          originalBitmap.height,
          matrix,
          true,
        )
      } else {
        originalBitmap
      }

      // Ensure exact max dimension <= 1024
      val currentMax = maxOf(currentBitmap.width, currentBitmap.height)
      if (currentMax > maxDimension) {
        val scale = maxDimension.toFloat() / currentMax
        val scaledWidth = (currentBitmap.width * scale).toInt()
        val scaledHeight = (currentBitmap.height * scale).toInt()
        currentBitmap = Bitmap.createScaledBitmap(currentBitmap, scaledWidth, scaledHeight, true)
      }

      // 5. Compress JPEG
      var quality = 70
      val maxSizeBytes = 350 * 1024
      var outputBytes: ByteArray

      do {
        val stream = ByteArrayOutputStream()
        currentBitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
        outputBytes = stream.toByteArray()
        if (outputBytes.size <= maxSizeBytes || quality <= 40) {
          break
        }
        quality -= 10
      } while (quality >= 40)

      // 6. Base64 encode
      val base64String = Base64.encodeToString(outputBytes, Base64.NO_WRAP)
      if (base64String.length >= 700000) {
        Result.failure(Exception("A foto é demasiado grande."))
      } else {
        Result.success(base64String)
      }
    } catch (_: Exception) {
      Result.failure(Exception("Erro ao processar a foto."))
    }
  }
}
