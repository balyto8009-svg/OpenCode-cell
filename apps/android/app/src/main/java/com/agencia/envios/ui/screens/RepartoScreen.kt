package com.agencia.envios.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agencia.envios.ui.MainViewModel
import com.agencia.envios.ui.components.EmptyState
import com.agencia.envios.ui.components.PackageSummaryCard

@Composable
fun RepartoScreen(
    vm: MainViewModel,
    onOpenDelivery: (String) -> Unit,
) {
    val packages by vm.packages.collectAsStateWithLifecycle()
    var selectedReparto by remember { mutableStateOf<String?>(null) }

    val active = remember(packages) {
        packages.filter { it.status in setOf("arrived", "out_for_delivery", "delivered") }
    }
    val repartos = remember(active) {
        active.mapNotNull { it.reparto?.takeIf { value -> value.isNotBlank() } }
            .distinct()
            .sorted()
    }
    val filtered = remember(active, selectedReparto) {
        if (selectedReparto == null) active else active.filter { it.reparto == selectedReparto }
    }
    val groups = remember(filtered) {
        filtered.groupBy { it.reparto?.takeIf { value -> value.isNotBlank() } ?: "Sin reparto" }
            .toSortedMap()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                text = "Organiza los paquetes por zona y abre cada entrega para llamar, ubicar al destinatario o tomar la foto.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedReparto == null,
                        onClick = { selectedReparto = null },
                        label = { Text("Todos (${active.size})") },
                    )
                }
                items(repartos) { reparto ->
                    val count = active.count { it.reparto == reparto }
                    FilterChip(
                        selected = selectedReparto == reparto,
                        onClick = { selectedReparto = reparto },
                        label = { Text("$reparto ($count)") },
                    )
                }
            }
        }

        if (groups.isEmpty()) {
            item {
                EmptyState(
                    title = "Sin paquetes en reparto",
                    text = "Marca la llegada de un bulto o sincroniza para ver paquetes disponibles.",
                    icon = Icons.Default.Route,
                )
            }
        } else {
            groups.forEach { (reparto, rows) ->
                val pending = rows.count { it.status != "delivered" }
                item(key = "header-$reparto") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = reparto,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "$pending pendientes · ${rows.size - pending} entregados",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                items(rows.sortedBy { it.addressLine }, key = { it.id }) { row ->
                    PackageSummaryCard(
                        row = row,
                        onClick = { onOpenDelivery(row.id) },
                    )
                }
            }
        }
    }
}
