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
import androidx.compose.material.icons.filled.AttachMoney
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
import com.agencia.envios.util.formatDate
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemittancesScreen(vm: MainViewModel) {
    val remittances by vm.remittances.collectAsStateWithLifecycle()
    val customers by vm.customers.collectAsStateWithLifecycle()
    val recipients by vm.recipients.collectAsStateWithLifecycle()

    var customerId by remember { mutableStateOf("") }
    var recipientId by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("320") }
    var fee by remember { mutableStateOf("0") }
    var notes by remember { mutableStateOf("") }
    var expandedCustomer by remember { mutableStateOf(false) }
    var expandedRecipient by remember { mutableStateOf(false) }

    val amountUsd = amount.toDoubleOrNull() ?: 0.0
    val rateValue = rate.toDoubleOrNull() ?: 0.0
    val feeUsd = fee.toDoubleOrNull() ?: 0.0
    val amountCup = amountUsd * rateValue
    val totalUsd = amountUsd + feeUsd

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatPill("Remesas", remittances.size.toString(), Modifier.weight(1f))
                StatPill("Pendientes", remittances.count { it.status == "pending" }.toString(), Modifier.weight(1f))
                StatPill("Entregadas", remittances.count { it.status == "delivered" }.toString(), Modifier.weight(1f))
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Nueva remesa", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (customers.isEmpty() || recipients.isEmpty()) {
                        Text("Necesitas clientes y destinatarios sincronizados/cargados para crear remesas.", style = MaterialTheme.typography.bodySmall)
                    }
                    ExposedDropdownMenuBox(expanded = expandedCustomer, onExpandedChange = { expandedCustomer = it }) {
                        OutlinedTextField(
                            value = customers.firstOrNull { it.id == customerId }?.let { "${it.first_name} ${it.last_name}" } ?: "",
                            onValueChange = {}, readOnly = true, label = { Text("Cliente") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expandedCustomer) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = expandedCustomer, onDismissRequest = { expandedCustomer = false }) {
                            customers.forEach { c ->
                                DropdownMenuItem(text = { Text("${c.first_name} ${c.last_name}") }, onClick = { customerId = c.id; expandedCustomer = false })
                            }
                        }
                    }
                    ExposedDropdownMenuBox(expanded = expandedRecipient, onExpandedChange = { expandedRecipient = it }) {
                        OutlinedTextField(
                            value = recipients.firstOrNull { it.id == recipientId }?.let { "${it.first_name} ${it.last_name}" } ?: "",
                            onValueChange = {}, readOnly = true, label = { Text("Destinatario") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expandedRecipient) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = expandedRecipient, onDismissRequest = { expandedRecipient = false }) {
                            recipients.forEach { r ->
                                DropdownMenuItem(text = { Text("${r.first_name} ${r.last_name}") }, onClick = { recipientId = r.id; expandedRecipient = false })
                            }
                        }
                    }
                    OutlinedTextField(amount, { amount = it }, label = { Text("Monto USD") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(rate, { rate = it }, label = { Text("Tasa CUP/USD") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(fee, { fee = it }, label = { Text("Comisión USD") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(notes, { notes = it }, label = { Text("Notas") }, modifier = Modifier.fillMaxWidth())
                    Text("A entregar: ${"%.2f".format(amountCup)} CUP · Total a cobrar: ${"%.2f".format(totalUsd)} USD", style = MaterialTheme.typography.bodySmall)
                    Button(
                        onClick = {
                            val code = "REM-${System.currentTimeMillis().toString().takeLast(8)}"
                            vm.saveRemittance(null, code, customerId, recipientId, amountUsd, rateValue, feeUsd, notes)
                            amount = ""; notes = ""
                        },
                        enabled = customerId.isNotBlank() && recipientId.isNotBlank() && amountUsd > 0 && rateValue > 0,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Guardar remesa") }
                }
            }
        }

        if (remittances.isEmpty()) {
            item { EmptyState("Sin remesas", "Crea una remesa o sincroniza.", Icons.Default.AttachMoney) }
        } else {
            items(remittances, key = { it.id }) { r ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(r.code, fontWeight = FontWeight.SemiBold)
                            Text(r.status)
                        }
                        Text("${r.recipient_name ?: "Destinatario"} · ${r.customer_name ?: "Cliente"}", style = MaterialTheme.typography.bodySmall)
                        Text("${"%.2f".format(r.amount_usd)} USD → ${"%.2f".format(r.amount_cup)} CUP · Comisión ${"%.2f".format(r.fee_usd)} USD")
                        Text(formatDate(r.created_at), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (r.status == "pending") TextButton(onClick = { vm.updateRemittanceStatus(r.id, "paid") }) { Text("Marcar pagada") }
                            if (r.status == "paid" || r.status == "pending") TextButton(onClick = { vm.updateRemittanceStatus(r.id, "delivered") }) { Text("Entregada") }
                            if (r.status != "cancelled" && r.status != "delivered") TextButton(onClick = { vm.updateRemittanceStatus(r.id, "cancelled") }) { Text("Cancelar") }
                        }
                    }
                }
            }
        }
    }
}
