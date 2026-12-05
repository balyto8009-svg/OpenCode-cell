package com.agencia.envios.data.gpx

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.agencia.envios.data.local.PackageRow
import com.agencia.envios.data.local.hasLocation
import com.agencia.envios.data.local.recipientName
import java.io.File
import java.time.Instant
import java.util.Locale

object GpxExporter {
    /** Genera un GPX con los paquetes filtrados que tengan coordenadas. */
    fun export(context: Context, rows: List<PackageRow>): File? {
        val withCoordinates = rows.filter { it.hasLocation }
        if (withCoordinates.isEmpty()) return null

        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val file = File(dir, "reparto-${System.currentTimeMillis()}.gpx")
        val generatedAt = Instant.now().toString()

        file.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
            writer.write(
                "<gpx version=\"1.1\" creator=\"Agencia Miami-Holguin\" " +
                    "xmlns=\"http://www.topografix.com/GPX/1/1\" " +
                    "xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" " +
                    "xsi:schemaLocation=\"http://www.topografix.com/GPX/1/1 " +
                    "http://www.topografix.com/GPX/1/1/gpx.xsd\">\n",
            )
            writer.write("  <metadata><time>${escape(generatedAt)}</time></metadata>\n")

            withCoordinates.forEach { row ->
                val latitude = row.latitude ?: return@forEach
                val longitude = row.longitude ?: return@forEach
                val lat = String.format(Locale.US, "%.7f", latitude)
                val lon = String.format(Locale.US, "%.7f", longitude)
                val description = listOfNotNull(
                    row.code,
                    row.addressLine,
                    row.reparto,
                    row.phonePrimary,
                ).joinToString(" · ")

                writer.write("  <wpt lat=\"$lat\" lon=\"$lon\">\n")
                writer.write("    <name>${escape(row.recipientName)}</name>\n")
                writer.write("    <desc>${escape(description)}</desc>\n")
                writer.write("    <sym>${if (row.status == "delivered") "Flag, Green" else "Flag, Red"}</sym>\n")
                writer.write("  </wpt>\n")
            }
            writer.write("</gpx>\n")
        }
        return file
    }

    fun share(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/gpx+xml"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Reparto Holguín")
            clipData = ClipData.newRawUri("GPX", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Compartir GPX"))
    }

    private fun escape(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
