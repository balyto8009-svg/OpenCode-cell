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
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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

@Composable
fun NotificationsScreen(vm: MainViewModel) {
    val notifications by vm.notifications.collectAsStateWithLifecycle()
    val unread by vm.unreadNotifications.collectAsStateWithLifecycle()
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatPill("Avisos", notifications.size.toString(), Modifier.weight(1f))
                StatPill("Sin leer", unread.toString(), Modifier.weight(1f))
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Nuevo aviso", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(title, { title = it }, label = { Text("Título") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(message, { message = it }, label = { Text("Mensaje") }, modifier = Modifier.fillMaxWidth())
                    Button(onClick = { vm.createNotification(title, message, "info", null, null); title = ""; message = "" }, enabled = title.isNotBlank() && message.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                        Text("Crear aviso")
                    }
                }
            }
        }
        if (notifications.isEmpty()) {
            item { EmptyState("Sin avisos", "Los avisos sincronizados aparecerán aquí.", Icons.Default.Notifications) }
        } else {
            items(notifications, key = { it.id }) { n ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(n.title, fontWeight = FontWeight.SemiBold)
                            Text(if (n.read_at == null) "Nueva" else "Leída", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(n.message, style = MaterialTheme.typography.bodyMedium)
                        Text(formatDate(n.created_at), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (n.read_at == null) {
                            TextButton(onClick = { vm.markNotificationRead(n.id) }) { Text("Marcar leída") }
                        }
                    }
                }
            }
        }
    }
}
