package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.FlavorItem
import com.example.domain.model.Formatters
import com.example.domain.model.MAX_UNIT_PRICE
import com.example.ui.components.GoldenPrimaryButton
import com.example.ui.components.SorrentinosLogo
import com.example.ui.theme.Blue900
import com.example.ui.theme.BlueBorder
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.CardWhite
import com.example.ui.theme.DangerBg
import com.example.ui.theme.DangerBorder
import com.example.ui.theme.DangerButton
import com.example.ui.theme.DangerText
import com.example.ui.theme.InputBackground
import com.example.ui.theme.NavyBrand
import com.example.ui.theme.NavyHeaderStart
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.Yellow400

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    currentUnitPrice: Int,
    flavors: List<FlavorItem>,
    onDismiss: () -> Unit,
    onUpdateUnitPrice: (newPrice: Int, applyToPending: Boolean) -> Unit,
    onSaveFlavor: (
        existingId: String?,
        displayName: String,
        emoji: String,
        tagline: String,
        colorHex: Long,
        isActive: Boolean
    ) -> Unit,
    onToggleFlavorActive: (FlavorItem) -> Unit,
    onDeleteFlavor: (FlavorItem) -> Unit
) {
    BackHandler { onDismiss() }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var priceText by rememberSaveable(currentUnitPrice) { mutableStateOf(currentUnitPrice.toString()) }
    var applyToPending by rememberSaveable { mutableStateOf(false) }

    val visibleFlavors = remember(flavors) { flavors.filter { !it.isArchived } }
    var editingFlavorId by rememberSaveable { mutableStateOf<String?>(null) }
    var showFlavorEditor by rememberSaveable { mutableStateOf(false) }
    var deletingFlavorId by rememberSaveable { mutableStateOf<String?>(null) }
    val editingFlavor = remember(editingFlavorId, visibleFlavors) {
        editingFlavorId?.let { id -> visibleFlavors.firstOrNull { it.id == id } }
    }
    val deletingFlavor = remember(deletingFlavorId, visibleFlavors) {
        deletingFlavorId?.let { id -> visibleFlavors.firstOrNull { it.id == id } }
    }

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
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SorrentinosLogo(size = 42.dp, cornerRadius = 10.dp)
                        Column {
                            Text(
                                text = "CONFIGURACIÓN",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            )
                            Text(
                                text = "Precio por bandeja y catálogo de gustos",
                                style = MaterialTheme.typography.bodySmall.copy(color = Yellow400)
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Cerrar configuración",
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

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Precio por Bandeja Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = BlueSoftBg,
                    border = BorderStroke(1.dp, BlueBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AttachMoney,
                                contentDescription = null,
                                tint = Blue900
                            )
                            Text(
                                text = "PRECIO POR BANDEJA",
                                style = MaterialTheme.typography.labelLarge,
                                color = Blue900
                            )
                        }

                        Text(
                            text = "Este precio se aplicará automáticamente al crear nuevos pedidos. Actual: ${Formatters.formatCurrency(currentUnitPrice)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )

                        OutlinedTextField(
                            value = priceText,
                            onValueChange = { input ->
                                priceText = input.filter { it.isDigit() }.take(6)
                            },
                            label = { Text("Precio unitario ($)") },
                            prefix = { Text("$") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = CardWhite,
                                unfocusedContainerColor = CardWhite,
                                focusedBorderColor = Blue900,
                                unfocusedBorderColor = BlueBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_price_input")
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { applyToPending = !applyToPending }
                                .padding(vertical = 2.dp)
                        ) {
                            Checkbox(
                                checked = applyToPending,
                                onCheckedChange = { applyToPending = it }
                            )
                            Text(
                                text = "Actualizar también los pedidos pendientes de pago",
                                style = MaterialTheme.typography.bodySmall,
                                color = NavyBrand
                            )
                        }

                        val parsedPrice = priceText.toIntOrNull() ?: 0
                        GoldenPrimaryButton(
                            text = "Guardar Precio",
                            enabled = parsedPrice in 1..MAX_UNIT_PRICE,
                            onClick = {
                                if (parsedPrice in 1..MAX_UNIT_PRICE) {
                                    onUpdateUnitPrice(parsedPrice, applyToPending)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("save_price_button")
                        )
                    }
                }

                // Flavors Management Header
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestaurantMenu,
                            contentDescription = null,
                            tint = Blue900,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "GUSTOS DE SORRENTINOS",
                            style = MaterialTheme.typography.labelLarge,
                            color = Blue900,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val isCompact = maxWidth < 480.dp
                        Button(
                            onClick = {
                                editingFlavorId = null
                                showFlavorEditor = true
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Blue900,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = (if (isCompact) {
                                Modifier.fillMaxWidth()
                            } else {
                                Modifier.widthIn(min = 200.dp, max = 320.dp)
                            })
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("add_flavor_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Agregar Gusto",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Flavors List
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    visibleFlavors.forEach { flavor ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (flavor.isActive) InputBackground else Color(0xFFF1F5F9),
                            border = BorderStroke(1.dp, BlueBorder),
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
                                            .height(36.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(flavor.barColor)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "${flavor.emoji} ${flavor.displayName}",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (flavor.isActive) NavyBrand else TextMuted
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

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(
                                        checked = flavor.isActive,
                                        onCheckedChange = { onToggleFlavorActive(flavor) }
                                    )
                                    IconButton(
                                        onClick = {
                                            editingFlavorId = flavor.id
                                            showFlavorEditor = true
                                        },
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "Editar ${flavor.displayName}",
                                            tint = Blue900
                                        )
                                    }
                                    if (visibleFlavors.size > 1) {
                                        IconButton(
                                            onClick = { deletingFlavorId = flavor.id },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.DeleteOutline,
                                                contentDescription = "Eliminar ${flavor.displayName}",
                                                tint = DangerButton
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    if (showFlavorEditor) {
        FlavorEditorDialog(
            editingFlavor = editingFlavor,
            onDismiss = {
                showFlavorEditor = false
                editingFlavorId = null
            },
            onSave = { name, emoji, tagline, colorHex ->
                onSaveFlavor(
                    editingFlavor?.id,
                    name,
                    emoji,
                    tagline,
                    colorHex,
                    editingFlavor?.isActive ?: true
                )
                showFlavorEditor = false
                editingFlavorId = null
            }
        )
    }

    deletingFlavor?.let { flavor ->
        AlertDialog(
            onDismissRequest = { deletingFlavorId = null },
            containerColor = CardWhite,
            title = {
                Text(
                    text = "Eliminar gusto",
                    color = DangerText,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DangerBg,
                    border = BorderStroke(1.dp, DangerBorder)
                ) {
                    Text(
                        text = "¿Seguro que querés eliminar \"${flavor.emoji} ${flavor.displayName}\"? Los pedidos ya cargados mantendrán su historial.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = DangerText,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteFlavor(flavor)
                        deletingFlavorId = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerButton)
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingFlavorId = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlavorEditorDialog(
    editingFlavor: FlavorItem?,
    onDismiss: () -> Unit,
    onSave: (name: String, emoji: String, tagline: String, colorHex: Long) -> Unit
) {
    val editorKey = editingFlavor?.id ?: "new"
    var name by rememberSaveable(editorKey) { mutableStateOf(editingFlavor?.displayName ?: "") }
    var emoji by rememberSaveable(editorKey) { mutableStateOf(editingFlavor?.emoji ?: "🥟") }
    var tagline by rememberSaveable(editorKey) { mutableStateOf(editingFlavor?.tagline ?: "") }
    var selectedColor by rememberSaveable(editorKey) {
        mutableLongStateOf(editingFlavor?.colorHex ?: FlavorItem.presetColorHexes.first())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardWhite,
        title = {
            Text(
                text = if (editingFlavor == null) "Nuevo Gusto" else "Editar Gusto",
                fontWeight = FontWeight.ExtraBold,
                color = NavyBrand
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("Nombre del gusto *") },
                    placeholder = { Text("Ej: Calabaza y Queso") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = tagline,
                    onValueChange = { tagline = it.take(120) },
                    label = { Text("Descripción / ingredientes") },
                    placeholder = { Text("Ej: Calabaza asada y muzzarella") },
                    singleLine = false,
                    maxLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Ícono / Emoji",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FlavorItem.presetEmojis.forEach { preset ->
                        val isSelected = emoji == preset
                        Surface(
                            onClick = { emoji = preset },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) BlueSoftBg else InputBackground,
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) Blue900 else BlueBorder
                            ),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = preset, fontSize = 20.sp)
                            }
                        }
                    }
                }

                HorizontalDivider(color = BlueBorder)

                Text(
                    text = "Color identificador",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FlavorItem.presetColorHexes.forEach { hex ->
                        val isSelected = selectedColor == hex
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) NavyBrand else BlueBorder,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), emoji.ifBlank { "🥟" }, tagline.trim(), selectedColor) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Blue900)
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
