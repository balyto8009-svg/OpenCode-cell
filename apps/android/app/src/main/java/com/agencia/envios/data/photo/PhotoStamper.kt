package com.agencia.envios.data.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import androidx.exifinterface.media.ExifInterface
import com.agencia.envios.data.local.PackageRow
import com.agencia.envios.data.local.recipientName
import com.agencia.envios.util.formatDateTime
import java.io.File
import java.util.Locale
import java.util.UUID

/**
 * Sella la foto de entrega con "ENTREGADO", fecha/hora, destinatario,
 * código del paquete y coordenadas GPS (si están disponibles).
 */
object PhotoStamper {
    private const val MAX_DIMENSION = 1600

    fun stamp(
        context: Context,
        source: File,
        row: PackageRow,
        takenAt: String,
        latitude: Double?,
        longitude: Double?,
    ): File {
        val decoded = decodeSampled(source) ?: error("No se pudo leer la foto tomada.")
        val oriented = applyRotation(decoded, source)
        val stamped = drawOverlay(oriented, row, takenAt, latitude, longitude)

        val dir = File(context.filesDir, "entregas").apply { mkdirs() }
        val output = File(dir, "entrega-${UUID.randomUUID()}.jpg")
        output.outputStream().use { stream ->
            stamped.compress(Bitmap.CompressFormat.JPEG, 90, stream)
        }

        if (oriented !== decoded) decoded.recycle()
        oriented.recycle()
        stamped.recycle()
        source.delete()
        return output
    }

    private fun decodeSampled(source: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / sample > MAX_DIMENSION || bounds.outHeight / sample > MAX_DIMENSION) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(source.absolutePath, options)
    }

    private fun applyRotation(bitmap: Bitmap, source: File): Bitmap {
        val orientation = runCatching {
            ExifInterface(source).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap

        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun drawOverlay(
        bitmap: Bitmap,
        row: PackageRow,
        takenAt: String,
        latitude: Double?,
        longitude: Double?,
    ): Bitmap {
        val output = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawBitmap(bitmap, 0f, 0f, null)

        val textSize = output.width / 30f
        val margin = output.width * 0.045f
        val lineHeight = textSize * 1.45f
        val boxHeight = (lineHeight * 5.2f + margin).coerceAtMost(output.height * 0.5f)
        val top = output.height - boxHeight

        val background = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(175, 0, 0, 0)
        }
        canvas.drawRect(0f, top, output.width.toFloat(), output.height.toFloat(), background)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            this.textSize = textSize * 1.15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            this.textSize = textSize
            typeface = Typeface.DEFAULT
        }

        var y = top + margin + titlePaint.textSize
        canvas.drawText("ENTREGADO", margin, y, titlePaint)
        y += lineHeight

        val gps = if (latitude != null && longitude != null) {
            String.format(Locale.US, "GPS %.6f, %.6f", latitude, longitude)
        } else {
            "GPS no disponible"
        }
        canvas.drawText(row.recipientName, margin, y, bodyPaint)
        y += lineHeight
        canvas.drawText(row.code, margin, y, bodyPaint)
        y += lineHeight
        canvas.drawText(formatDateTime(takenAt), margin, y, bodyPaint)
        y += lineHeight
        canvas.drawText(gps, margin, y, bodyPaint)

        return output
    }
}
