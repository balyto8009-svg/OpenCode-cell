package com.agencia.envios.data.map

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.InputStream

data class MapInfo(
    val exists: Boolean,
    val sizeBytes: Long,
    val path: String,
) {
    companion object {
        fun load(context: Context): MapInfo {
            val file = mapFile(context)
            return MapInfo(
                exists = file.exists(),
                sizeBytes = if (file.exists()) file.length() else 0L,
                path = file.absolutePath,
            )
        }
    }
}

fun mapFile(context: Context): File = File(context.filesDir, "maps/holguin.mbtiles")

/**
 * Importa un archivo MBTiles desde el selector de documentos.
 * Se valida la cabecera SQLite antes de reemplazar el mapa actual.
 */
fun installMap(context: Context, uri: Uri) {
    val dir = File(context.filesDir, "maps").apply { mkdirs() }
    val target = File(dir, "holguin.mbtiles")
    val temp = File(dir, "holguin.mbtiles.tmp")

    context.contentResolver.openInputStream(uri)?.use { input ->
        val header = readHeader(input)
        if (String(header, Charsets.US_ASCII) != "SQLite format 3\u0000") {
            throw IllegalArgumentException("El archivo no parece ser un MBTiles/SQLite válido.")
        }
        temp.outputStream().use { output ->
            output.write(header)
            input.copyTo(output)
        }
    } ?: throw IllegalArgumentException("No se pudo abrir el archivo seleccionado.")

    if (target.exists() && !target.delete()) {
        temp.delete()
        throw IllegalStateException("No se pudo reemplazar el mapa anterior.")
    }
    if (!temp.renameTo(target)) {
        temp.copyTo(target, overwrite = true)
        temp.delete()
    }
}

private fun readHeader(input: InputStream): ByteArray {
    val header = ByteArray(16)
    var offset = 0
    while (offset < header.size) {
        val read = input.read(header, offset, header.size - offset)
        if (read <= 0) break
        offset += read
    }
    if (offset < header.size) {
        throw IllegalArgumentException("El archivo seleccionado está vacío o incompleto.")
    }
    return header
}

fun deleteMap(context: Context): Boolean = mapFile(context).delete()
