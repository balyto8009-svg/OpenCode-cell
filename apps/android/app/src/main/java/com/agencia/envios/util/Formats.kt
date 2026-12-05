package com.agencia.envios.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.getDefault())
private val dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.getDefault())

fun formatDateTime(value: String?): String {
    if (value.isNullOrBlank()) return "—"
    return runCatching {
        Instant.parse(value).atZone(ZoneId.systemDefault()).format(dateTimeFormatter)
    }.getOrElse { value }
}

fun formatDate(value: String?): String {
    if (value.isNullOrBlank()) return "—"
    return runCatching {
        LocalDate.parse(value).format(dateFormatter)
    }.getOrElse { value }
}

fun formatWeightLb(value: Double): String {
    val lb = String.format(Locale.US, "%.1f", value)
    val kg = String.format(Locale.US, "%.1f", value * 0.45359237)
    return "$lb lb · $kg kg"
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1) String.format(Locale.US, "%.1f MB", mb) else "${bytes / 1024} KB"
}

fun shortName(firstName: String, lastName: String, secondLastName: String? = null): String {
    return listOfNotNull(firstName, lastName, secondLastName)
        .filter { it.isNotBlank() }
        .joinToString(" ")
}
