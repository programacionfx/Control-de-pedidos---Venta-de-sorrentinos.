package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.FlavorItem
import com.example.domain.model.Formatters
import com.example.domain.model.MAX_TRAYS_PER_FLAVOR
import com.example.domain.model.MAX_TRAYS_PER_ORDER
import com.example.domain.model.Order
import com.example.domain.model.OrderValidators
import com.example.domain.model.PaymentMethod
import com.example.ui.components.GoldenPrimaryButton
import com.example.ui.components.OrderIdChip
import com.example.ui.components.SorrentinosLogo
import com.example.ui.theme.Blue600
import com.example.ui.theme.Blue900
import com.example.ui.theme.BlueBorder
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.CardWhite
import com.example.ui.theme.DangerBg
import com.example.ui.theme.DangerBorder
import com.example.ui.theme.DangerText
import com.example.ui.theme.DeliveredBg
import com.example.ui.theme.DeliveredBorder
import com.example.ui.theme.DeliveredText
import com.example.ui.theme.InputBackground
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyBrand
import com.example.ui.theme.NavyHeaderStart
import com.example.ui.theme.PaidAccent
import com.example.ui.theme.PaidBg
import com.example.ui.theme.PaidText
import com.example.ui.theme.PendingBg
import com.example.ui.theme.PendingText
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.Yellow400
import com.example.ui.theme.YellowSoftBg

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OrderFormSheet(
    editingOrder: Order?,
    configuredUnitPrice: Int,
    flavorsCatalog: List<FlavorItem>,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        clientName: String,
        clientPhone: String?,
        flavors: Map<String, Int>,
        isPaid: Boolean,
        paymentMethod: PaymentMethod?,
        paymentDate: String?,
        isDelivered: Boolean,
        deliveredAt: String?,
        notes: String?
    ) -> Unit
) {
    BackHandler { onDismiss() }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val unitPrice = editingOrder?.unitPrice ?: configuredUnitPrice

    val displayFlavors = remember(flavorsCatalog, editingOrder) {
        val existingMap = editingOrder?.flavors ?: emptyMap()
        val list = flavorsCatalog.filter {
            (!it.isArchived && it.isActive) || (existingMap[it.id] ?: 0) > 0
        }.toMutableList()
        val knownIds = list.map { it.id }.toSet()
        existingMap.keys.filterNot { knownIds.contains(it) }.forEach { extraId ->
            list.add(
                FlavorItem(
                    id = extraId,
                    displayName = extraId,
                    emoji = "🥟",
                    tagline = "Variedad registrada",
                    colorHex = 0xFF1E3A8AL,
                    isActive = false
                )
            )
        }
        list
    }

    val formKey = editingOrder?.id ?: "new"
    var clientName by rememberSaveable(formKey) { mutableStateOf(editingOrder?.clientName ?: "") }
    var clientPhone by rememberSaveable(formKey) { mutableStateOf(editingOrder?.clientPhone ?: "") }
    var flavorCounts by rememberSaveable(formKey) { mutableStateOf(editingOrder?.flavors ?: emptyMap()) }
    var isPaid by rememberSaveable(formKey) { mutableStateOf(editingOrder?.isPaid ?: false) }
    var paymentMethodName by rememberSaveable(formKey) {
        mutableStateOf((PaymentMethod.fromLabel(editingOrder?.paymentMethod) ?: PaymentMethod.EFECTIVO).name)
    }
    val paymentMethod = remember(paymentMethodName) {
        PaymentMethod.entries.firstOrNull { it.name == paymentMethodName } ?: PaymentMethod.EFECTIVO
    }
    var paymentDate by rememberSaveable(formKey) {
        mutableStateOf(editingOrder?.paymentDate ?: Formatters.todayIsoDate())
    }
    var isDelivered by rememberSaveable(formKey) { mutableStateOf(editingOrder?.isDelivered ?: false) }
    var notes by rememberSaveable(formKey) { mutableStateOf(editingOrder?.notes ?: "") }
    var validationError by remember(formKey) { mutableStateOf<String?>(null) }
    var showDatePicker by rememberSaveable(formKey) { mutableStateOf(false) }

    val totalUnits = flavorCounts.values.sumOf { it.toLong() }
        .coerceIn(0L, MAX_TRAYS_PER_ORDER.toLong())
        .toInt()
    val totalPrice = OrderValidators.safeMultiply(totalUnits, unitPrice)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardWhite,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Branded Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(NavyHeaderStart)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        SorrentinosLogo(size = 44.dp, cornerRadius = 10.dp)
                        Column {
                            Text(
                                text = if (editingOrder == null) "NUEVO PEDIDO" else "MODIFICAR PEDIDO",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Sorrentinos Artesanales",
                                    style = MaterialTheme.typography.bodySmall.copy(color = Yellow400)
                                )
                                if (editingOrder != null) {
                                    OrderIdChip(orderId = editingOrder.id)
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Cerrar formulario",
                            tint = Color.White
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Yellow400)
            )

            // Scrollable Content
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Current Price per Tray Banner
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = YellowSoftBg,
                    border = BorderStroke(1.dp, Yellow400),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Precio por bandeja: ${Formatters.formatCurrency(unitPrice)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = PendingText
                        )
                        Text(
                            text = "Editable en Configuración",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }

                // Client Information
                Text(
                    text = "DATOS DEL CLIENTE",
                    style = MaterialTheme.typography.labelMedium,
                    color = Blue900
                )

                OutlinedTextField(
                    value = clientName,
                    onValueChange = {
                        clientName = it.take(100)
                        validationError = null
                    },
                    label = { Text("Nombre y Apellido *") },
                    placeholder = { Text("Ej: María González") },
                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Blue900,
                        unfocusedBorderColor = BlueBorder,
                        focusedContainerColor = InputBackground,
                        unfocusedContainerColor = InputBackground
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("client_name_input")
                )

                OutlinedTextField(
                    value = clientPhone,
                    onValueChange = { clientPhone = it.take(30) },
                    label = { Text("Teléfono / WhatsApp (opcional)") },
                    placeholder = { Text("Ej: 099 123 456") },
                    leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Blue900,
                        unfocusedBorderColor = BlueBorder,
                        focusedContainerColor = InputBackground,
                        unfocusedContainerColor = InputBackground
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("client_phone_input")
                )

                // Flavor Steppers
                Text(
                    text = "SELECCIÓN DE SORRENTINOS",
                    style = MaterialTheme.typography.labelMedium,
                    color = Blue900
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    displayFlavors.forEach { flavor ->
                        val qty = flavorCounts[flavor.id] ?: 0
                        FlavorStepperRow(
                            flavor = flavor,
                            quantity = qty,
                            onDecrement = {
                                if (qty > 0) {
                                    flavorCounts = flavorCounts.toMutableMap().apply {
                                        if (qty - 1 <= 0) remove(flavor.id) else put(flavor.id, qty - 1)
                                    }
                                    validationError = null
                                }
                            },
                            onIncrement = {
                                if (qty < MAX_TRAYS_PER_FLAVOR && totalUnits < MAX_TRAYS_PER_ORDER) {
                                    flavorCounts = flavorCounts.toMutableMap().apply {
                                        put(flavor.id, qty + 1)
                                    }
                                    validationError = null
                                }
                            }
                        )
                    }
                }

                // Live Calculation Box
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = NavyBrand,
                    border = BorderStroke(1.5.dp, Yellow400),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "TOTAL DEL PEDIDO",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFCBD5E1)
                            )
                            Text(
                                text = "$totalUnits ${if (totalUnits == 1) "bandeja" else "bandejas"} × ${Formatters.formatCurrency(unitPrice)}",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                        Text(
                            text = Formatters.formatCurrency(totalPrice),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            color = Yellow400
                        )
                    }
                }

                // Payment Status
                Text(
                    text = "ESTADO DEL PAGO",
                    style = MaterialTheme.typography.labelMedium,
                    color = Blue900
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatusChoiceCard(
                        label = "PENDIENTE",
                        selected = !isPaid,
                        selectedBg = PendingBg,
                        selectedBorder = Yellow400,
                        selectedText = PendingText,
                        onClick = { isPaid = false },
                        modifier = Modifier.weight(1f)
                    )
                    StatusChoiceCard(
                        label = "PAGADO",
                        selected = isPaid,
                        selectedBg = PaidBg,
                        selectedBorder = PaidAccent,
                        selectedText = PaidText,
                        onClick = { isPaid = true },
                        modifier = Modifier.weight(1f)
                    )
                }

                AnimatedVisibility(visible = isPaid) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Medio de Pago",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        val methodOptions = remember(paymentMethod) {
                            listOf(PaymentMethod.EFECTIVO, PaymentMethod.TRANSFERENCIA, paymentMethod).distinct()
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            methodOptions.forEach { method ->
                                val isSelected = paymentMethod == method
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { paymentMethodName = method.name },
                                    label = {
                                        Text(
                                            text = "${method.emoji} ${method.label}",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    leadingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                Icons.Filled.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PaidBg,
                                        selectedLabelColor = PaidText,
                                        selectedLeadingIconColor = PaidText
                                    ),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, BlueBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CalendarToday,
                                contentDescription = null,
                                tint = Blue900,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Fecha de pago: ${Formatters.formatShortDate(paymentDate)} ($paymentDate)",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = NavyBrand
                            )
                        }
                    }
                }

                // Delivery Check
                Surface(
                    onClick = { isDelivered = !isDelivered },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isDelivered) DeliveredBg else InputBackground,
                    border = BorderStroke(1.dp, if (isDelivered) DeliveredBorder else BlueBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocalShipping,
                                contentDescription = null,
                                tint = if (isDelivered) DeliveredText else TextSecondary
                            )
                            Text(
                                text = "Pedido Entregado",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isDelivered) DeliveredText else NavyBrand
                            )
                        }
                        Checkbox(
                            checked = isDelivered,
                            onCheckedChange = { isDelivered = it }
                        )
                    }
                }

                // Notes
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(500) },
                    label = { Text("Observaciones (opcional)") },
                    placeholder = { Text("Ej: Entregar después de las 18 hs / Sin sal") },
                    leadingIcon = { Icon(Icons.Filled.Notes, contentDescription = null) },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Blue900,
                        unfocusedBorderColor = BlueBorder,
                        focusedContainerColor = InputBackground,
                        unfocusedContainerColor = InputBackground
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                AnimatedVisibility(visible = validationError != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = DangerBg,
                        border = BorderStroke(1.dp, DangerBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = validationError ?: "",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = DangerText,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                GoldenPrimaryButton(
                    text = if (editingOrder == null) "Guardar Pedido" else "Guardar Cambios",
                    icon = Icons.Filled.Save,
                    enabled = !isSaving,
                    onClick = {
                        if (isSaving) return@GoldenPrimaryButton
                        when {
                            clientName.isBlank() -> {
                                validationError = "Ingresá el nombre del cliente."
                            }
                            totalUnits < 1 -> {
                                validationError = "Seleccioná al menos 1 bandeja de sorrentinos."
                            }
                            else -> {
                                onSave(
                                    clientName.trim(),
                                    clientPhone.trim().takeIf { it.isNotEmpty() },
                                    flavorCounts,
                                    isPaid,
                                    if (isPaid) paymentMethod else null,
                                    if (isPaid) paymentDate else null,
                                    isDelivered,
                                    if (isDelivered) (editingOrder?.deliveredAt ?: Formatters.todayIsoDate()) else null,
                                    notes.trim().takeIf { it.isNotEmpty() }
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_order_button")
                )

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = remember(paymentDate) {
            Formatters.parseIsoDateToUtcMillis(paymentDate)
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            paymentDate = Formatters.formatUtcMillisToIsoDate(millis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Confirmar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun FlavorStepperRow(
    flavor: FlavorItem,
    quantity: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    val active = quantity > 0
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (active) BlueSoftBg else InputBackground,
        border = BorderStroke(
            width = if (active) 1.5.dp else 1.dp,
            color = if (active) Blue600 else BlueBorder
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .width(5.dp)
                        .height(38.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(flavor.barColor)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.padding(end = 8.dp)) {
                    Text(
                        text = "${flavor.emoji} ${flavor.displayName}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = NavyBrand
                    )
                    if (flavor.tagline.isNotBlank()) {
                        Text(
                            text = flavor.tagline,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = onDecrement,
                    enabled = quantity > 0,
                    shape = CircleShape,
                    color = if (quantity > 0) CardWhite else Color(0xFFE2E8F0),
                    border = BorderStroke(1.dp, if (quantity > 0) BlueBorder else Color.Transparent),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("dec_${flavor.id}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Remove,
                            contentDescription = "Restar ${flavor.displayName}",
                            tint = if (quantity > 0) NavyBrand else TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Text(
                    text = quantity.toString(),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = if (active) Blue900 else TextMuted,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )

                Surface(
                    onClick = onIncrement,
                    shape = CircleShape,
                    color = Blue900,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("inc_${flavor.id}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Sumar ${flavor.displayName}",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusChoiceCard(
    label: String,
    selected: Boolean,
    selectedBg: Color,
    selectedBorder: Color,
    selectedText: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) selectedBg else InputBackground,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) selectedBorder else BlueBorder)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                    color = if (selected) selectedText else TextSecondary
                )
            )
        }
    }
}
