package com.agencia.envios.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import com.agencia.envios.data.local.BagSummary
import com.agencia.envios.ui.MainViewModel
import com.agencia.envios.ui.components.EmptyState
import com.agencia.envios.ui.components.StatPill
import com.agencia.envios.ui.components.StatusChip
import com.agencia.envios.util.formatDate
import com.agencia.envios.util.formatWeightLb

@Composable
fun BagsScreen(
    vm: MainViewModel,
    onOpenBag: (String) -> Unit,
) {
    val bags by vm.bags.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }

    val filtered = remember(bags, query) {
        if (query.isBlank()) {
            bags
        } else {
            bags.filter {
                it.code.contains(query.trim(), ignoreCase = true) ||
                    it.destination.contains(query.trim(), ignoreCase = true)
            }
        }
    }
    val inTransit = bags.count { it.status == "in_transit" || it.status == "sealed" }
    val received = bags.count { it.status == "received" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatPill(label = "Bultos", value = bags.size.toString(), modifier = Modifier.weight(1f))
                StatPill(label = "En tránsito", value = inTransit.toString(), modifier = Modifier.weight(1f))
                StatPill(label = "Recibidos", value = received.toString(), modifier = Modifier.weight(1f))
            }
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Buscar código o destino") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
            )
        }
        if (filtered.isEmpty()) {
            item {
                EmptyState(
                    title = if (bags.isEmpty()) "Sin bultos" else "Sin coincidencias",
                    text = if (bags.isEmpty()) {
                        "Sincroniza con Supabase o carga datos de ejemplo desde Ajustes."
                    } else {
                        "Prueba con otro código de bulto."
                    },
                    icon = Icons.Default.Inventory2,
                )
            }
        } else {
            items(filtered, key = { it.id }) { bag ->
                BagCard(bag = bag, onClick = { onOpenBag(bag.id) })
            }
        }
    }
}

@Composable
private fun BagCard(bag: BagSummary, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = bag.code,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                StatusChip(bag.status)
            }
            Text(
                text = "${bag.destination} · Vuelo ${formatDate(bag.flightDate)}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = "${bag.packageCount} paquetes · ${formatWeightLb(if (bag.computedWeight > 0) bag.computedWeight else bag.totalWeightLb)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val notes = bag.notes
            if (!notes.isNullOrBlank()) {
                Text(
                    text = notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
