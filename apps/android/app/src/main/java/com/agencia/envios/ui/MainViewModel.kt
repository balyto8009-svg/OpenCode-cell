package com.agencia.envios.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.agencia.envios.AgenciaApp
import com.agencia.envios.data.local.BagSummary
import com.agencia.envios.data.local.ComboEntity
import com.agencia.envios.data.local.ComboItemEntity
import com.agencia.envios.data.local.ComboOrderRow
import com.agencia.envios.data.local.CustomerEntity
import com.agencia.envios.data.local.DeliveryEntity
import com.agencia.envios.data.local.DeliveryPhotoEntity
import com.agencia.envios.data.local.NotificationEntity
import com.agencia.envios.data.local.PackageEntity
import com.agencia.envios.data.local.PackageRow
import com.agencia.envios.data.local.RecipientEntity
import com.agencia.envios.data.local.RemittanceRow
import com.agencia.envios.data.local.TrackingEventEntity
import com.agencia.envios.data.map.MapInfo
import com.agencia.envios.data.map.deleteMap
import com.agencia.envios.data.map.installMap
import com.agencia.envios.data.photo.PhotoStamper
import com.agencia.envios.data.prefs.AppSettings
import com.agencia.envios.data.sync.SyncResult
import com.agencia.envios.util.nowIso
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SyncUiState(
    val running: Boolean = false,
    val result: SyncResult? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AgenciaApp
    private val repository = app.repository
    private val syncManager = app.syncManager
    private val settingsRepository = app.settingsRepository

    // Se mantiene activo porque las entregas necesitan el nombre del repartidor
    // aunque la pantalla de Ajustes nunca se haya abierto.
    val settings: StateFlow<AppSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AppSettings(),
    )

    val packages: StateFlow<List<PackageRow>> = repository.packages.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val bags: StateFlow<List<BagSummary>> = repository.bags.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val customers: StateFlow<List<CustomerEntity>> = repository.customers.stateIn(
        scope = viewModelScope, started = SharingStarted.WhileSubscribed(5_000), initialValue = emptyList(),
    )
    val recipients: StateFlow<List<RecipientEntity>> = repository.recipients.stateIn(
        scope = viewModelScope, started = SharingStarted.WhileSubscribed(5_000), initialValue = emptyList(),
    )
    val remittances: StateFlow<List<RemittanceRow>> = repository.remittances.stateIn(
        scope = viewModelScope, started = SharingStarted.WhileSubscribed(5_000), initialValue = emptyList(),
    )
    val combos: StateFlow<List<ComboEntity>> = repository.combos.stateIn(
        scope = viewModelScope, started = SharingStarted.WhileSubscribed(5_000), initialValue = emptyList(),
    )
    val comboItems: StateFlow<List<ComboItemEntity>> = repository.comboItems.stateIn(
        scope = viewModelScope, started = SharingStarted.WhileSubscribed(5_000), initialValue = emptyList(),
    )
    val comboOrders: StateFlow<List<ComboOrderRow>> = repository.comboOrders.stateIn(
        scope = viewModelScope, started = SharingStarted.WhileSubscribed(5_000), initialValue = emptyList(),
    )
    val notifications: StateFlow<List<NotificationEntity>> = repository.notifications.stateIn(
        scope = viewModelScope, started = SharingStarted.WhileSubscribed(5_000), initialValue = emptyList(),
    )
    val unreadNotifications: StateFlow<Int> = repository.unreadNotifications.stateIn(
        scope = viewModelScope, started = SharingStarted.WhileSubscribed(5_000), initialValue = 0,
    )

    val outboxCount: StateFlow<Int> = repository.outboxCount.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0,
    )

    val conflictCount: StateFlow<Int> = repository.conflictCount.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0,
    )

    private val _syncState = MutableStateFlow(SyncUiState())
    val syncState: StateFlow<SyncUiState> = _syncState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val _mapInfo = MutableStateFlow(MapInfo.load(app))
    val mapInfo: StateFlow<MapInfo> = _mapInfo.asStateFlow()

    init {
        viewModelScope.launch {
            repository.seedIfEmpty()
            refreshMapInfo()
        }
    }

    fun syncNow() {
        if (_syncState.value.running) return
        viewModelScope.launch {
            _syncState.update { it.copy(running = true) }
            val result = runCatching { syncManager.sync() }.getOrElse { error ->
                SyncResult(errors = listOf(error.message ?: "Error desconocido"))
            }
            _syncState.update { it.copy(running = false, result = result) }
            _messages.emit(result.summary)
        }
    }

    fun saveSettings(url: String, key: String, deliveryPerson: String) {
        viewModelScope.launch {
            settingsRepository.saveConnection(url, key)
            settingsRepository.saveDeliveryPerson(deliveryPerson)
            _messages.emit("Ajustes guardados.")
        }
    }

    fun loadDemoData() {
        viewModelScope.launch {
            val created = repository.loadDemoData()
            _messages.emit(
                if (created) {
                    "Datos de ejemplo cargados. Son solo locales."
                } else {
                    "Ya existen datos locales; no se cargaron ejemplos."
                },
            )
        }
    }

    fun markBagArrived(bagId: String) {
        viewModelScope.launch {
            val updated = repository.markBagArrived(bagId)
            _messages.emit(if (updated) "Bulto marcado como recibido." else "El bulto ya estaba recibido.")
        }
    }

    fun startDelivery(packageId: String) {
        viewModelScope.launch {
            val updated = repository.startDelivery(
                packageId = packageId,
                deliveryPerson = settings.value.deliveryPerson,
            )
            _messages.emit(if (updated) "Paquete marcado en reparto." else "No se pudo iniciar la entrega.")
        }
    }

    fun deliverWithPhoto(
        row: PackageRow,
        rawPhoto: File,
        latitude: Double?,
        longitude: Double?,
        notes: String,
    ) {
        viewModelScope.launch {
            try {
                val stamped = withContext(Dispatchers.IO) {
                    PhotoStamper.stamp(
                        context = app,
                        source = rawPhoto,
                        row = row,
                        takenAt = nowIso(),
                        latitude = latitude,
                        longitude = longitude,
                    )
                }
                val saved = repository.deliverWithPhoto(
                    row = row,
                    photoFile = stamped,
                    latitude = latitude,
                    longitude = longitude,
                    notes = notes,
                    deliveryPerson = settings.value.deliveryPerson,
                )
                if (saved) {
                    _messages.emit("Entrega guardada con foto sellada.")
                } else {
                    stamped.delete()
                    _messages.emit("El paquete ya no existe en la base local.")
                }
            } catch (error: Exception) {
                _messages.emit("No se pudo guardar la entrega: ${error.message ?: "error desconocido"}")
            }
        }
    }

    fun importMap(uri: Uri) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { installMap(app, uri) }
                refreshMapInfo()
                _messages.emit("Mapa offline instalado.")
            } catch (error: Exception) {
                _messages.emit("No se pudo importar el mapa: ${error.message ?: "archivo inválido"}")
            }
        }
    }

    fun removeOfflineMap() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { deleteMap(app) }
            refreshMapInfo()
            _messages.emit("Mapa offline eliminado.")
        }
    }

    fun observePackagesInBag(bagId: String): Flow<List<PackageEntity>> =
        repository.observePackagesInBag(bagId)

    fun observeDelivery(packageId: String): Flow<DeliveryEntity?> =
        repository.observeDeliveryByPackage(packageId)

    fun observePhotos(deliveryId: String): Flow<List<DeliveryPhotoEntity>> =
        repository.observePhotos(deliveryId)

    fun observeTracking(packageId: String): Flow<List<TrackingEventEntity>> =
        repository.observeTracking(packageId)

    fun saveRemittance(id: String?, code: String, customerId: String, recipientId: String, amountUsd: Double, rate: Double, feeUsd: Double, notes: String?) {
        viewModelScope.launch {
            runCatching { repository.saveRemittance(id, code, customerId, recipientId, amountUsd, rate, feeUsd, notes) }
                .onSuccess { _messages.emit("Remesa guardada.") }
                .onFailure { _messages.emit("No se pudo guardar la remesa: ${it.message ?: "error"}") }
        }
    }

    fun updateRemittanceStatus(id: String, status: String) {
        viewModelScope.launch {
            runCatching { repository.updateRemittanceStatus(id, status) }
                .onFailure { _messages.emit("No se pudo actualizar la remesa.") }
        }
    }

    fun saveComboOrder(id: String?, code: String, comboId: String, customerId: String, recipientId: String, quantity: Int, priceUsd: Double, actualCostUsd: Double, notes: String?) {
        viewModelScope.launch {
            runCatching { repository.saveComboOrder(id, code, comboId, customerId, recipientId, quantity, priceUsd, actualCostUsd, notes) }
                .onSuccess { _messages.emit("Orden de combo guardada.") }
                .onFailure { _messages.emit("No se pudo guardar la orden: ${it.message ?: "error"}") }
        }
    }

    fun updateComboOrderStatus(id: String, status: String) {
        viewModelScope.launch {
            runCatching { repository.updateComboOrderStatus(id, status) }
                .onFailure { _messages.emit("No se pudo actualizar la orden.") }
        }
    }

    fun saveCombo(name: String, description: String?, sellPriceUsd: Double) {
        viewModelScope.launch {
            runCatching { repository.saveCombo(null, name, description, sellPriceUsd) }
                .onSuccess { _messages.emit("Combo guardado.") }
                .onFailure { _messages.emit("No se pudo guardar el combo.") }
        }
    }

    fun saveComboItem(comboId: String, name: String, quantity: Double) {
        viewModelScope.launch {
            runCatching { repository.saveComboItem(comboId, name, quantity) }
                .onSuccess { _messages.emit("Artículo agregado.") }
                .onFailure { _messages.emit("No se pudo agregar el artículo.") }
        }
    }

    fun toggleComboItemPurchased(item: com.agencia.envios.data.local.ComboItemEntity) {
        viewModelScope.launch {
            runCatching { repository.toggleComboItemPurchased(item) }
        }
    }

    fun addTrackingEvent(packageId: String, type: String, location: String?, description: String?) {
        viewModelScope.launch {
            runCatching { repository.addTrackingEvent(packageId, type, location, description) }
                .onSuccess { _messages.emit("Evento de tracking agregado.") }
                .onFailure { _messages.emit("No se pudo agregar el evento.") }
        }
    }

    fun createNotification(title: String, message: String, type: String, role: String?, url: String?) {
        viewModelScope.launch {
            runCatching { repository.createNotification(title, message, type, role, url) }
                .onSuccess { _messages.emit("Notificación creada.") }
                .onFailure { _messages.emit("No se pudo crear la notificación.") }
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            runCatching { repository.markNotificationRead(id) }
        }
    }

    private fun refreshMapInfo() {
        _mapInfo.value = MapInfo.load(app)
    }
}
