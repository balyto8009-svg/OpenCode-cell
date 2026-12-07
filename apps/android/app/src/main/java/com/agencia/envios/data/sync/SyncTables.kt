package com.agencia.envios.data.sync

/** Orden de dependencias para empujar el outbox: padres antes que hijos. */
val SYNC_ORDER = listOf(
    "categories",
    "tariffs",
    "provinces",
    "municipalities",
    "exchange_rates",
    "customers",
    "recipients",
    "packages",
    "package_items",
    "package_photos",
    "invoices",
    "invoice_lines",
    "bags",
    "bag_packages",
    "bag_photos",
    "deliveries",
    "delivery_photos",
    "remittances",
    "combos",
    "combo_items",
    "combo_orders",
    "tracking_events",
    "notifications",
)

/** Tablas que se bajan desde Supabase. `app_settings` se omite (no tiene id). */
val ANDROID_SYNC_TABLES = SYNC_ORDER

val PHOTO_TABLES = setOf("package_photos", "bag_photos", "delivery_photos")

/** Columnas que Supabase devuelve como boolean y SQLite guarda como 0/1. */
val BOOLEAN_COLUMNS = setOf("active", "purchased")

fun syncOrderOf(entity: String): Int {
    val index = SYNC_ORDER.indexOf(entity)
    return if (index >= 0) index else Int.MAX_VALUE
}
