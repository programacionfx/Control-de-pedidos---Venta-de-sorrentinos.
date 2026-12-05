package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.screens.DashboardScreen
import com.example.ui.theme.NavyHeaderStart
import com.example.ui.theme.StockolmoTheme
import com.example.ui.theme.Yellow400
import com.example.ui.viewmodel.OrdersViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: OrdersViewModel by viewModels {
        OrdersViewModel.provideFactory(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(NavyHeaderStart.toArgb()),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.WHITE,
                android.graphics.Color.WHITE
            )
        )

        setContent {
            StockolmoTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(uiState.snackbarEvent?.id) {
                    val event = uiState.snackbarEvent
                    if (event != null) {
                        snackbarHostState.showSnackbar(event.text)
                        viewModel.consumeSnackbar()
                    }
                }

                if (!uiState.isReady) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(NavyHeaderStart),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Yellow400)
                    }
                } else {
                    DashboardScreen(
                        state = uiState,
                        snackbarHostState = snackbarHostState,
                        onSearchQueryChange = viewModel::setSearchQuery,
                        onStatusFilterChange = viewModel::setStatusFilter,
                        onDeliveryFilterToggle = viewModel::toggleDeliveryFilter,
                        onFlavorFilterToggle = viewModel::toggleFlavorFilter,
                        onOpenNewOrderForm = viewModel::openNewOrderForm,
                        onOpenEditOrderForm = viewModel::openEditOrderForm,
                        onDismissOrderForm = viewModel::dismissOrderForm,
                        onSaveOrder = { existing, name, phone, flavors, isPaid, method, date, isDelivered, deliveredAt, notes ->
                            viewModel.saveOrder(
                                existingOrder = existing,
                                clientName = name,
                                clientPhone = phone,
                                flavors = flavors,
                                isPaid = isPaid,
                                paymentMethod = method,
                                paymentDate = date,
                                isDelivered = isDelivered,
                                deliveredAt = deliveredAt,
                                notes = notes
                            )
                        },
                        onMarkPaid = { order, method -> viewModel.markPaid(order, method) },
                        onMarkPending = viewModel::markPending,
                        onToggleDelivered = viewModel::toggleDelivered,
                        onDeleteOrder = viewModel::deleteOrder,
                        onUpdateUnitPrice = viewModel::updateUnitPrice,
                        onSaveFlavor = viewModel::saveFlavor,
                        onToggleFlavorActive = viewModel::toggleFlavorActive,
                        onDeleteFlavor = viewModel::deleteFlavor,
                        onExportJsonToUri = { uri, onFinished ->
                            viewModel.exportJsonToUri(this, uri, onFinished)
                        },
                        onReadJsonImportFromUri = { uri, onFinished ->
                            viewModel.readJsonImportFromUri(this, uri, onFinished)
                        },
                        onApplyJsonImport = viewModel::applyJsonImport,
                        onDismissPendingBackupImport = viewModel::dismissPendingBackupImport,
                        onExportExcelToUri = { uri, onFinished ->
                            viewModel.exportExcelToUri(this, uri, onFinished)
                        },
                        onGenerateTicketPdf = { order, isPrint ->
                            viewModel.generateOrderTicketPdfAsync(this, order, isPrint)
                        },
                        onConsumeTicketPdfAction = viewModel::consumeTicketPdfAction,
                        onGenerateReportPdf = { onReady, onError ->
                            viewModel.generateReportPdfAsync(this, onReady, onError)
                        },
                        onGenerateTempExcel = { onReady, onError ->
                            viewModel.generateTempExcelAsync(this, onReady, onError)
                        },
                        onShowMessage = viewModel::showMessage
                    )
                }
            }
        }
    }
}
