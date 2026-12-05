package com.example.data.repository

import com.example.data.local.FlavorDao
import com.example.data.local.FlavorEntity
import com.example.data.local.OrderDao
import com.example.data.local.OrderEntity
import com.example.data.preferences.AppPreferences
import com.example.domain.model.DEFAULT_UNIT_PRICE
import com.example.domain.model.FlavorItem
import com.example.domain.model.Formatters
import com.example.domain.model.MAX_TRAYS_PER_FLAVOR
import com.example.domain.model.MAX_TRAYS_PER_ORDER
import com.example.domain.model.MAX_UNIT_PRICE
import com.example.domain.model.Order
import com.example.domain.model.OrderStats
import com.example.domain.model.OrderValidators
import com.example.domain.model.PaymentMethod
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale

class OrderRepository(
    private val orderDao: OrderDao,
    private val flavorDao: FlavorDao,
    private val preferences: AppPreferences
) {
    private val writeMutex = Mutex()

    val orders: Flow<List<Order>> = orderDao.observeAllOrders().map { entities ->
        entities.map { it.toDomain() }
    }

    val flavors: Flow<List<FlavorItem>> = flavorDao.observeAllFlavors().map { entities ->
        entities.map { it.toDomain() }
    }

    val unitPrice: Flow<Int> = preferences.unitPrice
    val isInitialized: Flow<Boolean> = preferences.isInitialized

    suspend fun initializeApp() = writeMutex.withLock {
        preferences.ensureInitialized()
        if (flavorDao.countFlavors() == 0) {
            flavorDao.upsertFlavors(FlavorItem.defaultFlavors.map { FlavorEntity.fromDomain(it) })
        }
    }

    suspend fun updateUnitPrice(newPrice: Int, applyToPendingOrders: Boolean) = writeMutex.withLock {
        val boundedPrice = newPrice.coerceIn(1, MAX_UNIT_PRICE)
        if (newPrice <= 0) return@withLock
        preferences.updateUnitPrice(boundedPrice)
        if (applyToPendingOrders) {
            val all = orderDao.getAllOrdersSnapshot().map { it.toDomain() }
            val updatedPending = all
                .filter { !it.isPaid }
                .map { order ->
                    OrderEntity.fromDomain(
                        order.copy(
                            unitPrice = boundedPrice,
                            totalPrice = OrderValidators.safeMultiply(order.totalUnits, boundedPrice)
                        )
                    )
                }
            if (updatedPending.isNotEmpty()) {
                orderDao.upsertOrders(updatedPending)
            }
        }
    }

    suspend fun saveFlavor(
        existingId: String?,
        displayName: String,
        emoji: String,
        tagline: String,
        colorHex: Long,
        isActive: Boolean
    ): FlavorItem = writeMutex.withLock {
        val current = flavorDao.getAllFlavorsSnapshot()
        val id = existingId?.let { OrderValidators.sanitizeFlavorId(it) }
            ?: generateFlavorId(displayName, current.map { it.id }.toSet())
        val existingRow = current.firstOrNull { it.id == id }
        val sortOrder = existingRow?.sortOrder
            ?: ((current.maxOfOrNull { it.sortOrder } ?: -1) + 1)

        val cleanName = OrderValidators.stripUnsafeControlChars(displayName).trim().take(40)
        require(cleanName.isNotBlank()) { "El nombre del gusto es obligatorio" }
        val item = FlavorItem(
            id = id,
            displayName = cleanName,
            emoji = OrderValidators.stripUnsafeControlChars(emoji).trim().ifBlank { "🥟" }.take(8),
            tagline = OrderValidators.stripUnsafeControlChars(tagline).trim().take(120),
            colorHex = colorHex,
            isActive = isActive,
            sortOrder = sortOrder,
            isArchived = false
        )
        flavorDao.upsertFlavor(FlavorEntity.fromDomain(item))
        item
    }

    suspend fun toggleFlavorActive(flavor: FlavorItem) = writeMutex.withLock {
        flavorDao.upsertFlavor(
            FlavorEntity.fromDomain(flavor.copy(isActive = !flavor.isActive, isArchived = false))
        )
    }

    suspend fun deleteFlavor(flavorId: String) = writeMutex.withLock {
        val usedInAnyOrder = orderDao.getAllOrdersSnapshot().any { entity ->
            entity.toDomain().quantityFor(flavorId) > 0
        }
        if (usedInAnyOrder) {
            flavorDao.archiveFlavorById(flavorId)
        } else {
            flavorDao.deleteFlavorById(flavorId)
        }
    }

    suspend fun saveOrder(
        existingId: String?,
        existingCreatedAt: String?,
        existingUnitPrice: Int?,
        clientName: String,
        clientPhone: String?,
        flavors: Map<String, Int>,
        isPaid: Boolean,
        paymentMethod: PaymentMethod?,
        paymentDate: String?,
        isDelivered: Boolean,
        deliveredAt: String?,
        notes: String?
    ): Order = writeMutex.withLock {
        val isNewOrder = existingId.isNullOrBlank()
        val cleanClientName = OrderValidators.stripUnsafeControlChars(clientName).trim().take(100)
        require(cleanClientName.isNotBlank()) { "El nombre del cliente es obligatorio" }
        val orderId = if (isNewOrder) generateNextOrderId() else checkNotNull(existingId)
        val cleanFlavors = flavors
            .mapValues { (_, qty) -> qty.coerceIn(0, MAX_TRAYS_PER_FLAVOR) }
            .filterValues { it > 0 }
        val totalUnits = cleanFlavors.values.sumOf { it.toLong() }
            .coerceIn(0L, MAX_TRAYS_PER_ORDER.toLong())
            .toInt()
        require(totalUnits > 0) { "Debe seleccionar al menos 1 bandeja" }
        val currentConfiguredPrice = preferences.unitPrice.first()
        val effectiveUnitPrice = if (existingUnitPrice != null && existingUnitPrice > 0) {
            existingUnitPrice.coerceAtMost(MAX_UNIT_PRICE)
        } else {
            currentConfiguredPrice.coerceIn(1, MAX_UNIT_PRICE)
        }
        val normalizedMethod = if (isPaid) (paymentMethod ?: PaymentMethod.EFECTIVO).label else null
        val normalizedDate = if (isPaid) {
            paymentDate?.takeIf { OrderValidators.isValidIsoDate(it) } ?: Formatters.todayIsoDate()
        } else null
        val normalizedDeliveredAt = if (isDelivered) {
            deliveredAt?.takeIf { OrderValidators.isValidIsoDate(it) } ?: Formatters.todayIsoDate()
        } else null

        val cleanPhone = clientPhone?.let { OrderValidators.stripUnsafeControlChars(it) }
            ?.trim()?.take(30)?.takeIf { it.isNotEmpty() }
        val cleanNotes = notes?.let { OrderValidators.stripUnsafeControlChars(it, allowNewlines = true) }
            ?.trim()?.take(500)?.takeIf { it.isNotEmpty() }

        val order = Order(
            id = orderId,
            clientName = cleanClientName,
            clientPhone = cleanPhone,
            flavors = cleanFlavors,
            totalUnits = totalUnits,
            unitPrice = effectiveUnitPrice,
            totalPrice = OrderValidators.safeMultiply(totalUnits, effectiveUnitPrice),
            isPaid = isPaid,
            paymentMethod = normalizedMethod,
            paymentDate = normalizedDate,
            isDelivered = isDelivered,
            deliveredAt = normalizedDeliveredAt,
            notes = cleanNotes,
            createdAt = existingCreatedAt ?: Formatters.nowIsoTimestamp()
        )
        val entity = OrderEntity.fromDomain(order)
        if (isNewOrder) {
            orderDao.insertNewOrder(entity)
        } else {
            orderDao.upsertOrder(entity)
        }
        order
    }

    suspend fun markOrderPaid(order: Order, method: PaymentMethod, date: String = Formatters.todayIsoDate()) =
        writeMutex.withLock {
            val validDate = date.takeIf { OrderValidators.isValidIsoDate(it) } ?: Formatters.todayIsoDate()
            orderDao.updatePaymentStatus(
                orderId = order.id,
                isPaid = true,
                method = method.label,
                date = validDate
            )
        }

    suspend fun markOrderPending(order: Order) = writeMutex.withLock {
        orderDao.updatePaymentStatus(
            orderId = order.id,
            isPaid = false,
            method = null,
            date = null
        )
    }

    suspend fun toggleDelivered(order: Order) = writeMutex.withLock {
        orderDao.toggleDeliveredAtomic(
            orderId = order.id,
            today = Formatters.todayIsoDate()
        )
    }

    suspend fun deleteOrder(orderId: String) = writeMutex.withLock {
        orderDao.deleteOrderById(orderId)
    }

    suspend fun getOrdersSnapshot(): List<Order> {
        return orderDao.getAllOrdersSnapshot().map { it.toDomain() }
    }

    suspend fun getFlavorsSnapshot(): List<FlavorItem> {
        return flavorDao.getAllFlavorsSnapshot().map { it.toDomain() }
    }

    suspend fun importOrders(
        orders: List<Order>,
        importedFlavors: List<FlavorItem>,
        replaceExisting: Boolean
    ) = writeMutex.withLock {
        val existingFlavorIds = if (replaceExisting) {
            mutableSetOf()
        } else {
            flavorDao.getAllFlavorsSnapshot().map { it.id }.toMutableSet()
        }
        val cleanFlavorsEntities = importedFlavors.mapNotNull { rawFlavor ->
            val name = OrderValidators.stripUnsafeControlChars(rawFlavor.displayName).trim().take(40)
            if (name.isBlank()) return@mapNotNull null
            val safeId = OrderValidators.sanitizeFlavorId(rawFlavor.id)
                ?: generateFlavorId(name, existingFlavorIds)
            if (!replaceExisting && existingFlavorIds.contains(safeId)) {
                return@mapNotNull null
            }
            existingFlavorIds.add(safeId)
            FlavorEntity.fromDomain(
                rawFlavor.copy(
                    id = safeId,
                    displayName = name,
                    emoji = OrderValidators.stripUnsafeControlChars(rawFlavor.emoji).trim().ifBlank { "🥟" }.take(8),
                    tagline = OrderValidators.stripUnsafeControlChars(rawFlavor.tagline).trim().take(120)
                )
            )
        }

        val existingIds = if (replaceExisting) mutableSetOf() else orderDao.getAllOrderIds().toMutableSet()
        val sanitizedOrders = orders.mapNotNull { raw ->
            val cleanFlavors = raw.flavors
                .mapValues { (_, qty) -> qty.coerceIn(0, MAX_TRAYS_PER_FLAVOR) }
                .filterValues { it > 0 }
            val units = cleanFlavors.values.sumOf { it.toLong() }
                .coerceIn(0L, MAX_TRAYS_PER_ORDER.toLong())
                .toInt()
            val cleanName = OrderValidators.stripUnsafeControlChars(raw.clientName).trim().take(100)
            if (cleanName.isBlank() || units <= 0) return@mapNotNull null

            val assignedId = if (
                OrderValidators.isValidOrderId(raw.id) &&
                !existingIds.contains(raw.id)
            ) {
                raw.id
            } else {
                generateNextOrderIdFromSet(existingIds)
            }
            existingIds.add(assignedId)

            val price = if (raw.unitPrice > 0) {
                raw.unitPrice.coerceAtMost(MAX_UNIT_PRICE)
            } else {
                DEFAULT_UNIT_PRICE
            }
            val cleanOrder = raw.copy(
                id = assignedId,
                clientName = cleanName,
                clientPhone = raw.clientPhone?.let { OrderValidators.stripUnsafeControlChars(it) }
                    ?.trim()?.take(30)?.takeIf { it.isNotEmpty() },
                flavors = cleanFlavors,
                unitPrice = price,
                totalUnits = units,
                totalPrice = OrderValidators.safeMultiply(units, price),
                paymentMethod = if (raw.isPaid) (raw.paymentMethod ?: PaymentMethod.EFECTIVO.label) else null,
                paymentDate = if (raw.isPaid) {
                    raw.paymentDate?.takeIf { OrderValidators.isValidIsoDate(it) } ?: Formatters.todayIsoDate()
                } else null,
                deliveredAt = if (raw.isDelivered) {
                    raw.deliveredAt?.takeIf { OrderValidators.isValidIsoDate(it) } ?: Formatters.todayIsoDate()
                } else null,
                notes = raw.notes?.let { OrderValidators.stripUnsafeControlChars(it, allowNewlines = true) }
                    ?.trim()?.take(500)?.takeIf { it.isNotEmpty() }
            )
            OrderEntity.fromDomain(cleanOrder)
        }

        if (replaceExisting) {
            orderDao.replaceAllOrdersAndFlavors(sanitizedOrders, cleanFlavorsEntities)
        } else {
            orderDao.mergeOrdersAndFlavors(sanitizedOrders, cleanFlavorsEntities)
        }
    }

    private suspend fun generateNextOrderId(): String {
        val existingIds = orderDao.getAllOrderIds().toSet()
        return generateNextOrderIdFromSet(existingIds)
    }

    private fun generateNextOrderIdFromSet(existingIds: Set<String>): String {
        val existingNums = existingIds.mapNotNull { id ->
            if (id.startsWith("ORD-")) id.removePrefix("ORD-").toIntOrNull() else null
        }
        val maxNum = existingNums.maxOrNull() ?: 0
        var candidate = (maxNum + 1).coerceAtLeast(1)
        while (existingIds.contains(formatOrderNumber(candidate))) {
            candidate++
        }
        return formatOrderNumber(candidate)
    }

    private fun generateFlavorId(name: String, existingIds: Set<String>): String {
        val slug = name.lowercase(Locale.US)
            .replace("á", "a")
            .replace("é", "e")
            .replace("í", "i")
            .replace("ó", "o")
            .replace("ú", "u")
            .replace("ñ", "n")
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(32)
            .ifBlank { "gusto" }
        var candidate = slug
        var suffix = 2
        while (existingIds.contains(candidate)) {
            candidate = "${slug}_$suffix"
            suffix++
        }
        return candidate
    }

    companion object {
        fun formatOrderNumber(num: Int): String = String.format(Locale.US, "ORD-%03d", num)

        fun calculateStats(orders: List<Order>, flavors: List<FlavorItem>): OrderStats {
            val paid = orders.filter { it.isPaid }
            val pending = orders.filter { !it.isPaid }
            val deliveredCount = orders.count { it.isDelivered }

            val traysByFlavor = mutableMapOf<String, Int>()
            val revenueByFlavor = mutableMapOf<String, Long>()
            flavors.forEach { flavor ->
                traysByFlavor[flavor.id] = 0
                revenueByFlavor[flavor.id] = 0L
            }
            orders.forEach { order ->
                order.flavors.forEach { (flavorId, qty) ->
                    if (qty > 0) {
                        traysByFlavor[flavorId] = (traysByFlavor[flavorId] ?: 0) + qty
                        revenueByFlavor[flavorId] =
                            (revenueByFlavor[flavorId] ?: 0L) + (qty.toLong() * order.unitPrice.toLong())
                    }
                }
            }

            val amountByMethod = mutableMapOf<PaymentMethod, Long>()
            val countByMethod = mutableMapOf<PaymentMethod, Int>()
            PaymentMethod.entries.forEach { method ->
                amountByMethod[method] = 0L
                countByMethod[method] = 0
            }
            paid.forEach { order ->
                val method = PaymentMethod.fromLabel(order.paymentMethod) ?: PaymentMethod.OTRO
                amountByMethod[method] = (amountByMethod[method] ?: 0L) + order.totalPrice.toLong()
                countByMethod[method] = (countByMethod[method] ?: 0) + 1
            }

            return OrderStats(
                totalOrders = orders.size,
                totalTrays = orders.sumOf { it.totalUnits },
                paidOrders = paid.size,
                paidTrays = paid.sumOf { it.totalUnits },
                paidAmount = paid.sumOf { it.totalPrice.toLong() },
                pendingOrders = pending.size,
                pendingTrays = pending.sumOf { it.totalUnits },
                pendingAmount = pending.sumOf { it.totalPrice.toLong() },
                deliveredOrders = deliveredCount,
                totalAmount = orders.sumOf { it.totalPrice.toLong() },
                traysByFlavor = traysByFlavor,
                revenueByFlavor = revenueByFlavor,
                amountByPaymentMethod = amountByMethod,
                countByPaymentMethod = countByMethod
            )
        }
    }
}
