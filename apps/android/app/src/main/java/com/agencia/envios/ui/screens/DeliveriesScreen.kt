package com.agencia.envios.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agencia.envios.ui.MainViewModel
import com.agencia.envios.ui.components.EmptyState
import com.agencia.envios.ui.components.PackageSummaryCard

@Composable
fun DeliveriesScreen(
    vm: MainViewModel,
    onOpenDelivery: (String) -> Unit,
) {
    val packages by vm.packages.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableStateOf(0) }

    val pending = remember(packages) {
        packages.filter { it.status == "arrived" || it.status == "out_for_delivery" }
            .sortedWith(compareBy({ it.status != "out_for_delivery" }, { it.reparto ?: "" }, { it.addressLine }))
    }
    val delivered = remember(packages) {
        packages.filter { it.status == "delivered" }
            .sortedByDescending { it.deliveredAt ?: "" }
    }
    val rows = if (selectedTab == 0) pending else delivered

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Pendientes (${pending.size})") },
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Entregadas (${delivered.size})") },
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 8.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    text = if (selectedTab == 0) {
                        "Abre una entrega para iniciar el reparto, llamar al destinatario o tomar la foto con sello."
                    } else {
                        "Entregas completadas. La foto y el estado quedan guardados para sincronizar."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (rows.isEmpty()) {
                item {
                    EmptyState(
                        title = if (selectedTab == 0) "Sin entregas pendientes" else "Sin entregas completadas",
                        text = if (selectedTab == 0) {
                            "Marca la llegada de un bulto para habilitar sus paquetes."
                        } else {
                            "Cuando entregues un paquete aparecerá aquí."
                        },
                        icon = if (selectedTab == 0) Icons.Default.LocalShipping else Icons.Default.CheckCircle,
                    )
                }
            } else {
                items(rows, key = { it.id }) { row ->
                    PackageSummaryCard(
                        row = row,
                        onClick = { onOpenDelivery(row.id) },
                    )
                }
            }
        }
    }
}
