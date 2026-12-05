package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.StockolmoDatabase
import com.example.data.preferences.AppPreferences
import com.example.data.repository.OrderRepository
import com.example.domain.model.DEFAULT_UNIT_PRICE
import com.example.domain.model.DeliveryFilter
import com.example.domain.model.FlavorItem
import com.example.domain.model.Formatters
import com.example.domain.model.MAX_UNIT_PRICE
import com.example.domain.model.Order
import com.example.domain.model.OrderStats
import com.example.domain.model.OrderStatusFilter
import com.example.domain.model.PaymentMethod
import com.example.export.BackupSerializer
import com.example.export.DecodedBackup
import com.example.export.ExcelExporter
import com.example.export.PdfExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicLong

data class UiMessage(
    val id: Long,
    val text: String
)

data class TicketPdfAction(
    val id: Long,
    val file: File,
    val isPrint: Boolean
)

data class OrdersUiState(
    val isReady: Boolean = false,
    val unitPrice: Int = DEFAULT_UNIT_PRICE,
    val flavors: List<FlavorItem> = emptyList(),
    val allOrders: List<Order> = emptyList(),
    val filteredOrders: List<Order> = emptyList(),
    val stats: OrderStats = OrderStats(),
    val searchQuery: String = "",
    val statusFilter: OrderStatusFilter = OrderStatusFilter.ALL,
    val deliveryFilter: DeliveryFilter = DeliveryFilter.ALL,
    val flavorFilterId: String? = null,
    val snackbarEvent: UiMessage? = null,
    val pendingBackupImport: DecodedBackup? = null,
    val showOrderForm: Boolean = false,
    val editingOrderId: String? = null,
    val isSavingOrder: Boolean = false,
    val isGeneratingTicketPdf: Boolean = false,
    val ticketPdfAction: TicketPdfAction? = null
)

@OptIn(FlowPreview::class)
class OrdersViewModel(
    private val repository: OrderRepository
) : ViewModel() {

    private val messageIds = AtomicLong(0L)

    private val searchQueryFlow = MutableStateFlow("")
    private val statusFilterFlow = MutableStateFlow(OrderStatusFilter.ALL)
    private val deliveryFilterFlow = MutableStateFlow(DeliveryFilter.ALL)
    private val flavorFilterIdFlow = MutableStateFlow<String?>(null)
    private val snackbarFlow = MutableStateFlow<UiMessage?>(null)
    private val pendingBackupFlow = MutableStateFlow<DecodedBackup?>(null)
    private val showOrderFormFlow = MutableStateFlow(false)
    private val editingOrderIdFlow = MutableStateFlow<String?>(null)
    private val isSavingOrderFlow = MutableStateFlow(false)
    private val isGeneratingTicketPdfFlow = MutableStateFlow(false)
    private val ticketPdfActionFlow = MutableStateFlow<TicketPdfAction?>(null)
    private val readyFlow = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            runCatching {
                repository.initializeApp()
                repository.flavors.first()
                repository.orders.first()
            }.onFailure {
                postMessage("Error al inicializar los datos locales")
            }
            readyFlow.value = true
        }
    }

    private fun postMessage(text: String) {
        snackbarFlow.value = UiMessage(id = messageIds.incrementAndGet(), text = text)
    }

    private val baseDataFlow = combine(
        readyFlow,
        repository.unitPrice,
        repository.flavors
    ) { isReady, unitPrice, flavors ->
        BaseDataBundle(isReady, unitPrice, flavors)
    }

    private val statsFlow = combine(
        repository.orders,
        repository.flavors
    ) { orders, flavors ->
        OrderRepository.calculateStats(orders, flavors)
    }.flowOn(Dispatchers.Default)

    private val debouncedFiltersFlow = combine(
        searchQueryFlow.debounce(150),
        statusFilterFlow,
        deliveryFilterFlow,
        flavorFilterIdFlow
    ) { q, sf, df, ff ->
        FilterBundle(q, sf, df, ff)
    }

    private val filteredOrdersFlow = combine(
        repository.orders,
        debouncedFiltersFlow
    ) { orders, filters ->
        val q = filters.searchQuery.trim()
        orders.filter { order ->
            val matchesStatus = when (filters.statusFilter) {
                OrderStatusFilter.ALL -> true
                OrderStatusFilter.PAID -> order.isPaid
                OrderStatusFilter.PENDING -> !order.isPaid
            }
            val matchesDelivery = when (filters.deliveryFilter) {
                DeliveryFilter.ALL -> true
                DeliveryFilter.DELIVERED -> order.isDelivered
                DeliveryFilter.NOT_DELIVERED -> !order.isDelivered
            }
            val matchesFlavor = filters.flavorFilterId == null ||
                order.quantityFor(filters.flavorFilterId) > 0
            val matchesQuery = q.isEmpty() ||
                order.clientName.contains(q, ignoreCase = true) ||
                order.id.contains(q, ignoreCase = true) ||
                (order.clientPhone?.contains(q, ignoreCase = true) == true) ||
                (order.notes?.contains(q, ignoreCase = true) == true)
            matchesStatus && matchesDelivery && matchesFlavor && matchesQuery
        }
    }.flowOn(Dispatchers.Default)

    private val uiFiltersImmediateFlow = combine(
        searchQueryFlow,
        statusFilterFlow,
        deliveryFilterFlow,
        flavorFilterIdFlow
    ) { q, sf, df, ff ->
        FilterBundle(q, sf, df, ff)
    }

    private val modalStateFlow = combine(
        showOrderFormFlow,
        editingOrderIdFlow,
        isSavingOrderFlow,
        isGeneratingTicketPdfFlow,
        ticketPdfActionFlow
    ) { showForm, editingId, isSaving, isPdfBusy, pdfAction ->
        ModalStateBundle(showForm, editingId, isSaving, isPdfBusy, pdfAction)
    }

    private val metaStateFlow = combine(
        snackbarFlow,
        pendingBackupFlow,
        modalStateFlow
    ) { msg, pendingBackup, modal ->
        MetaBundle(msg, pendingBackup, modal)
    }

    val uiState: StateFlow<OrdersUiState> = combine(
        baseDataFlow,
        combine(repository.orders, filteredOrdersFlow, statsFlow) { all, filtered, stats ->
            Triple(all, filtered, stats)
        },
        uiFiltersImmediateFlow,
        metaStateFlow
    ) { base, ordersTriple, filters, meta ->
        OrdersUiState(
            isReady = base.isReady,
            unitPrice = base.unitPrice,
            flavors = base.flavors,
            allOrders = ordersTriple.first,
            filteredOrders = ordersTriple.second,
            stats = ordersTriple.third,
            searchQuery = filters.searchQuery,
            statusFilter = filters.statusFilter,
            deliveryFilter = filters.deliveryFilter,
            flavorFilterId = filters.flavorFilterId,
            snackbarEvent = meta.snackbarEvent,
            pendingBackupImport = meta.pendingBackup,
            showOrderForm = meta.modal.showOrderForm,
            editingOrderId = meta.modal.editingOrderId,
            isSavingOrder = meta.modal.isSavingOrder,
            isGeneratingTicketPdf = meta.modal.isGeneratingTicketPdf,
            ticketPdfAction = meta.modal.ticketPdfAction
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = OrdersUiState()
    )

    fun openNewOrderForm() {
        editingOrderIdFlow.value = null
        showOrderFormFlow.value = true
    }

    fun openEditOrderForm(orderId: String) {
        editingOrderIdFlow.value = orderId
        showOrderFormFlow.value = true
    }

    fun dismissOrderForm() {
        if (!isSavingOrderFlow.value) {
            showOrderFormFlow.value = false
            editingOrderIdFlow.value = null
        }
    }

    fun updateUnitPrice(newPrice: Int, applyToPendingOrders: Boolean) {
        viewModelScope.launch {
            if (newPrice !in 1..MAX_UNIT_PRICE) {
                postMessage("Ingresá un precio válido entre $1 y ${Formatters.formatCurrency(MAX_UNIT_PRICE)}")
                return@launch
            }
            runCatching {
                repository.updateUnitPrice(newPrice, applyToPendingOrders)
            }.onSuccess {
                postMessage(
                    if (applyToPendingOrders) {
                        "Precio actualizado a ${Formatters.formatCurrency(newPrice)} (aplicado a pendientes)"
                    } else {
                        "Precio por bandeja actualizado a ${Formatters.formatCurrency(newPrice)}"
                    }
                )
            }.onFailure {
                postMessage("No se pudo actualizar el precio")
            }
        }
    }

    fun saveFlavor(
        existingId: String?,
        displayName: String,
        emoji: String,
        tagline: String,
        colorHex: Long,
        isActive: Boolean = true
    ) {
        viewModelScope.launch {
            if (displayName.isBlank()) {
                postMessage("El nombre del gusto es obligatorio")
                return@launch
            }
            runCatching {
                repository.saveFlavor(
                    existingId = existingId,
                    displayName = displayName,
                    emoji = emoji,
                    tagline = tagline,
                    colorHex = colorHex,
                    isActive = isActive
                )
            }.onSuccess { saved ->
                postMessage(
                    if (existingId == null) {
                        "Gusto \"${saved.displayName}\" agregado"
                    } else {
                        "Gusto \"${saved.displayName}\" actualizado"
                    }
                )
            }.onFailure {
                postMessage("No se pudo guardar el gusto")
            }
        }
    }

    fun toggleFlavorActive(flavor: FlavorItem) {
        viewModelScope.launch {
            runCatching {
                repository.toggleFlavorActive(flavor)
            }.onFailure {
                postMessage("No se pudo cambiar el estado del gusto")
            }
        }
    }

    fun deleteFlavor(flavor: FlavorItem) {
        viewModelScope.launch {
            runCatching {
                repository.deleteFlavor(flavor.id)
            }.onSuccess {
                if (flavorFilterIdFlow.value == flavor.id) {
                    flavorFilterIdFlow.value = null
                }
                postMessage("Gusto \"${flavor.displayName}\" eliminado")
            }.onFailure {
                postMessage("No se pudo eliminar el gusto")
            }
        }
    }

    fun setSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun setStatusFilter(filter: OrderStatusFilter) {
        statusFilterFlow.value = filter
    }

    fun toggleDeliveryFilter(target: DeliveryFilter) {
        deliveryFilterFlow.value = if (deliveryFilterFlow.value == target) {
            DeliveryFilter.ALL
        } else {
            target
        }
    }

    fun toggleFlavorFilter(flavorId: String) {
        flavorFilterIdFlow.value = if (flavorFilterIdFlow.value == flavorId) null else flavorId
    }

    fun saveOrder(
        existingOrder: Order?,
        clientName: String,
        clientPhone: String?,
        flavors: Map<String, Int>,
        isPaid: Boolean,
        paymentMethod: PaymentMethod?,
        paymentDate: String?,
        isDelivered: Boolean,
        deliveredAt: String?,
        notes: String?
    ) {
        if (isSavingOrderFlow.value) return
        isSavingOrderFlow.value = true
        viewModelScope.launch {
            try {
                runCatching {
                    repository.saveOrder(
                        existingId = existingOrder?.id,
                        existingCreatedAt = existingOrder?.createdAt,
                        existingUnitPrice = existingOrder?.unitPrice,
                        clientName = clientName,
                        clientPhone = clientPhone,
                        flavors = flavors,
                        isPaid = isPaid,
                        paymentMethod = paymentMethod,
                        paymentDate = paymentDate,
                        isDelivered = isDelivered,
                        deliveredAt = deliveredAt,
                        notes = notes
                    )
                }.onSuccess { saved ->
                    showOrderFormFlow.value = false
                    editingOrderIdFlow.value = null
                    postMessage(
                        if (existingOrder == null) {
                            "Pedido ${saved.id} creado (${Formatters.formatCurrency(saved.totalPrice)})"
                        } else {
                            "Pedido ${saved.id} actualizado"
                        }
                    )
                }.onFailure {
                    postMessage("No se pudo guardar el pedido. Intentá nuevamente.")
                }
            } finally {
                isSavingOrderFlow.value = false
            }
        }
    }

    fun markPaid(order: Order, method: PaymentMethod, date: String = Formatters.todayIsoDate()) {
        viewModelScope.launch {
            runCatching {
                repository.markOrderPaid(order, method, date)
            }.onSuccess {
                postMessage("${order.id} marcado como PAGADO (${method.label})")
            }.onFailure {
                postMessage("No se pudo actualizar el pago")
            }
        }
    }

    fun markPending(order: Order) {
        viewModelScope.launch {
            runCatching {
                repository.markOrderPending(order)
            }.onSuccess {
                postMessage("${order.id} marcado como PENDIENTE")
            }.onFailure {
                postMessage("No se pudo actualizar el estado")
            }
        }
    }

    fun toggleDelivered(order: Order) {
        viewModelScope.launch {
            runCatching {
                repository.toggleDelivered(order)
            }.onSuccess {
                postMessage(
                    if (!order.isDelivered) {
                        "${order.id} marcado como ENTREGADO"
                    } else {
                        "${order.id} marcado como SIN ENTREGAR"
                    }
                )
            }.onFailure {
                postMessage("No se pudo actualizar la entrega")
            }
        }
    }

    fun deleteOrder(order: Order) {
        viewModelScope.launch {
            runCatching {
                repository.deleteOrder(order.id)
            }.onSuccess {
                postMessage("Pedido ${order.id} eliminado")
            }.onFailure {
                postMessage("No se pudo eliminar el pedido")
            }
        }
    }

    fun exportJsonToUri(context: Context, uri: Uri, onFinished: () -> Unit = {}) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            runCatching {
                val snapshot = repository.getOrdersSnapshot()
                val flavors = repository.getFlavorsSnapshot()
                val jsonText = BackupSerializer.encodeBackup(snapshot, flavors)
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(jsonText.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: error("No se pudo abrir el archivo de destino")
                }
            }.onSuccess {
                postMessage("Respaldo JSON guardado correctamente")
            }.onFailure {
                postMessage("No se pudo guardar el respaldo JSON")
            }
            onFinished()
        }
    }

    fun readJsonImportFromUri(
        context: Context,
        uri: Uri,
        onFinished: () -> Unit = {}
    ) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                        if (afd.length > BackupSerializer.MAX_BACKUP_BYTES) {
                            error("El respaldo supera el tamaño máximo de 5 MB")
                        }
                    }
                    val raw = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                        val buffer = ByteArray(8192)
                        val out = java.io.ByteArrayOutputStream()
                        var totalRead = 0
                        while (true) {
                            val read = stream.read(buffer)
                            if (read <= 0) break
                            totalRead += read
                            if (totalRead > BackupSerializer.MAX_BACKUP_BYTES) {
                                error("El respaldo supera el tamaño máximo de 5 MB")
                            }
                            out.write(buffer, 0, read)
                        }
                        out.toString(Charsets.UTF_8.name())
                    } ?: error("Archivo vacío")
                    BackupSerializer.decodeBackup(raw).getOrThrow()
                }
            }.onSuccess { parsed ->
                if (parsed.orders.isEmpty()) {
                    postMessage("El respaldo no contiene pedidos válidos")
                } else {
                    pendingBackupFlow.value = parsed
                }
            }.onFailure { err ->
                postMessage(err.message ?: "Archivo JSON inválido o incompatible")
            }
            onFinished()
        }
    }

    fun dismissPendingBackupImport() {
        pendingBackupFlow.value = null
    }

    fun applyJsonImport(decoded: DecodedBackup, replaceExisting: Boolean) {
        pendingBackupFlow.value = null
        viewModelScope.launch {
            runCatching {
                repository.importOrders(decoded.orders, decoded.flavors, replaceExisting)
            }.onSuccess {
                postMessage(
                    if (replaceExisting) {
                        "Respaldo restaurado (${decoded.orders.size} pedidos)"
                    } else {
                        "Se importaron ${decoded.orders.size} pedidos"
                    }
                )
            }.onFailure {
                postMessage("No se pudo importar el respaldo")
            }
        }
    }

    fun exportExcelToUri(context: Context, uri: Uri, onFinished: () -> Unit = {}) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            runCatching {
                val snapshot = repository.getOrdersSnapshot()
                val flavors = repository.getFlavorsSnapshot()
                val stats = OrderRepository.calculateStats(snapshot, flavors)
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        ExcelExporter.writeWorkbook(out, snapshot, flavors, stats)
                        out.flush()
                    } ?: error("No se pudo guardar el archivo Excel")
                }
            }.onSuccess {
                postMessage("Planilla Excel (.xlsx) guardada")
            }.onFailure {
                postMessage("No se pudo guardar la planilla Excel")
            }
            onFinished()
        }
    }

    fun generateOrderTicketPdfAsync(context: Context, order: Order, isPrint: Boolean) {
        if (isGeneratingTicketPdfFlow.value) return
        val appContext = context.applicationContext
        isGeneratingTicketPdfFlow.value = true
        viewModelScope.launch {
            try {
                runCatching {
                    val flavors = repository.getFlavorsSnapshot()
                    withContext(Dispatchers.IO) {
                        PdfExporter.generateOrderTicketPdf(appContext, order, flavors)
                    }
                }.onSuccess { file ->
                    ticketPdfActionFlow.value = TicketPdfAction(
                        id = messageIds.incrementAndGet(),
                        file = file,
                        isPrint = isPrint
                    )
                }.onFailure {
                    postMessage(if (isPrint) "No se pudo iniciar la impresión" else "No se pudo generar el PDF")
                }
            } finally {
                isGeneratingTicketPdfFlow.value = false
            }
        }
    }

    fun consumeTicketPdfAction() {
        ticketPdfActionFlow.value = null
    }

    fun generateReportPdfAsync(
        context: Context,
        onReady: (File) -> Unit,
        onError: (String) -> Unit
    ) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            runCatching {
                val snapshot = repository.getOrdersSnapshot()
                val flavors = repository.getFlavorsSnapshot()
                val stats = OrderRepository.calculateStats(snapshot, flavors)
                withContext(Dispatchers.IO) {
                    PdfExporter.generateReportPdf(appContext, snapshot, flavors, stats)
                }
            }.onSuccess { file ->
                onReady(file)
            }.onFailure {
                onError("Error al generar el reporte PDF")
            }
        }
    }

    fun generateTempExcelAsync(
        context: Context,
        onReady: (File) -> Unit,
        onError: (String) -> Unit
    ) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            runCatching {
                val snapshot = repository.getOrdersSnapshot()
                val flavors = repository.getFlavorsSnapshot()
                val stats = OrderRepository.calculateStats(snapshot, flavors)
                withContext(Dispatchers.IO) {
                    ExcelExporter.generateTempWorkbook(appContext, snapshot, flavors, stats)
                }
            }.onSuccess { file ->
                onReady(file)
            }.onFailure {
                onError("Error al generar la planilla Excel")
            }
        }
    }

    fun showMessage(message: String) {
        postMessage(message)
    }

    fun consumeSnackbar() {
        snackbarFlow.value = null
    }

    private data class BaseDataBundle(
        val isReady: Boolean,
        val unitPrice: Int,
        val flavors: List<FlavorItem>
    )

    private data class FilterBundle(
        val searchQuery: String,
        val statusFilter: OrderStatusFilter,
        val deliveryFilter: DeliveryFilter,
        val flavorFilterId: String?
    )

    private data class ModalStateBundle(
        val showOrderForm: Boolean,
        val editingOrderId: String?,
        val isSavingOrder: Boolean,
        val isGeneratingTicketPdf: Boolean,
        val ticketPdfAction: TicketPdfAction?
    )

    private data class MetaBundle(
        val snackbarEvent: UiMessage?,
        val pendingBackup: DecodedBackup?,
        val modal: ModalStateBundle
    )

    companion object {
        fun provideFactory(context: Context): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val db = StockolmoDatabase.getInstance(context.applicationContext)
                    val prefs = AppPreferences(context.applicationContext)
                    val repo = OrderRepository(db.orderDao(), db.flavorDao(), prefs)
                    return OrdersViewModel(repo) as T
                }
            }
        }
    }
}
