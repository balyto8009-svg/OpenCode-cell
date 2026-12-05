package com.agencia.envios.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agencia.envios.data.gpx.GpxExporter
import com.agencia.envios.data.local.PackageRow
import com.agencia.envios.data.local.hasLocation
import com.agencia.envios.data.local.recipientName
import com.agencia.envios.data.map.mapFile
import com.agencia.envios.ui.MainViewModel
import com.agencia.envios.util.formatDateTime
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.tileprovider.modules.OfflineTileProvider
import org.osmdroid.tileprovider.util.SimpleRegisterReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

private enum class DateFilter(val label: String) {
    ALL("Todo"),
    TODAY("Hoy"),
    LAST_WEEK("7 días"),
}

@Composable
fun MapScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val packages by vm.packages.collectAsStateWithLifecycle()
    val mapInfo by vm.mapInfo.collectAsStateWithLifecycle()

    var dateFilter by remember { mutableStateOf(DateFilter.ALL) }
    var selectedReparto by remember { mutableStateOf<String?>(null) }
    var onlyPending by remember { mutableStateOf(false) }

    val repartos = remember(packages) {
        packages.mapNotNull { it.reparto?.takeIf { value -> value.isNotBlank() } }
            .distinct()
            .sorted()
    }

    val today = LocalDate.now()
    val filtered = remember(packages, dateFilter, selectedReparto, onlyPending, today) {
        packages.filter { row ->
            val matchesReparto = selectedReparto == null || row.reparto == selectedReparto
            val matchesPending = !onlyPending || row.status == "arrived" || row.status == "out_for_delivery"
            val date = localDateOf(row.scheduledDate ?: row.receivedAt)
            val matchesDate = when (dateFilter) {
                DateFilter.ALL -> true
                DateFilter.TODAY -> date == today
                DateFilter.LAST_WEEK -> date != null && !date.isBefore(today.minusDays(6))
            }
            matchesReparto && matchesPending && matchesDate
        }
    }
    val withLocation = filtered.count { it.hasLocation }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DateFilter.entries.toList()) { filter ->
                    FilterChip(
                        selected = dateFilter == filter,
                        onClick = { dateFilter = filter },
                        label = { Text(filter.label) },
                    )
                }
                item {
                    FilterChip(
                        selected = onlyPending,
                        onClick = { onlyPending = !onlyPending },
                        label = { Text("Solo pendientes") },
                    )
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedReparto == null,
                        onClick = { selectedReparto = null },
                        label = { Text("Todos los repartos") },
                    )
                }
                items(repartos) { reparto ->
                    FilterChip(
                        selected = selectedReparto == reparto,
                        onClick = { selectedReparto = reparto },
                        label = { Text(reparto) },
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            DeliveryMap(
                rows = filtered,
                modifier = Modifier.fillMaxSize(),
            )

            Card(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                ),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = if (mapInfo.exists) "Mapa offline instalado" else "Mapa en línea (OSM)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (mapInfo.exists) {
                            "${withLocation} destinos con GPS"
                        } else {
                            "Importa holguin.mbtiles en Ajustes para trabajar sin internet."
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            if (withLocation == 0) {
                Card(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    ),
                ) {
                    Text(
                        text = "No hay paquetes con coordenadas para estos filtros. Agrega latitud/longitud al destinatario o cambia el filtro.",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${filtered.size} paquetes · $withLocation con GPS",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Exporta un GPX con los destinos filtrados.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(
                onClick = {
                    scope.launch {
                        val file = withContext(Dispatchers.IO) {
                            GpxExporter.export(context, filtered)
                        }
                        if (file == null) {
                            Toast.makeText(
                                context,
                                "No hay coordenadas para exportar.",
                                Toast.LENGTH_LONG,
                            ).show()
                        } else {
                            runCatching { GpxExporter.share(context, file) }.onFailure {
                                Toast.makeText(
                                    context,
                                    "No hay una app para compartir el GPX.",
                                    Toast.LENGTH_LONG,
                                ).show()
                            }
                        }
                    }
                },
            ) {
                Icon(Icons.Default.Download, contentDescription = null)
                Text("GPX", modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
}

@Composable
private fun DeliveryMap(
    rows: List<PackageRow>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val mapView = remember(context) {
        val offlineFile = mapFile(context)
        val offline = if (offlineFile.exists()) {
            runCatching {
                val provider = OfflineTileProvider(
                    SimpleRegisterReceiver(context),
                    arrayOf(offlineFile),
                )
                MapView(context, provider).apply {
                    setUseDataConnection(false)
                }
            }.getOrNull()
        } else {
            null
        }
        (offline ?: MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setUseDataConnection(true)
        }).apply {
            setMultiTouchControls(true)
            controller.setZoom(10.0)
            controller.setCenter(GeoPoint(20.8872, -76.2631))
        }
    }

    DisposableEffect(mapView, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            mapView.onResume()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier,
        update = { view ->
            view.overlays.removeAll { overlay -> overlay is Marker }
            rows.filter { it.hasLocation }.forEach { row ->
                val latitude = row.latitude ?: return@forEach
                val longitude = row.longitude ?: return@forEach
                val marker = Marker(view).apply {
                    position = GeoPoint(latitude, longitude)
                    title = row.recipientName
                    snippet = listOfNotNull(
                        row.code,
                        row.addressLine,
                        row.phonePrimary,
                        "Recibido: ${formatDateTime(row.receivedAt)}",
                    ).joinToString(" · ")
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    setOnMarkerClickListener { clicked, _ ->
                        clicked.showInfoWindow()
                        true
                    }
                }
                view.overlays.add(marker)
            }
            view.invalidate()
        },
    )
}

private fun localDateOf(raw: String?): LocalDate? {
    if (raw.isNullOrBlank()) return null
    return runCatching {
        Instant.parse(raw).atZone(ZoneId.systemDefault()).toLocalDate()
    }.getOrElse {
        runCatching { LocalDate.parse(raw) }.getOrNull()
    }
}
