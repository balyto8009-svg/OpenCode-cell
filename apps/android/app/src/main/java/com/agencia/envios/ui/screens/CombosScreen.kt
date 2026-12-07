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
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.agencia.envios.ui.components.StatPill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CombosScreen(vm: MainViewModel) {
    val combos by vm.combos.collectAsStateWithLifecycle()
    val comboItems by vm.comboItems.collectAsStateWithLifecycle()
    val orders by vm.comboOrders.collectAsStateWithLifecycle()
    val customers by vm.customers.collectAsStateWithLifecycle()
    val recipients by vm.recipients.collectAsStateWithLifecycle()

    var comboId by remember { mutableStateOf("") }
    var customerId by remember { mutableStateOf("") }
    var recipientId by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("1") }
    var price by remember { mutableStateOf("") }
    var cost by remember { mutableStateOf("0") }
    var notes by remember { mutableStateOf("") }
    var expCombo by remember { mutableStateOf(false) }
    var expCustomer by remember { mutableStateOf(false) }
    var expRecipient by remember { mutableStateOf(false) }

    var newComboName by remember { mutableStateOf("") }
    var newComboDesc by remember { mutableStateOf("") }
    var newComboPrice by remember { mutableStateOf("") }
    var itemName by remember { mutableStateOf("") }
    var itemQty by remember { mutableStateOf("1") }
    var itemComboId by remember { mutableStateOf("") }
    var expItemCombo by remember { mutableStateOf(false) }

    val selectedCombo = combos.firstOrNull { it.id == comboId }
    val qty = quantity.toIntOrNull() ?: 1
    val priceUsd = price.toDoubleOrNull() ?: (selectedCombo?.sell_price_usd ?: 0.0)
    val costUsd = cost.toDoubleOrNull() ?: 0.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatPill("Combos", combos.size.toString(), Modifier.weight(1f))
                StatPill("Órdenes", orders.size.toString(), Modifier.weight(1f))
                StatPill("Entregadas", orders.count { it.status == "delivered" }.toString(), Modifier.weight(1f))
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Nuevo combo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(newComboName, { newComboName = it }, label = { Text("Nombre") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(newComboDesc, { newComboDesc = it }, label = { Text("Descripción") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(newComboPrice, { newComboPrice = it }, label = { Text("Precio USD") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Button(onClick = {
                        vm.saveCombo(newComboName, newComboDesc, newComboPrice.toDoubleOrNull() ?: 0.0)
                        newComboName = ""; newComboDesc = ""; newComboPrice = ""
                    }, enabled = newComboName.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Guardar combo") }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Agregar artículo a combo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    ExposedDropdownMenuBox(expanded = expItemCombo, onExpandedChange = { expItemCombo = it }) {
                        OutlinedTextField(value = combos.firstOrNull { it.id == itemComboId }?.name ?: "", onValueChange = {}, readOnly = true, label = { Text("Combo") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expItemCombo) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = expItemCombo, onDismissRequest = { expItemCombo = false }) {
                            combos.forEach { c -> DropdownMenuItem(text = { Text(c.name) }, onClick = { itemComboId = c.id; expItemCombo = false }) }
                        }
                    }
                    OutlinedTextField(itemName, { itemName = it }, label = { Text("Artículo") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(itemQty, { itemQty = it }, label = { Text("Cantidad") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Button(onClick = {
                        vm.saveComboItem(itemComboId, itemName, itemQty.toDoubleOrNull() ?: 1.0)
                        itemName = ""; itemQty = "1"
                    }, enabled = itemComboId.isNotBlank() && itemName.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Agregar artículo") }
                }
            }
        }

        if (combos.isNotEmpty()) {
            item { Text("Catálogo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
            items(combos, key = { it.id }) { c ->
                val itemsForCombo = comboItems.filter { it.combo_id == c.id }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(c.name, fontWeight = FontWeight.SemiBold)
                        Text("${"%.2f".format(c.sell_price_usd)} USD · ${itemsForCombo.size} artículos", style = MaterialTheme.typography.bodySmall)
                        itemsForCombo.forEach { ci ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("• ${ci.name} x${ci.quantity}")
                                TextButton(onClick = { vm.toggleComboItemPurchased(ci) }) { Text(if (ci.purchased) "Comprado" else "Pendiente") }
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Nueva orden de combo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (combos.isEmpty()) Text("Crea un combo primero.", style = MaterialTheme.typography.bodySmall)

                    ExposedDropdownMenuBox(expanded = expCombo, onExpandedChange = { expCombo = it }) {
                        OutlinedTextField(value = selectedCombo?.name ?: "", onValueChange = {}, readOnly = true, label = { Text("Combo") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expCombo) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = expCombo, onDismissRequest = { expCombo = false }) {
                            combos.forEach { c -> DropdownMenuItem(text = { Text("${c.name} (${"%.2f".format(c.sell_price_usd)} USD)") }, onClick = {
                                comboId = c.id; if (price.isBlank()) price = c.sell_price_usd.toString(); expCombo = false
                            }) }
                        }
                    }
                    ExposedDropdownMenuBox(expanded = expCustomer, onExpandedChange = { expCustomer = it }) {
                        OutlinedTextField(value = customers.firstOrNull { it.id == customerId }?.let { "${it.first_name} ${it.last_name}" } ?: "", onValueChange = {}, readOnly = true, label = { Text("Cliente") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expCustomer) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = expCustomer, onDismissRequest = { expCustomer = false }) {
                            customers.forEach { c -> DropdownMenuItem(text = { Text("${c.first_name} ${c.last_name}") }, onClick = { customerId = c.id; expCustomer = false }) }
                        }
                    }
                    ExposedDropdownMenuBox(expanded = expRecipient, onExpandedChange = { expRecipient = it }) {
                        OutlinedTextField(value = recipients.firstOrNull { it.id == recipientId }?.let { "${it.first_name} ${it.last_name}" } ?: "", onValueChange = {}, readOnly = true, label = { Text("Destinatario") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expRecipient) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = expRecipient, onDismissRequest = { expRecipient = false }) {
                            recipients.forEach { r -> DropdownMenuItem(text = { Text("${r.first_name} ${r.last_name}") }, onClick = { recipientId = r.id; expRecipient = false }) }
                        }
                    }
                    OutlinedTextField(quantity, { quantity = it }, label = { Text("Cantidad") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(price, { price = it }, label = { Text("Precio USD") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(cost, { cost = it }, label = { Text("Costo real USD") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(notes, { notes = it }, label = { Text("Notas") }, modifier = Modifier.fillMaxWidth())
                    Button(onClick = {
                        val code = "CMB-${System.currentTimeMillis().toString().takeLast(8)}"
                        vm.saveComboOrder(null, code, comboId, customerId, recipientId, qty, priceUsd, costUsd, notes)
                        notes = ""
                    }, enabled = comboId.isNotBlank() && customerId.isNotBlank() && recipientId.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Guardar orden") }
                }
            }
        }

        if (orders.isEmpty()) {
            item { EmptyState("Sin órdenes", "Crea una orden o sincroniza.", Icons.Default.Inventory2) }
        } else {
            items(orders, key = { it.id }) { o ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(o.code, fontWeight = FontWeight.SemiBold); Text(o.status)
                        }
                        Text("${o.combo_name ?: "Combo"} · x${o.quantity}", style = MaterialTheme.typography.bodySmall)
                        Text("${o.recipient_name ?: "Destinatario"} · ${o.customer_name ?: "Cliente"}", style = MaterialTheme.typography.bodySmall)
                        Text("${"%.2f".format(o.price_usd)} USD · costo ${"%.2f".format(o.actual_cost_usd)} USD")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (o.status == "requested") TextButton(onClick = { vm.updateComboOrderStatus(o.id, "confirmed") }) { Text("Confirmar") }
                            if (o.status == "confirmed" || o.status == "requested") TextButton(onClick = { vm.updateComboOrderStatus(o.id, "purchased") }) { Text("Comprado") }
                            if (o.status != "delivered" && o.status != "cancelled") TextButton(onClick = { vm.updateComboOrderStatus(o.id, "delivered") }) { Text("Entregado") }
                        }
                    }
                }
            }
        }
    }
}
