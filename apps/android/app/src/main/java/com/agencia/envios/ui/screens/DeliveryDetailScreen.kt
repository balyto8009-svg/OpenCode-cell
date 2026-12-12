package com.agencia.envios.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.agencia.envios.data.local.DeliveryPhotoEntity
import com.agencia.envios.data.local.PackageRow
import com.agencia.envios.data.local.recipientName
import com.agencia.envios.data.location.LocationHelper
import com.agencia.envios.ui.MainViewModel
import com.agencia.envios.ui.components.EmptyState
import com.agencia.envios.ui.components.InfoRow
import com.agencia.envios.ui.components.StatusChip
import com.agencia.envios.util.formatDateTime
import com.agencia.envios.util.formatWeightLb
import java.io.File
import kotlinx.coroutines.flow.flowOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeliveryDetailScreen(
    vm: MainViewModel,
    packageId: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val packages by vm.packages.collectAsStateWithLifecycle()
    val row = packages.firstOrNull { it.id == packageId }

    val deliveryFlow = remember(packageId) { vm.observeDelivery(packageId) }
    val delivery by deliveryFlow.collectAsStateWithLifecycle(initialValue = null)
    val photosFlow = remember(delivery?.id) {
        delivery?.id?.let { deliveryId -> vm.observePhotos(deliveryId) } ?: flowOf(emptyList())
    }
    val photos by photosFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val trackingFlow = remember(packageId) { vm.observeTracking(packageId) }
    val trackingEvents by trackingFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    var notes by remember { mutableStateOf("") }
    var trackingType by remember { mutableStateOf("en_reparto") }
    var trackingLocation by remember { mutableStateOf("") }
    var trackingDescription by remember { mutableStateOf("") }
    var pendingPhoto by remember { mutableStateOf<File?>(null) }
    var pendingLocation by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var locationGranted by remember { mutableStateOf(hasLocationPermission(context)) }

    val requestLocation = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        locationGranted =
            permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    }

    val takePicture = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val file = pendingPhoto
        val currentRow = row
        if (success && file != null && currentRow != null) {
            vm.deliverWithPhoto(
                row = currentRow,
                rawPhoto = file,
                latitude = pendingLocation?.first,
                longitude = pendingLocation?.second,
                notes = notes,
            )
        } else {
            file?.delete()
        }
        pendingPhoto = null
        pendingLocation = null
    }

    fun requestLocationPermission() {
        requestLocation.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
        )
    }

    fun takeDeliveryPhoto() {
        pendingLocation = if (locationGranted) LocationHelper.lastKnown(context) else null
        val cameraDir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = runCatching { File.createTempFile("entrega-", ".jpg", cameraDir) }.getOrNull()
        if (file == null) {
            Toast.makeText(context, "No se pudo crear la foto temporal.", Toast.LENGTH_LONG).show()
            return
        }
        pendingPhoto = file
        val uri = runCatching {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
        }.getOrElse {
            file.delete()
            pendingPhoto = null
            Toast.makeText(context, "No se pudo preparar la foto.", Toast.LENGTH_LONG).show()
            return
        }
        runCatching { takePicture.launch(uri) }.onFailure {
            file.delete()
            pendingPhoto = null
            Toast.makeText(context, "No se pudo abrir la cámara.", Toast.LENGTH_LONG).show()
        }
    }

    fun callRecipient() {
        val phone = row?.phonePrimary
        if (phone.isNullOrBlank()) {
            Toast.makeText(context, "El destinatario no tiene teléfono.", Toast.LENGTH_LONG).show()
            return
        }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
        runCatching { context.startActivity(intent) }.onFailure {
            Toast.makeText(context, "No hay una app de llamadas.", Toast.LENGTH_LONG).show()
        }
    }

    fun openMap() {
        val current = row ?: return
        val intent = if (current.latitude != null && current.longitude != null) {
            Uri.parse(
                "geo:${current.latitude},${current.longitude}" +
                    "?q=${current.latitude},${current.longitude}" +
                    "(${Uri.encode(current.recipientName)})",
            )
        } else {
            val query = listOfNotNull(
                current.addressLine,
                current.municipality,
                "Holguín",
            ).joinToString(", ")
            Uri.parse("geo:0,0?q=${Uri.encode(query)}")
        }
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, intent))
        }.onFailure {
            Toast.makeText(context, "No hay una app de mapas instalada.", Toast.LENGTH_LONG).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Entrega") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
            )
        },
    ) { innerPadding ->
        if (row == null) {
            EmptyState(
                title = "Paquete no encontrado",
                text = "Actualiza la sincronización o vuelve a la lista de entregas.",
                modifier = Modifier.padding(innerPadding),
            )
            return@Scaffold
        }

        val canDeliver = row.status == "arrived" || row.status == "out_for_delivery"
        val deliveredAt = delivery?.delivered_at ?: row.deliveredAt

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                DeliveryHeaderCard(
                    row = row,
                    deliveryPerson = delivery?.delivery_person ?: row.deliveryPerson,
                    notes = delivery?.notes,
                    deliveredAt = deliveredAt,
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { callRecipient() },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Phone, contentDescription = null)
                        Text("Llamar", modifier = Modifier.padding(start = 6.dp))
                    }
                    OutlinedButton(
                        onClick = { openMap() },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Map, contentDescription = null)
                        Text("Mapa", modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }

            if (row.status == "arrived") {
                item {
                    Button(
                        onClick = { vm.startDelivery(row.id) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Text("Iniciar reparto", modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }

            if (canDeliver) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Evidencia de entrega",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "La foto se guarda con el sello ENTREGADO, fecha, hora, destinatario, código y GPS. Después se encola para sincronizar.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedTextField(
                                value = notes,
                                onValueChange = { notes = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Notas de la entrega (opcional)") },
                                minLines = 2,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = if (locationGranted) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                                Text(
                                    text = if (locationGranted) {
                                        "GPS habilitado para la foto."
                                    } else {
                                        "Sin permiso de GPS; la foto se guardará sin coordenadas."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                if (!locationGranted) {
                                    TextButton(
                                        onClick = { requestLocationPermission() },
                                    ) {
                                        Text("Permitir")
                                    }
                                }
                            }
                            Button(
                                onClick = { takeDeliveryPhoto() },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null)
                                Text("Tomar foto y marcar entregado", modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                }
            }

            if (row.status == "delivered") {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Column {
                                Text(
                                    text = "Entrega completada",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = formatDateTime(deliveredAt),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                }
            }

            if (row.status == "received" || row.status == "bagged" || row.status == "shipped") {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        Text(
                            text = "Marca la llegada del bulto en la pantalla Bultos para habilitar la entrega de este paquete.",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            if (row.status == "delivered") {
                item {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        text = "Fotos de entrega",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (photos.isEmpty()) {
                    item {
                        Text(
                            text = "No hay fotos locales para esta entrega. Puede que se haya completado en otro dispositivo.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    items(photos, key = { it.id }) { photo ->
                        DeliveryPhotoCard(photo)
                    }
                }
            }

            item {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(text = "Tracking", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Agregar evento", fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf("en_reparto", "entregado", "incidencia").forEach { t ->
                                TextButton(onClick = { trackingType = t }) { Text(if (trackingType == t) "[$t]" else t) }
                            }
                        }
                        OutlinedTextField(trackingLocation, { trackingLocation = it }, label = { Text("Ubicación") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(trackingDescription, { trackingDescription = it }, label = { Text("Descripción") }, modifier = Modifier.fillMaxWidth())
                        Button(onClick = {
                            vm.addTrackingEvent(packageId, trackingType, trackingLocation, trackingDescription)
                            trackingLocation = ""; trackingDescription = ""
                        }, modifier = Modifier.fillMaxWidth()) { Text("Guardar evento") }
                    }
                }
            }
            if (trackingEvents.isEmpty()) {
                item { Text("Sin eventos de tracking.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                items(trackingEvents, key = { it.id }) { ev ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(ev.type, fontWeight = FontWeight.SemiBold)
                            Text(formatDateTime(ev.occurred_at), style = MaterialTheme.typography.bodySmall)
                            if (!ev.location.isNullOrBlank()) Text(ev.location ?: "", style = MaterialTheme.typography.bodySmall)
                            if (!ev.description.isNullOrBlank()) Text(ev.description ?: "")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeliveryHeaderCard(
    row: PackageRow,
    deliveryPerson: String?,
    notes: String?,
    deliveredAt: String?,
) {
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.recipientName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = row.code,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusChip(row.status)
            }
            InfoRow("Dirección", listOfNotNull(row.addressLine, row.reparto, row.municipality).joinToString(", "))
            InfoRow("Teléfono", row.phonePrimary ?: "Sin teléfono")
            InfoRow("Paquete", "${row.description} · ${formatWeightLb(row.totalWeightLb)}")
            if (!deliveryPerson.isNullOrBlank()) {
                InfoRow("Repartidor", deliveryPerson.orEmpty())
            }
            if (!deliveredAt.isNullOrBlank()) {
                InfoRow("Entregado", formatDateTime(deliveredAt))
            }
            if (!notes.isNullOrBlank()) {
                InfoRow("Notas", notes.orEmpty())
            }
        }
    }
}

@Composable
private fun DeliveryPhotoCard(photo: DeliveryPhotoEntity) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column {
            val localPath = photo.local_path
            val file = localPath?.let { File(it) }
            if (file != null && file.exists()) {
                AsyncImage(
                    model = file,
                    contentDescription = "Foto de entrega",
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Foto sin archivo local en este dispositivo.",
                        color = Color.Gray,
                    )
                }
            }
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = photo.caption,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = formatDateTime(photo.taken_at),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val latitude = photo.latitude
                val longitude = photo.longitude
                if (latitude != null && longitude != null) {
                    Text(
                        text = "GPS: $latitude, $longitude",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun hasLocationPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
}
