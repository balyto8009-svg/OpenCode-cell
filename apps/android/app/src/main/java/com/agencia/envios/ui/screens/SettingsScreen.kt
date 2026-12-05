package com.agencia.envios.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agencia.envios.ui.MainViewModel
import com.agencia.envios.ui.components.StatPill
import com.agencia.envios.util.formatBytes
import com.agencia.envios.util.formatDateTime

@Composable
fun SettingsScreen(vm: MainViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val syncState by vm.syncState.collectAsStateWithLifecycle()
    val outboxCount by vm.outboxCount.collectAsStateWithLifecycle()
    val conflictCount by vm.conflictCount.collectAsStateWithLifecycle()
    val mapInfo by vm.mapInfo.collectAsStateWithLifecycle()

    var url by remember { mutableStateOf("") }
    var key by remember { mutableStateOf("") }
    var person by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var dirty by remember { mutableStateOf(false) }
    var confirmDeleteMap by remember { mutableStateOf(false) }
    var confirmDemo by remember { mutableStateOf(false) }

    LaunchedEffect(settings) {
        if (!dirty) {
            url = settings.supabaseUrl
            key = settings.supabaseKey
            person = settings.deliveryPerson
        }
    }

    val mapPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) vm.importMap(uri)
    }

    if (confirmDeleteMap) {
        AlertDialog(
            onDismissRequest = { confirmDeleteMap = false },
            title = { Text("Eliminar mapa offline") },
            text = { Text("Se borrará el archivo holguin.mbtiles de este dispositivo. La app volverá a usar el mapa en línea.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteMap = false
                        vm.removeOfflineMap()
                    },
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteMap = false }) {
                    Text("Cancelar")
                }
            },
        )
    }

    if (confirmDemo) {
        AlertDialog(
            onDismissRequest = { confirmDemo = false },
            title = { Text("Cargar datos de ejemplo") },
            text = {
                Text(
                    "Se crearán clientes, destinatarios, paquetes, bultos y entregas de demostración. " +
                        "Solo se guardan en este teléfono y no se encolan para Supabase. " +
                        "Si ya existen datos locales, no se cargará nada.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDemo = false
                        vm.loadDemoData()
                    },
                ) {
                    Text("Cargar")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDemo = false }) {
                    Text("Cancelar")
                }
            },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SettingsCard(title = "Supabase", icon = Icons.Default.Cloud) {
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        dirty = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("URL del proyecto") },
                    placeholder = { Text("https://xxxx.supabase.co") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = key,
                    onValueChange = {
                        key = it
                        dirty = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Clave pública (anon)") },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showKey) "Ocultar clave" else "Mostrar clave",
                            )
                        }
                    },
                )
                OutlinedTextField(
                    value = person,
                    onValueChange = {
                        person = it
                        dirty = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Nombre del repartidor") },
                    placeholder = { Text("Ej. Yordan") },
                    singleLine = true,
                )
                Button(
                    onClick = {
                        dirty = false
                        vm.saveSettings(url, key, person)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Text("Guardar ajustes", modifier = Modifier.padding(start = 8.dp))
                }
                Text(
                    text = "Usa solo la clave anon public. No pegues la clave service_role en el teléfono.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        item {
            SettingsCard(title = "Sincronización", icon = Icons.Default.Sync) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatPill(
                        label = "En cola",
                        value = outboxCount.toString(),
                        modifier = Modifier.weight(1f),
                    )
                    StatPill(
                        label = "Conflictos",
                        value = conflictCount.toString(),
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    text = "Última sincronización: ${formatDateTime(settings.lastSyncAt)}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (!settings.lastSyncSummary.isNullOrBlank()) {
                    Text(
                        text = settings.lastSyncSummary.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val result = syncState.result
                if (result != null && result.errors.isNotEmpty()) {
                    Text(
                        text = "Errores del último intento:",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                    result.errors.take(4).forEach { error ->
                        Text(
                            text = "• $error",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                Button(
                    onClick = vm::syncNow,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !syncState.running,
                ) {
                    if (syncState.running) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(end = 8.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(Icons.Default.Sync, contentDescription = null)
                    }
                    Text("Sincronizar ahora", modifier = Modifier.padding(start = 8.dp))
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "El dispositivo sube primero la cola local y luego baja cambios por server_updated_at. " +
                        "Si hay conflicto gana el updated_at más reciente; si empatan, gana el servidor.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SettingsCard(title = "Mapa offline", icon = Icons.Default.Map) {
                Text(
                    text = if (mapInfo.exists) {
                        "Instalado: ${formatBytes(mapInfo.sizeBytes)}"
                    } else {
                        "No hay mapa offline instalado."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                SelectionContainer {
                    Text(
                        text = mapInfo.path,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = "Importa un archivo MBTiles de Holguín. Si no existe, el mapa usa OpenStreetMap en línea.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { mapPicker.launch(arrayOf("*/*")) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Text("Importar", modifier = Modifier.padding(start = 6.dp))
                    }
                    OutlinedButton(
                        onClick = { confirmDeleteMap = true },
                        modifier = Modifier.weight(1f),
                        enabled = mapInfo.exists,
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null)
                        Text("Eliminar", modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }
        }

        item {
            SettingsCard(title = "Datos de prueba", icon = Icons.Default.Info) {
                Text(
                    text = "Carga clientes, destinatarios, paquetes, bultos y entregas de ejemplo para probar la app sin Supabase.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedButton(
                    onClick = { confirmDemo = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Cargar datos de ejemplo")
                }
            }
        }

        item {
            SettingsCard(title = "Puesta en marcha", icon = Icons.Default.Info) {
                Text(
                    text = "En Supabase ejecuta las migraciones en este orden:",
                    style = MaterialTheme.typography.bodyMedium,
                )
                SelectionContainer {
                    Text(
                        text = "1. 0001_init.sql\n2. 0002_operations_sync.sql\n3. 0003_storage.sql",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Text(
                    text = "Las políticas RLS actuales son abiertas para desarrollo. Antes de producción hay que agregar autenticación y roles. " +
                        "La app Android sincroniza metadatos de fotos; la subida del archivo a Supabase Storage queda pendiente.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "Agencia Miami–Holguín · Android 0.1.0",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            content()
        }
    }
}
