package com.agencia.envios.util

import java.time.Instant
import java.time.LocalDate

/** Marca de tiempo ISO 8601 con zona, en UTC. */
fun nowIso(): String = Instant.now().toString()

/** Fecha local del dispositivo en formato YYYY-MM-DD. */
fun todayIso(): String = LocalDate.now().toString()
