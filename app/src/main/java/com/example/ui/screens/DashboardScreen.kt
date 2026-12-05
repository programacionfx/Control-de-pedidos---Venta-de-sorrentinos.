package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.DeliveryFilter
import com.example.domain.model.FlavorItem
import com.example.domain.model.Formatters
import com.example.domain.model.Order
import com.example.domain.model.OrderStats
import com.example.domain.model.OrderStatusFilter
import com.example.domain.model.OrderValidators
import com.example.domain.model.PaymentMethod
import com.example.export.DecodedBackup
import com.example.ui.components.DeliveredCheckPill
import com.example.ui.components.GoldenPrimaryButton
import com.example.ui.components.OrderIdChip
import com.example.ui.components.OrderStatusPill
import com.example.ui.components.SorrentinosLogo
import com.example.ui.theme.Blue600
import com.example.ui.theme.Blue700
import com.example.ui.theme.Blue900
import com.example.ui.theme.Blue950
import com.example.ui.theme.BlueBorder
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.CardWhite
import com.example.ui.theme.DangerBg
import com.example.ui.theme.DangerBorder
import com.example.ui.theme.DangerButton
import com.example.ui.theme.DangerText
import com.example.ui.theme.DeliveredBg
import com.example.ui.theme.DeliveredText
import com.example.ui.theme.InputBackground
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyBrand
import com.example.ui.theme.NavyHeaderEnd
import com.example.ui.theme.NavyHeaderMid
import com.example.ui.theme.NavyHeaderStart
import com.example.ui.theme.PaidAccent
import com.example.ui.theme.PaidBg
import com.example.ui.theme.PaidBorder
import com.example.ui.theme.PaidCardBg
import com.example.ui.theme.PaidText
import com.example.ui.theme.PendingBorder
import com.example.ui.theme.PendingCardBg
import com.example.ui.theme.PendingText
import com.example.ui.theme.ScreenBackground
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.Yellow300
import com.example.ui.theme.Yellow400
import com.example.ui.viewmodel.OrdersUiState
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    state: OrdersUiState,
    snackbarHostState: SnackbarHostState,
    onSearchQueryChange: (String) -> Unit,
    onStatusFilterChange: (OrderStatusFilter) -> Unit,
    onDeliveryFilterToggle: (DeliveryFilter) -> Unit,
    onFlavorFilterToggle: (String) -> Unit,
    onOpenNewOrderForm: () -> Unit,
    onOpenEditOrderForm: (String) -> Unit,
    onDismissOrderForm: () -> Unit,
    onSaveOrder: (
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
    ) -> Unit,
    onMarkPaid: (Order, PaymentMethod) -> Unit,
    onMarkPending: (Order) -> Unit,
    onToggleDelivered: (Order) -> Unit,
    onDeleteOrder: (Order) -> Unit,
    onUpdateUnitPrice: (Int, Boolean) -> Unit,
    onSaveFlavor: (String?, String, String, String, Long, Boolean) -> Unit,
    onToggleFlavorActive: (FlavorItem) -> Unit,
    onDeleteFlavor: (FlavorItem) -> Unit,
    onExportJsonToUri: (Uri, onFinished: () -> Unit) -> Unit,
    onReadJsonImportFromUri: (Uri, onFinished: () -> Unit) -> Unit,
    onApplyJsonImport: (DecodedBackup, Boolean) -> Unit,
    onDismissPendingBackupImport: () -> Unit,
    onExportExcelToUri: (Uri, onFinished: () -> Unit) -> Unit,
    onGenerateTicketPdf: (Order, Boolean) -> Unit,
    onConsumeTicketPdfAction: () -> Unit,
    onGenerateReportPdf: (onReady: (File) -> Unit, onError: (String) -> Unit) -> Unit,
    onGenerateTempExcel: (onReady: (File) -> Unit, onError: (String) -> Unit) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var ticketOrderId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingOrderId by rememberSaveable { mutableStateOf<String?>(null) }
    var payingOrderId by rememberSaveable { mutableStateOf<String?>(null) }
    var showExportBackup by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    val editingOrder = remember(state.editingOrderId, state.allOrders) {
        state.editingOrderId?.let { id -> state.allOrders.firstOrNull { it.id == id } }
    }
    val ticketOrder = remember(ticketOrderId, state.allOrders) {
        ticketOrderId?.let { id -> state.allOrders.firstOrNull { it.id == id } }
    }
    val deletingOrder = remember(deletingOrderId, state.allOrders) {
        deletingOrderId?.let { id -> state.allOrders.firstOrNull { it.id == id } }
    }
    val payingOrder = remember(payingOrderId, state.allOrders) {
        payingOrderId?.let { id -> state.allOrders.firstOrNull { it.id == id } }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = ScreenBackground,
        contentWindowInsets = WindowInsets.navigationBars,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onOpenNewOrderForm,
                containerColor = Yellow400,
                contentColor = Blue950,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("new_order_fab")
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "NUEVO PEDIDO",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.6.sp
                    )
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Top Institutional Navy Header
            StockolmoHeader(
                unitPrice = state.unitPrice,
                onOpenSettings = { showSettings = true },
                onOpenExportBackup = { showExportBackup = true }
            )

            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                val isWide = maxWidth >= 680.dp

                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 960.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 16.dp,
                        bottom = 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // KPI Dashboard
                    item(key = "kpis") {
                        KpiGridSection(
                            stats = state.stats,
                            unitPrice = state.unitPrice,
                            isWide = isWide
                        )
                    }

                    // Production Breakdown Card
                    item(key = "production") {
                        ProductionSummaryCard(
                            stats = state.stats,
                            flavors = state.flavors,
                            selectedFlavorId = state.flavorFilterId,
                            onFlavorClick = onFlavorFilterToggle
                        )
                    }

                    // Search & Filters
                    item(key = "filters") {
                        val selectedFlavor = state.flavors.firstOrNull { it.id == state.flavorFilterId }
                        val ordersMatchingPayment = remember(state.allOrders, state.statusFilter) {
                            when (state.statusFilter) {
                                OrderStatusFilter.ALL -> state.allOrders
                                OrderStatusFilter.PAID -> state.allOrders.filter { it.isPaid }
                                OrderStatusFilter.PENDING -> state.allOrders.filter { !it.isPaid }
                            }
                        }
                        val deliveredForCurrentPayment = remember(ordersMatchingPayment) {
                            ordersMatchingPayment.count { it.isDelivered }
                        }
                        val notDeliveredForCurrentPayment = ordersMatchingPayment.size - deliveredForCurrentPayment

                        SearchAndFilterSection(
                            searchQuery = state.searchQuery,
                            statusFilter = state.statusFilter,
                            deliveryFilter = state.deliveryFilter,
                            selectedFlavor = selectedFlavor,
                            allCount = state.allOrders.size,
                            paidCount = state.stats.paidOrders,
                            pendingCount = state.stats.pendingOrders,
                            deliveredCount = deliveredForCurrentPayment,
                            notDeliveredCount = notDeliveredForCurrentPayment,
                            onSearchQueryChange = onSearchQueryChange,
                            onStatusFilterChange = onStatusFilterChange,
                            onDeliveryFilterToggle = onDeliveryFilterToggle,
                            onClearFlavorFilter = { state.flavorFilterId?.let(onFlavorFilterToggle) }
                        )
                    }

                    // Orders List or Empty State
                    if (state.filteredOrders.isEmpty()) {
                        item(key = "empty") {
                            EmptyOrdersCard(
                                hasAnyOrders = state.allOrders.isNotEmpty(),
                                onCreateOrder = onOpenNewOrderForm,
                                onResetFilters = {
                                    onSearchQueryChange("")
                                    onStatusFilterChange(OrderStatusFilter.ALL)
                                    if (state.deliveryFilter != DeliveryFilter.ALL) {
                                        onDeliveryFilterToggle(state.deliveryFilter)
                                    }
                                    state.flavorFilterId?.let(onFlavorFilterToggle)
                                }
                            )
                        }
                    } else {
                        items(
                            items = state.filteredOrders,
                            key = { it.id }
                        ) { order ->
                            OrderCard(
                                order = order,
                                flavors = state.flavors,
                                onOpenTicket = { ticketOrderId = order.id },
                                onEdit = { onOpenEditOrderForm(order.id) },
                                onQuickPay = { payingOrderId = order.id },
                                onToggleDelivered = { onToggleDelivered(order) },
                                onDelete = { deletingOrderId = order.id },
                                onDialError = onShowMessage
                            )
                        }
                    }

                    // Footer
                    item(key = "footer") {
                        ClubFooter()
                    }
                }
            }
        }
    }

    // Create / Edit Order Modal Sheet
    if (state.showOrderForm) {
        OrderFormSheet(
            editingOrder = editingOrder,
            configuredUnitPrice = state.unitPrice,
            flavorsCatalog = state.flavors,
            isSaving = state.isSavingOrder,
            onDismiss = onDismissOrderForm,
            onSave = { clientName, clientPhone, flavors, isPaid, paymentMethod, paymentDate, isDelivered, deliveredAt, notes ->
                onSaveOrder(
                    editingOrder,
                    clientName,
                    clientPhone,
                    flavors,
                    isPaid,
                    paymentMethod,
                    paymentDate,
                    isDelivered,
                    deliveredAt,
                    notes
                )
            }
        )
    }

    // Order Ticket Dialog ("Pedido")
    ticketOrder?.let { order ->
        OrderTicketDialog(
            order = order,
            flavors = state.flavors,
            isGeneratingPdf = state.isGeneratingTicketPdf,
            ticketPdfAction = state.ticketPdfAction,
            onGenerateTicketPdf = { isPrint -> onGenerateTicketPdf(order, isPrint) },
            onConsumeTicketPdfAction = onConsumeTicketPdfAction,
            onToggleDelivered = { onToggleDelivered(order) },
            onDismiss = { ticketOrderId = null },
            onError = onShowMessage
        )
    }

    // Payment Status & Method Picker Dialog
    payingOrder?.let { order ->
        PaymentStatusDialog(
            order = order,
            onDismiss = { payingOrderId = null },
            onMarkPaid = { method ->
                onMarkPaid(order, method)
                payingOrderId = null
            },
            onMarkPending = {
                onMarkPending(order)
                payingOrderId = null
            }
        )
    }

    // Delete Confirmation Dialog (Semantic Danger colors)
    deletingOrder?.let { order ->
        AlertDialog(
            onDismissRequest = { deletingOrderId = null },
            containerColor = CardWhite,
            title = {
                Text(
                    text = "Eliminar Pedido ${order.id}",
                    color = DangerText,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DangerBg,
                    border = BorderStroke(1.dp, DangerBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "¿Seguro que querés eliminar el pedido de ${order.clientName} (${order.totalUnits} bandejas • ${Formatters.formatCurrency(order.totalPrice)})? Esta acción no se puede deshacer.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = DangerText,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteOrder(order)
                        deletingOrderId = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DangerButton,
                        contentColor = Color.White
                    )
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingOrderId = null }) {
                    Text("Cancelar", color = NavyBrand)
                }
            }
        )
    }

    // Settings Sheet (Price + Flavors)
    if (showSettings) {
        SettingsSheet(
            currentUnitPrice = state.unitPrice,
            flavors = state.flavors,
            onDismiss = { showSettings = false },
            onUpdateUnitPrice = onUpdateUnitPrice,
            onSaveFlavor = onSaveFlavor,
            onToggleFlavorActive = onToggleFlavorActive,
            onDeleteFlavor = onDeleteFlavor
        )
    }

    // Export & Backup Modal Sheet
    if (showExportBackup) {
        ExportBackupSheet(
            orders = state.allOrders,
            stats = state.stats,
            pendingImportedBackup = state.pendingBackupImport,
            onDismiss = { showExportBackup = false },
            onExportJsonToUri = onExportJsonToUri,
            onReadJsonImportFromUri = onReadJsonImportFromUri,
            onApplyJsonImport = onApplyJsonImport,
            onDismissPendingImport = onDismissPendingBackupImport,
            onExportExcelToUri = onExportExcelToUri,
            onGenerateReportPdf = onGenerateReportPdf,
            onGenerateTempExcel = onGenerateTempExcel,
            onShowMessage = onShowMessage
        )
    }
}

@Composable
private fun StockolmoHeader(
    unitPrice: Int,
    onOpenSettings: () -> Unit,
    onOpenExportBackup: () -> Unit
) {
    val gradient = Brush.horizontalGradient(
        colors = listOf(NavyHeaderStart, NavyHeaderMid, NavyHeaderEnd)
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(gradient)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                SorrentinosLogo(size = 46.dp, cornerRadius = 12.dp)
                Column {
                    Text(
                        text = "Control de pedidos",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Pastas y Sorrentinos • ${Formatters.formatCurrency(unitPrice)}/bandeja",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = Yellow400,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Configuración",
                        tint = Color.White
                    )
                }
                IconButton(
                    onClick = onOpenExportBackup,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("export_backup_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.FileDownload,
                        contentDescription = "Exportar y respaldos",
                        tint = Yellow400
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(Brush.horizontalGradient(listOf(Yellow400, Yellow300, Yellow400)))
        )
    }
}

@Composable
private fun KpiGridSection(stats: OrderStats, unitPrice: Int, isWide: Boolean) {
    if (isWide) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KpiCard(
                label = "PEDIDOS",
                value = stats.totalOrders.toString(),
                subtitle = "${stats.totalTrays} bandejas • ${stats.deliveredOrders} ent.",
                bgColor = CardWhite,
                borderColor = BlueBorder,
                valueColor = NavyBrand,
                modifier = Modifier.weight(1f)
            )
            KpiCard(
                label = "RECAUDADO",
                value = Formatters.formatCurrency(stats.paidAmount),
                subtitle = "${stats.paidOrders} pagados",
                bgColor = PaidCardBg,
                borderColor = PaidBorder,
                valueColor = PaidText,
                modifier = Modifier.weight(1f)
            )
            KpiCard(
                label = "PENDIENTE",
                value = Formatters.formatCurrency(stats.pendingAmount),
                subtitle = "${stats.pendingOrders} por cobrar",
                bgColor = PendingCardBg,
                borderColor = PendingBorder,
                valueColor = PendingText,
                modifier = Modifier.weight(1f)
            )
            KpiCard(
                label = "TOTAL CAMPAÑA",
                value = Formatters.formatCurrency(stats.totalAmount),
                subtitle = "Base ${Formatters.formatCurrency(unitPrice)} c/u",
                bgColor = BlueSoftBg,
                borderColor = BlueBorder,
                valueColor = Blue900,
                modifier = Modifier.weight(1f)
            )
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiCard(
                    label = "PEDIDOS",
                    value = stats.totalOrders.toString(),
                    subtitle = "${stats.totalTrays} bandejas • ${stats.deliveredOrders} ent.",
                    bgColor = CardWhite,
                    borderColor = BlueBorder,
                    valueColor = NavyBrand,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    label = "TOTAL CAMPAÑA",
                    value = Formatters.formatCurrency(stats.totalAmount),
                    subtitle = "Base ${Formatters.formatCurrency(unitPrice)} c/u",
                    bgColor = BlueSoftBg,
                    borderColor = BlueBorder,
                    valueColor = Blue900,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiCard(
                    label = "RECAUDADO",
                    value = Formatters.formatCurrency(stats.paidAmount),
                    subtitle = "${stats.paidOrders} pagados",
                    bgColor = PaidCardBg,
                    borderColor = PaidBorder,
                    valueColor = PaidText,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    label = "PENDIENTE",
                    value = Formatters.formatCurrency(stats.pendingAmount),
                    subtitle = "${stats.pendingOrders} por cobrar",
                    bgColor = PendingCardBg,
                    borderColor = PendingBorder,
                    valueColor = PendingText,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: String,
    subtitle: String,
    bgColor: Color,
    borderColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    color = valueColor
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductionSummaryCard(
    stats: OrderStats,
    flavors: List<FlavorItem>,
    selectedFlavorId: String?,
    onFlavorClick: (String) -> Unit
) {
    val visibleFlavors = remember(flavors, stats.traysByFlavor) {
        flavors.filter { (!it.isArchived && it.isActive) || (stats.traysByFlavor[it.id] ?: 0) > 0 }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, BlueBorder),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PRODUCCIÓN POR VARIEDAD",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = Blue900
                )
                Text(
                    text = "${stats.totalTrays} bandejas",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }

            visibleFlavors.forEach { flavor ->
                val count = stats.traysByFlavor[flavor.id] ?: 0
                val fraction = if (stats.totalTrays > 0) count.toFloat() / stats.totalTrays else 0f
                val pct = (fraction * 100).toInt()
                val isSelected = selectedFlavorId == flavor.id

                Surface(
                    onClick = { onFlavorClick(flavor.id) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) BlueSoftBg else Color.Transparent,
                    border = if (isSelected) BorderStroke(1.dp, Blue600) else null
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${flavor.emoji} ${flavor.displayName}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = NavyBrand
                            )
                            Text(
                                text = "$count band. ($pct%)",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextSecondary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { fraction },
                            color = flavor.barColor,
                            trackColor = BlueSoftBg,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                        )
                    }
                }
            }

            if (stats.paidOrders > 0) {
                HorizontalDivider(color = BlueBorder)
                Text(
                    text = "RECAUDACIÓN POR MEDIO DE PAGO",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaymentMethod.entries.forEach { method ->
                        val amount = stats.amountByPaymentMethod[method] ?: 0L
                        val count = stats.countByPaymentMethod[method] ?: 0
                        if (count > 0) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = InputBackground,
                                border = BorderStroke(1.dp, BlueBorder)
                            ) {
                                Text(
                                    text = "${method.emoji} ${method.label}: ${Formatters.formatCurrency(amount)} ($count)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NavyBrand,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchAndFilterSection(
    searchQuery: String,
    statusFilter: OrderStatusFilter,
    deliveryFilter: DeliveryFilter,
    selectedFlavor: FlavorItem?,
    allCount: Int,
    paidCount: Int,
    pendingCount: Int,
    deliveredCount: Int,
    notDeliveredCount: Int,
    onSearchQueryChange: (String) -> Unit,
    onStatusFilterChange: (OrderStatusFilter) -> Unit,
    onDeliveryFilterToggle: (DeliveryFilter) -> Unit,
    onClearFlavorFilter: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Buscar por cliente, ORD-001, teléfono o nota...") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = Blue900
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Filled.Clear,
                            contentDescription = "Limpiar búsqueda"
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CardWhite,
                unfocusedContainerColor = CardWhite,
                focusedBorderColor = Blue900,
                unfocusedBorderColor = BlueBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search_orders_input")
        )

        // Payment Status Filter Chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OrderStatusFilter.entries.forEach { filter ->
                val count = when (filter) {
                    OrderStatusFilter.ALL -> allCount
                    OrderStatusFilter.PAID -> paidCount
                    OrderStatusFilter.PENDING -> pendingCount
                }
                val selected = statusFilter == filter
                FilterChip(
                    selected = selected,
                    onClick = { onStatusFilterChange(filter) },
                    label = {
                        Text(
                            text = "${filter.label} ($count)",
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Blue900,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("filter_${filter.name.lowercase()}")
                )
            }
        }

        // Delivery Status Filter Chips (combinable with payment status) + optional flavor chip
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val isDeliveredSelected = deliveryFilter == DeliveryFilter.DELIVERED
            FilterChip(
                selected = isDeliveredSelected,
                onClick = { onDeliveryFilterToggle(DeliveryFilter.DELIVERED) },
                leadingIcon = {
                    Icon(
                        imageVector = if (isDeliveredSelected) Icons.Filled.CheckCircle else Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = {
                    Text(
                        text = "${DeliveryFilter.DELIVERED.label} ($deliveredCount)",
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = DeliveredBg,
                    selectedLabelColor = DeliveredText,
                    selectedLeadingIconColor = DeliveredText
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("filter_delivered")
            )

            val isNotDeliveredSelected = deliveryFilter == DeliveryFilter.NOT_DELIVERED
            FilterChip(
                selected = isNotDeliveredSelected,
                onClick = { onDeliveryFilterToggle(DeliveryFilter.NOT_DELIVERED) },
                label = {
                    Text(
                        text = "${DeliveryFilter.NOT_DELIVERED.label} ($notDeliveredCount)",
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = PendingCardBg,
                    selectedLabelColor = PendingText
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("filter_not_delivered")
            )

            if (selectedFlavor != null) {
                FilterChip(
                    selected = true,
                    onClick = onClearFlavorFilter,
                    label = {
                        Text("${selectedFlavor.emoji} ${selectedFlavor.displayName} ✕")
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Yellow400,
                        selectedLabelColor = Blue950
                    ),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderCard(
    order: Order,
    flavors: List<FlavorItem>,
    onOpenTicket: () -> Unit,
    onEdit: () -> Unit,
    onQuickPay: () -> Unit,
    onToggleDelivered: () -> Unit,
    onDelete: () -> Unit,
    onDialError: (String) -> Unit
) {
    val context = LocalContext.current
    val flavorLookup = remember(flavors) { flavors.associateBy { it.id } }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, BlueBorder),
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("order_card_${order.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Row: ID + Date + Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OrderIdChip(orderId = order.id)
                    Text(
                        text = Formatters.formatShortDate(order.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }

                OrderStatusPill(
                    isPaid = order.isPaid,
                    onClick = onQuickPay
                )
            }

            // Client Name & Total
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = order.clientName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp
                        ),
                        color = NavyBrand
                    )
                    if (!order.clientPhone.isNullOrBlank()) {
                        val sanitizedPhone = remember(order.clientPhone) {
                            OrderValidators.sanitizePhoneForDial(order.clientPhone)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(enabled = sanitizedPhone.isNotEmpty()) {
                                    runCatching {
                                        val intent = Intent(
                                            Intent.ACTION_DIAL,
                                            Uri.fromParts("tel", sanitizedPhone, null)
                                        )
                                        context.startActivity(intent)
                                    }.onFailure {
                                        onDialError("No hay aplicación de teléfono disponible")
                                    }
                                }
                                .padding(vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Phone,
                                contentDescription = "Llamar",
                                tint = Blue700,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = order.clientPhone,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = Blue700,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = Formatters.formatCurrency(order.totalPrice),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = Blue900
                    )
                    Text(
                        text = "${order.totalUnits} ${if (order.totalUnits == 1) "bandeja" else "bandejas"}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = TextSecondary
                    )
                }
            }

            // Flavor Chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                order.flavors.forEach { (flavorId, qty) ->
                    if (qty > 0) {
                        val flavor = flavorLookup[flavorId]
                        val label = flavor?.let { "${it.emoji} ${it.displayName}" } ?: "🥟 $flavorId"
                        val dotColor = flavor?.barColor ?: Blue900
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = InputBackground,
                            border = BorderStroke(1.dp, BlueBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(dotColor)
                                )
                                Text(
                                    text = "$label: ×$qty",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NavyBrand
                                )
                            }
                        }
                    }
                }
            }

            // Payment summary line if paid
            if (order.isPaid) {
                val method = PaymentMethod.fromLabel(order.paymentMethod)
                Text(
                    text = "${method?.emoji ?: "💵"} Pagado vía ${order.paymentMethod ?: "Efectivo"} • ${Formatters.formatShortDate(order.paymentDate)}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = PaidText,
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!order.notes.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = BlueSoftBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "📝 ${order.notes}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            HorizontalDivider(color = BlueBorder)

            // Actions Row 1: Payment Status (Pendiente / Pagado) + Entregado toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onQuickPay,
                    shape = RoundedCornerShape(12.dp),
                    color = if (order.isPaid) PaidCardBg else PendingCardBg,
                    border = BorderStroke(1.dp, if (order.isPaid) PaidBorder else PendingBorder),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("payment_status_button_${order.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (order.isPaid) Icons.Filled.CheckCircle else Icons.Filled.Payments,
                            contentDescription = null,
                            tint = if (order.isPaid) PaidText else PendingText,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (order.isPaid) "Pagado" else "Pendiente",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (order.isPaid) PaidText else PendingText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                DeliveredCheckPill(
                    isDelivered = order.isDelivered,
                    onToggle = onToggleDelivered,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("delivered_check_${order.id}")
                )
            }

            // Actions Row 2: Pedido, Editar, Borrar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onOpenTicket,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BlueBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ReceiptLong,
                        contentDescription = null,
                        tint = Blue900,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Pedido",
                        style = MaterialTheme.typography.labelMedium,
                        color = Blue900,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BlueBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        tint = Blue900,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Editar",
                        style = MaterialTheme.typography.labelMedium,
                        color = Blue900,
                        maxLines = 1
                    )
                }

                Surface(
                    onClick = onDelete,
                    shape = RoundedCornerShape(12.dp),
                    color = DangerBg,
                    border = BorderStroke(1.dp, DangerBorder),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Eliminar pedido ${order.id}",
                            tint = DangerButton,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyOrdersCard(
    hasAnyOrders: Boolean,
    onCreateOrder: () -> Unit,
    onResetFilters: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, BlueBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = BlueSoftBg,
                modifier = Modifier.size(68.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Inventory2,
                        contentDescription = null,
                        tint = Blue900,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            Text(
                text = if (hasAnyOrders) "No hay pedidos con ese filtro" else "Todavía no hay pedidos cargados",
                style = MaterialTheme.typography.titleMedium,
                color = NavyBrand,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (hasAnyOrders) {
                    "Probá limpiar la búsqueda o cambiar los filtros de estado y variedad."
                } else {
                    "Creá el primer pedido de sorrentinos artesanales o importá un respaldo JSON desde el menú superior."
                },
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            if (hasAnyOrders) {
                OutlinedButton(
                    onClick = onResetFilters,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Limpiar filtros")
                }
            } else {
                GoldenPrimaryButton(
                    text = "Crear Primer Pedido",
                    icon = Icons.Filled.Add,
                    onClick = onCreateOrder
                )
            }
        }
    }
}

@Composable
private fun PaymentStatusDialog(
    order: Order,
    onDismiss: () -> Unit,
    onMarkPaid: (PaymentMethod) -> Unit,
    onMarkPending: () -> Unit
) {
    val initialMethod = when (PaymentMethod.fromLabel(order.paymentMethod)) {
        PaymentMethod.TRANSFERENCIA -> PaymentMethod.TRANSFERENCIA
        else -> PaymentMethod.EFECTIVO
    }
    var markAsPaid by rememberSaveable(order.id) { mutableStateOf(order.isPaid) }
    var selectedMethodName by rememberSaveable(order.id) { mutableStateOf(initialMethod.name) }
    val selectedMethod = remember(selectedMethodName) {
        PaymentMethod.entries.firstOrNull { it.name == selectedMethodName } ?: PaymentMethod.EFECTIVO
    }
    val paymentOptions = listOf(PaymentMethod.EFECTIVO, PaymentMethod.TRANSFERENCIA)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardWhite,
        title = {
            Text(
                text = "Estado del Pago • ${order.id}",
                fontWeight = FontWeight.ExtraBold,
                color = NavyBrand
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${order.clientName} — ${Formatters.formatCurrency(order.totalPrice)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = Blue900
                )

                Text(
                    text = "Seleccioná el estado del pedido:",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = { markAsPaid = false },
                        shape = RoundedCornerShape(12.dp),
                        color = if (!markAsPaid) PendingCardBg else InputBackground,
                        border = BorderStroke(
                            width = if (!markAsPaid) 1.5.dp else 1.dp,
                            color = if (!markAsPaid) PendingBorder else BlueBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "Pendiente",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (!markAsPaid) FontWeight.ExtraBold else FontWeight.SemiBold
                                ),
                                color = if (!markAsPaid) PendingText else TextSecondary
                            )
                        }
                    }

                    Surface(
                        onClick = { markAsPaid = true },
                        shape = RoundedCornerShape(12.dp),
                        color = if (markAsPaid) PaidCardBg else InputBackground,
                        border = BorderStroke(
                            width = if (markAsPaid) 1.5.dp else 1.dp,
                            color = if (markAsPaid) PaidAccent else BlueBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "Pagado",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (markAsPaid) FontWeight.ExtraBold else FontWeight.SemiBold
                                ),
                                color = if (markAsPaid) PaidText else TextSecondary
                            )
                        }
                    }
                }

                if (markAsPaid) {
                    Text(
                        text = "Medio de pago:",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    paymentOptions.forEach { method ->
                        val isSelected = selectedMethod == method
                        Surface(
                            onClick = { selectedMethodName = method.name },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) PaidBg else InputBackground,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) PaidAccent else BlueBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${method.emoji} ${method.label}",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) PaidText else NavyBrand
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = PaidAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (markAsPaid) onMarkPaid(selectedMethod) else onMarkPending()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (markAsPaid) PaidAccent else Blue900,
                    contentColor = Color.White
                )
            ) {
                Text(if (markAsPaid) "Guardar Pagado" else "Guardar Pendiente")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = NavyBrand)
            }
        }
    )
}

@Composable
private fun ClubFooter() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SorrentinosLogo(size = 34.dp, borderWidth = 1.dp, cornerRadius = 8.dp)
        Text(
            text = "Control de pedidos",
            style = MaterialTheme.typography.labelMedium,
            color = NavyBrand
        )
        Text(
            text = "Pastas y Sorrentinos Artesanales",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
            textAlign = TextAlign.Center
        )
    }
}
