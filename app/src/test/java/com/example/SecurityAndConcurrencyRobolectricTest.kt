package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.StockolmoDatabase
import com.example.data.preferences.AppPreferences
import com.example.data.repository.OrderRepository
import com.example.domain.model.DEFAULT_UNIT_PRICE
import com.example.domain.model.FlavorItem
import com.example.domain.model.Order
import com.example.export.PdfExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SecurityAndConcurrencyRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: StockolmoDatabase
    private lateinit var repository: OrderRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, StockolmoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = OrderRepository(
            orderDao = db.orderDao(),
            flavorDao = db.flavorDao(),
            preferences = AppPreferences(context)
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `concurrent saveOrder calls generate unique sequential ids with zero overwrites`() = runBlocking {
        repository.initializeApp()
        val createdOrders = (1..10).map { index ->
            async(Dispatchers.Default) {
                repository.saveOrder(
                    existingId = null,
                    existingCreatedAt = null,
                    existingUnitPrice = null,
                    clientName = "Cliente $index",
                    clientPhone = null,
                    flavors = mapOf("cuatro_quesos" to 1),
                    isPaid = false,
                    paymentMethod = null,
                    paymentDate = null,
                    isDelivered = false,
                    deliveredAt = null,
                    notes = null
                )
            }
        }.awaitAll()

        val savedIds = repository.getOrdersSnapshot().map { it.id }.toSet()
        assertEquals(10, createdOrders.map { it.id }.toSet().size)
        assertEquals(10, savedIds.size)
        for (i in 1..10) {
            assertTrue(savedIds.contains(OrderRepository.formatOrderNumber(i)))
        }
    }

    @Test
    fun `importOrders rejects path traversal id and deleteFlavor archives referenced flavors`() = runBlocking {
        repository.initializeApp()

        val maliciousOrder = Order(
            id = "../../evil",
            clientName = "Cliente Seguro",
            clientPhone = "099123456",
            flavors = mapOf("cuatro_quesos" to 2),
            totalUnits = 2,
            unitPrice = DEFAULT_UNIT_PRICE,
            totalPrice = 2 * DEFAULT_UNIT_PRICE,
            isPaid = false,
            paymentMethod = null,
            paymentDate = null,
            isDelivered = false,
            deliveredAt = null,
            notes = null,
            createdAt = "2026-11-26T10:00:00Z"
        )
        repository.importOrders(
            orders = listOf(maliciousOrder),
            importedFlavors = FlavorItem.defaultFlavors,
            replaceExisting = true
        )

        val imported = repository.getOrdersSnapshot()
        assertEquals(1, imported.size)
        assertEquals("ORD-001", imported[0].id)

        // Delete a used flavor -> must be archived, not deleted
        repository.deleteFlavor("cuatro_quesos")
        val afterArchive = repository.getFlavorsSnapshot()
        val archivedFlavor = afterArchive.firstOrNull { it.id == "cuatro_quesos" }
        assertTrue(archivedFlavor != null && archivedFlavor.isArchived && !archivedFlavor.isActive)

        // Delete an unused flavor -> deleted completely
        repository.deleteFlavor("ricota_nuez")
        val afterDelete = repository.getFlavorsSnapshot()
        assertFalse(afterDelete.any { it.id == "ricota_nuez" })
    }

    @Test
    fun `export helpers confine paths inside cache exports dir and clean stale files`() {
        val exportsRoot = File(context.cacheDir, "exports").canonicalFile
        val staleFile = File(exportsRoot.apply { mkdirs() }, "stale_old_export.pdf").apply {
            writeText("old")
            setLastModified(System.currentTimeMillis() - (48L * 60L * 60L * 1000L))
        }
        assertTrue(staleFile.exists())

        val safePdf = PdfExporter.safeExportFile(context, "../../etc/passwd.pdf")
        assertTrue(safePdf.canonicalPath.startsWith(exportsRoot.path + File.separator))
        assertFalse(safePdf.name.contains(".."))
        assertFalse(staleFile.exists())

        val manyFlavors = (1..15).map { idx ->
            FlavorItem(
                id = "sabor_$idx",
                displayName = "Sabor Especial $idx",
                emoji = "🥟",
                tagline = "Descripción artesanal de variedad número $idx",
                colorHex = 0xFF1E3A8AL,
                isActive = true,
                sortOrder = idx
            )
        }
        val order = Order(
            id = "ORD-001",
            clientName = "Cliente con Pedido Largo",
            clientPhone = "099111222",
            flavors = manyFlavors.associate { it.id to 2 },
            totalUnits = 30,
            unitPrice = DEFAULT_UNIT_PRICE,
            totalPrice = 30 * DEFAULT_UNIT_PRICE,
            isPaid = true,
            paymentMethod = "Transferencia",
            paymentDate = "2026-11-26",
            isDelivered = false,
            deliveredAt = null,
            notes = List(5) { "Obs ${it + 1}" }.joinToString("\n"),
            createdAt = "2026-11-26T10:00:00Z"
        )
        val stats = OrderRepository.calculateStats(listOf(order), manyFlavors)
        val xlsxFile = com.example.export.ExcelExporter.generateTempWorkbook(context, listOf(order), manyFlavors, stats)
        assertTrue(xlsxFile.exists())
        assertTrue(xlsxFile.length() > 0L)
        assertTrue(xlsxFile.canonicalPath.startsWith(exportsRoot.path + File.separator))
    }

    @Test
    fun `importOrders with replaceExisting preserves orders with duplicate IDs and saveOrder rejects empty input`() = runBlocking {
        repository.initializeApp()
        val first = Order(
            id = "ORD-001",
            clientName = "Primer Cliente",
            clientPhone = null,
            flavors = mapOf("cuatro_quesos" to 1),
            totalUnits = 1,
            unitPrice = DEFAULT_UNIT_PRICE,
            totalPrice = DEFAULT_UNIT_PRICE,
            isPaid = false,
            paymentMethod = null,
            paymentDate = null,
            isDelivered = false,
            deliveredAt = null,
            notes = null,
            createdAt = "2026-11-26T10:00:00Z"
        )
        val duplicate = first.copy(id = "ORD-001", clientName = "Segundo Cliente")
        repository.importOrders(
            orders = listOf(first, duplicate),
            importedFlavors = FlavorItem.defaultFlavors,
            replaceExisting = true
        )

        val stored = repository.getOrdersSnapshot()
        assertEquals(2, stored.size)
        assertEquals(setOf("ORD-001", "ORD-002"), stored.map { it.id }.toSet())

        // Merging a backup with an archived version of an already-existing flavor must not overwrite local catalog
        val archivedCuatro = FlavorItem.defaultFlavors.first().copy(isArchived = true, isActive = false)
        repository.importOrders(
            orders = listOf(first.copy(id = "ORD-001", clientName = "Tercer Cliente")),
            importedFlavors = listOf(archivedCuatro),
            replaceExisting = false
        )
        val existingFlavor = repository.getFlavorsSnapshot().first { it.id == archivedCuatro.id }
        assertTrue(existingFlavor.isActive && !existingFlavor.isArchived)

        var threwOnBlank = false
        try {
            repository.saveOrder(
                existingId = null,
                existingCreatedAt = null,
                existingUnitPrice = null,
                clientName = "   ",
                clientPhone = null,
                flavors = mapOf("cuatro_quesos" to 1),
                isPaid = false,
                paymentMethod = null,
                paymentDate = null,
                isDelivered = false,
                deliveredAt = null,
                notes = null
            )
        } catch (_: IllegalArgumentException) {
            threwOnBlank = true
        }
        assertTrue(threwOnBlank)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `import reassigns ORD-000 and ViewModel keeps consecutive messages distinct and closes form on save`() = runBlocking {
        repository.initializeApp()
        val zeroOrder = Order(
            id = "ORD-000",
            clientName = "\u202ECliente Cero",
            clientPhone = null,
            flavors = mapOf("cuatro_quesos" to 2),
            totalUnits = 2,
            unitPrice = DEFAULT_UNIT_PRICE,
            totalPrice = 2 * DEFAULT_UNIT_PRICE,
            isPaid = false,
            paymentMethod = null,
            paymentDate = null,
            isDelivered = false,
            deliveredAt = null,
            notes = null,
            createdAt = "2026-11-26T10:00:00Z"
        )
        repository.importOrders(
            orders = listOf(zeroOrder),
            importedFlavors = FlavorItem.defaultFlavors,
            replaceExisting = true
        )
        val stored = repository.getOrdersSnapshot()
        assertEquals(1, stored.size)
        assertEquals("ORD-001", stored[0].id)
        assertEquals("Cliente Cero", stored[0].clientName)

        val testDispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(testDispatcher)
        try {
            withTimeout(10_000L) {
                val viewModel = com.example.ui.viewmodel.OrdersViewModel(repository)
                viewModel.showMessage("Aviso")
                val firstMsgId = viewModel.uiState.first { it.snackbarEvent != null }.snackbarEvent?.id
                viewModel.consumeSnackbar()
                viewModel.showMessage("Aviso")
                val secondMsgId = viewModel.uiState.first { it.snackbarEvent != null }.snackbarEvent?.id
                assertTrue(firstMsgId != null && secondMsgId != null && secondMsgId > firstMsgId)

                viewModel.openNewOrderForm()
                assertTrue(viewModel.uiState.first { it.showOrderForm }.showOrderForm)

                val sampleOrder = repository.getOrdersSnapshot().first()
                viewModel.saveOrder(
                    existingOrder = sampleOrder,
                    clientName = "Cliente Actualizado",
                    clientPhone = sampleOrder.clientPhone,
                    flavors = sampleOrder.flavors,
                    isPaid = sampleOrder.isPaid,
                    paymentMethod = null,
                    paymentDate = null,
                    isDelivered = sampleOrder.isDelivered,
                    deliveredAt = sampleOrder.deliveredAt,
                    notes = sampleOrder.notes
                )
                assertFalse(viewModel.uiState.first { !it.showOrderForm }.showOrderForm)
            }
        } finally {
            Dispatchers.resetMain()
        }
    }
}
