package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.model.FlavorItem
import com.example.domain.model.Formatters
import com.example.domain.model.Order
import com.example.domain.model.OrderValidators
import com.example.export.PdfExporter
import com.example.ui.components.DeliveredCheckPill
import com.example.ui.components.GoldenPrimaryButton
import com.example.ui.components.OrderIdChip
import com.example.ui.components.OrderStatusPill
import com.example.ui.components.SorrentinosLogo
import com.example.ui.theme.Blue900
import com.example.ui.theme.BlueBorder
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.CardWhite
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyBrand
import com.example.ui.theme.NavyHeaderStart
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.Yellow400
import com.example.ui.viewmodel.TicketPdfAction

@Composable
fun OrderTicketDialog(
    order: Order,
    flavors: List<FlavorItem>,
    isGeneratingPdf: Boolean,
    ticketPdfAction: TicketPdfAction?,
    onGenerateTicketPdf: (isPrint: Boolean) -> Unit,
    onConsumeTicketPdfAction: () -> Unit,
    onToggleDelivered: () -> Unit,
    onDismiss: () -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val flavorLookup = remember(flavors) { flavors.associateBy { it.id } }

    LaunchedEffect(ticketPdfAction?.id) {
        val action = ticketPdfAction ?: return@LaunchedEffect
        if (action.isPrint) {
            val printed = PdfExporter.printPdfFile(context, action.file, "Pedido_${order.id}")
            if (!printed) onError("No se pudo iniciar la impresión")
        } else {
            val shared = PdfExporter.shareFile(
                context = context,
                file = action.file,
                mimeType = "application/pdf",
                chooserTitle = "Compartir Pedido ${order.id}"
            )
            if (!shared) onError("No hay aplicación disponible para compartir PDF")
        }
        onConsumeTicketPdfAction()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 500.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = CardWhite,
            border = BorderStroke(1.5.dp, BlueBorder),
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Header with Sorrentinos Logo
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(NavyHeaderStart)
                        .padding(horizontal = 18.dp, vertical = 16.dp)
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
                            SorrentinosLogo(size = 46.dp, cornerRadius = 10.dp)
                            Column {
                                Text(
                                    text = "DETALLE DE PEDIDO",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                )
                                Text(
                                    text = "Control de Pedidos",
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
                                contentDescription = "Cerrar pedido",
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
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Order ID + Date + Status + Delivery
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OrderIdChip(orderId = order.id)
                            Text(
                                text = Formatters.formatShortDate(order.createdAt),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                        OrderStatusPill(isPaid = order.isPaid)
                    }

                    DeliveredCheckPill(
                        isDelivered = order.isDelivered,
                        onToggle = onToggleDelivered
                    )

                    // Client Info
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = BlueSoftBg,
                        border = BorderStroke(1.dp, BlueBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "CLIENTE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                                Text(
                                    text = order.clientName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = NavyBrand
                                )
                                if (!order.clientPhone.isNullOrBlank()) {
                                    Text(
                                        text = "Tel: ${order.clientPhone}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }

                            val sanitizedDialPhone = remember(order.clientPhone) {
                                OrderValidators.sanitizePhoneForDial(order.clientPhone)
                            }
                            if (sanitizedDialPhone.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        runCatching {
                                            val dial = Intent(
                                                Intent.ACTION_DIAL,
                                                Uri.fromParts("tel", sanitizedDialPhone, null)
                                            )
                                            context.startActivity(dial)
                                        }.onFailure {
                                            onError("No hay aplicación de teléfono disponible")
                                        }
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Phone,
                                        contentDescription = "Llamar al cliente",
                                        tint = Blue900
                                    )
                                }
                            }
                        }
                    }

                    // Itemized Flavors
                    Text(
                        text = "DETALLE DE SORRENTINOS",
                        style = MaterialTheme.typography.labelMedium,
                        color = Blue900
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        order.flavors.forEach { (flavorId, qty) ->
                            if (qty > 0) {
                                val flavor = flavorLookup[flavorId]
                                val label = flavor?.let { "${it.emoji} ${it.displayName}" } ?: "🥟 $flavorId"
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = NavyBrand
                                        )
                                        Text(
                                            text = "$qty ${if (qty == 1) "bandeja" else "bandejas"} × ${Formatters.formatCurrency(order.unitPrice)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted
                                        )
                                    }
                                    Text(
                                        text = Formatters.formatCurrency(qty.toLong() * order.unitPrice.toLong()),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = NavyBrand
                                    )
                                }
                                HorizontalDivider(color = BlueBorder)
                            }
                        }
                    }

                    // Total Box
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = NavyBrand,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "TOTAL (${order.totalUnits} ${if (order.totalUnits == 1) "BANDEJA" else "BANDEJAS"})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFCBD5E1)
                                )
                                Text(
                                    text = if (order.isPaid) {
                                        "Abonado • ${order.paymentMethod ?: "Efectivo"} (${Formatters.formatShortDate(order.paymentDate)})"
                                    } else {
                                        "Pendiente de cobro"
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(color = Color.White)
                                )
                            }
                            Text(
                                text = Formatters.formatCurrency(order.totalPrice),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                color = Yellow400
                            )
                        }
                    }

                    if (!order.notes.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFF8FAFC),
                            border = BorderStroke(1.dp, BlueBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "OBSERVACIONES",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = order.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NavyBrand
                                )
                            }
                        }
                    }

                    // Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            enabled = !isGeneratingPdf,
                            onClick = { onGenerateTicketPdf(true) },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Blue900),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Print,
                                contentDescription = null,
                                tint = Blue900,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Imprimir",
                                style = MaterialTheme.typography.labelLarge,
                                color = Blue900
                            )
                        }

                        Button(
                            enabled = !isGeneratingPdf,
                            onClick = { onGenerateTicketPdf(false) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Blue900,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PictureAsPdf,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "PDF",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    GoldenPrimaryButton(
                        text = "Compartir por WhatsApp / Texto",
                        icon = Icons.Filled.Share,
                        onClick = {
                            val shared = PdfExporter.shareOrderText(context, order, flavors)
                            if (!shared) {
                                onError("No se pudo abrir el selector para compartir")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Footer with Sorrentinos Logo
                    HorizontalDivider(color = BlueBorder)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        SorrentinosLogo(size = 26.dp, borderWidth = 1.dp, cornerRadius = 6.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Control de Pedidos • Pastas y Sorrentinos Artesanales",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
