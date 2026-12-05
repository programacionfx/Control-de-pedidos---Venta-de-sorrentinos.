package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.Formatters
import com.example.domain.model.Order
import com.example.domain.model.OrderStats
import com.example.export.DecodedBackup
import com.example.export.PdfExporter
import com.example.ui.components.SorrentinosLogo
import com.example.ui.theme.Blue900
import com.example.ui.theme.BlueBorder
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.CardWhite
import com.example.ui.theme.NavyBrand
import com.example.ui.theme.NavyHeaderStart
import com.example.ui.theme.PaidAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.Yellow400
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportBackupSheet(
    orders: List<Order>,
    stats: OrderStats,
    pendingImportedBackup: DecodedBackup?,
    onDismiss: () -> Unit,
    onExportJsonToUri: (Uri, onFinished: () -> Unit) -> Unit,
    onReadJsonImportFromUri: (Uri, onFinished: () -> Unit) -> Unit,
    onApplyJsonImport: (DecodedBackup, Boolean) -> Unit,
    onDismissPendingImport: () -> Unit,
    onExportExcelToUri: (Uri, onFinished: () -> Unit) -> Unit,
    onGenerateReportPdf: (onReady: (File) -> Unit, onError: (String) -> Unit) -> Unit,
    onGenerateTempExcel: (onReady: (File) -> Unit, onError: (String) -> Unit) -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler { onDismiss() }

    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var isBusy by remember { mutableStateOf(false) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            isBusy = true
            onExportJsonToUri(uri) { isBusy = false }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            isBusy = true
            onReadJsonImportFromUri(uri) { isBusy = false }
        }
    }

    val exportExcelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) {
            isBusy = true
            onExportExcelToUri(uri) { isBusy = false }
        }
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SorrentinosLogo(size = 40.dp, cornerRadius = 10.dp)
                        Column {
                            Text(
                                text = "EXPORTAR Y RESPALDOS",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            )
                            Text(
                                text = "${orders.size} pedidos • ${stats.totalTrays} bandejas",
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
                            contentDescription = "Cerrar panel",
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // PDF Report Section
                ExportSectionCard(
                    title = "Reporte General en PDF",
                    subtitle = "Resumen de campaña, producción por variedad y listado completo de pedidos.",
                    icon = Icons.Filled.PictureAsPdf,
                    accentColor = Blue900
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (isBusy) return@OutlinedButton
                                isBusy = true
                                onGenerateReportPdf(
                                    { pdf ->
                                        isBusy = false
                                        val printed = PdfExporter.printPdfFile(context, pdf, "Reporte_Pedidos")
                                        if (!printed) onShowMessage("No se pudo iniciar la impresión")
                                    },
                                    { msg ->
                                        isBusy = false
                                        onShowMessage(msg)
                                    }
                                )
                            },
                            enabled = orders.isNotEmpty() && !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Imprimir")
                        }

                        Button(
                            onClick = {
                                if (isBusy) return@Button
                                isBusy = true
                                onGenerateReportPdf(
                                    { pdf ->
                                        isBusy = false
                                        val ok = PdfExporter.shareFile(
                                            context,
                                            pdf,
                                            "application/pdf",
                                            "Compartir Reporte PDF"
                                        )
                                        if (!ok) onShowMessage("No hay aplicación disponible para compartir PDF")
                                    },
                                    { msg ->
                                        isBusy = false
                                        onShowMessage(msg)
                                    }
                                )
                            },
                            enabled = orders.isNotEmpty() && !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = Blue900),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Compartir PDF")
                        }
                    }
                }

                // Excel (.xlsx) Section
                ExportSectionCard(
                    title = "Planilla Excel (.xlsx)",
                    subtitle = "Libro con 2 hojas: \"Pedidos\" (detalle completo) y \"Resumen Producción\".",
                    icon = Icons.Filled.TableChart,
                    accentColor = PaidAccent
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                exportExcelLauncher.launch("Control_Pedidos_${Formatters.todayIsoDate()}.xlsx")
                            },
                            enabled = orders.isNotEmpty() && !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Guardar .xlsx")
                        }

                        Button(
                            onClick = {
                                if (isBusy) return@Button
                                isBusy = true
                                onGenerateTempExcel(
                                    { file ->
                                        isBusy = false
                                        val ok = PdfExporter.shareFile(
                                            context,
                                            file,
                                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                            "Compartir Planilla Excel"
                                        )
                                        if (!ok) onShowMessage("No hay aplicación disponible para compartir Excel")
                                    },
                                    { msg ->
                                        isBusy = false
                                        onShowMessage(msg)
                                    }
                                )
                            },
                            enabled = orders.isNotEmpty() && !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = PaidAccent),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Compartir")
                        }
                    }
                }

                // JSON Backup Section
                ExportSectionCard(
                    title = "Respaldo de Base de Datos (JSON)",
                    subtitle = "Exportá una copia completa de tus pedidos y gustos o restaurá un respaldo anterior.",
                    icon = Icons.Filled.Code,
                    accentColor = NavyBrand
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                exportJsonLauncher.launch("Control_Pedidos_Respaldo_${Formatters.todayIsoDate()}.json")
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Exportar")
                        }

                        Button(
                            onClick = {
                                importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = NavyBrand),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Importar")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    val imported = pendingImportedBackup
    if (imported != null) {
        AlertDialog(
            onDismissRequest = onDismissPendingImport,
            title = { Text("Importar Respaldo JSON") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Se encontraron ${imported.orders.size} pedidos válidos en el archivo. ¿Cómo querés importarlos?"
                    )
                    if (imported.hasIntegrityWarning) {
                        Text(
                            text = "Aviso: la firma de verificación del archivo no coincide (pudo haber sido editado manualmente fuera de la app). Los datos igualmente fueron validados.",
                            style = MaterialTheme.typography.bodySmall,
                            color = com.example.ui.theme.PendingText
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onApplyJsonImport(imported, true)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Blue900)
                ) {
                    Text("Reemplazar todo")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = onDismissPendingImport) {
                        Text("Cancelar")
                    }
                    OutlinedButton(
                        onClick = {
                            onApplyJsonImport(imported, false)
                            onDismiss()
                        }
                    ) {
                        Text("Combinar")
                    }
                }
            }
        )
    }
}

@Composable
private fun ExportSectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = BlueSoftBg,
        border = BorderStroke(1.dp, BlueBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accentColor.copy(alpha = 0.14f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = NavyBrand
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }
            content()
        }
    }
}
