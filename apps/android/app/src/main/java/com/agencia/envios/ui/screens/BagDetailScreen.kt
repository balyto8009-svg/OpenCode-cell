package com.agencia.envios.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agencia.envios.data.local.PackageEntity
import com.agencia.envios.ui.MainViewModel
import com.agencia.envios.ui.components.EmptyState
import com.agencia.envios.ui.components.InfoRow
import com.agencia.envios.ui.components.StatusChip
import com.agencia.envios.util.formatDate
import com.agencia.envios.util.formatDateTime
import com.agencia.envios.util.formatWeightLb

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BagDetailScreen(
    vm: MainViewModel,
    bagId: String,
    onBack: () -> Unit,
) {
    val bags by vm.bags.collectAsStateWithLifecycle()
    val bag = bags.firstOrNull { it.id == bagId }
    val packagesFlow = remember(bagId) { vm.observePackagesInBag(bagId) }
    val packages by packagesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    var confirmArrival by remember { mutableStateOf(false) }

    if (confirmArrival) {
        AlertDialog(
            onDismissRequest = { confirmArrival = false },
            title = { Text("Marcar llegada") },
            text = {
                Text("Se marcarán como llegados los paquetes del bulto que aún no estén entregados. Esta acción se sincronizará después.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmArrival = false
                        vm.markBagArrived(bagId)
                    },
                ) {
                    Text("Confirmar llegada")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmArrival = false }) {
                    Text("Cancelar")
                }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(bag?.code ?: "Bulto") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
            )
        },
    ) { innerPadding ->
        if (bag == null) {
            EmptyState(
                title = "Bulto no encontrado",
                text = "Actualiza la sincronización o vuelve a la lista.",
                modifier = Modifier.padding(innerPadding),
            )
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = bag.code,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            StatusChip(bag.status)
                        }
                        InfoRow("Destino", bag.destination)
                        InfoRow("Fecha de vuelo", formatDate(bag.flightDate))
                        InfoRow("Llegada", formatDateTime(bag.arrivedAt))
                        InfoRow(
                            "Contenido",
                            "${bag.packageCount} paquetes · ${formatWeightLb(if (bag.computedWeight > 0) bag.computedWeight else bag.totalWeightLb)}",
                        )
                        if (!bag.notes.isNullOrBlank()) {
                            InfoRow("Notas", bag.notes.orEmpty())
                        }
                        if (bag.status != "received") {
                            Button(
                                onClick = { confirmArrival = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                            ) {
                                Text("Marcar llegada del bulto")
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Paquetes del bulto",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            if (packages.isEmpty()) {
                item {
                    EmptyState(
                        title = "Sin paquetes",
                        text = "Este bulto no tiene paquetes asignados en la base local.",
                    )
                }
            } else {
                items(packages, key = { it.id }) { pkg ->
                    PackageInBagRow(pkg)
                }
            }
        }
    }
}

@Composable
private fun PackageInBagRow(pkg: PackageEntity) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = pkg.code,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                StatusChip(pkg.status)
            }
            Text(
                text = pkg.description,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = formatWeightLb(pkg.total_weight_lb),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
