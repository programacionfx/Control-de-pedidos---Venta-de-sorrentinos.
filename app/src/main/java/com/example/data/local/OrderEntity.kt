package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.DEFAULT_UNIT_PRICE
import com.example.domain.model.MAX_TRAYS_PER_FLAVOR
import com.example.domain.model.MAX_TRAYS_PER_ORDER
import com.example.domain.model.MAX_UNIT_PRICE
import com.example.domain.model.Order
import com.example.domain.model.OrderValidators
import kotlinx.serialization.json.Json

@Entity(tableName = "orders")
data class OrderEntity(
    @PrimaryKey
    val id: String,
    val clientName: String,
    val clientPhone: String?,
    val flavorsJson: String,
    val totalUnits: Int,
    val unitPrice: Int,
    val totalPrice: Int,
    val isPaid: Boolean,
    val paymentMethod: String?,
    val paymentDate: String?,
    val isDelivered: Boolean,
    val deliveredAt: String?,
    val notes: String?,
    val createdAt: String
) {
    fun toDomain(): Order {
        val parsedFlavors = runCatching {
            json.decodeFromString<Map<String, Int>>(flavorsJson)
        }.getOrDefault(emptyMap())
            .mapValues { (_, qty) -> qty.coerceIn(0, MAX_TRAYS_PER_FLAVOR) }
            .filterValues { it > 0 }

        val units = parsedFlavors.values.sumOf { it.toLong() }
            .coerceIn(0L, MAX_TRAYS_PER_ORDER.toLong())
            .toInt()
        val effectivePrice = if (unitPrice > 0) unitPrice.coerceAtMost(MAX_UNIT_PRICE) else DEFAULT_UNIT_PRICE

        return Order(
            id = id,
            clientName = clientName,
            clientPhone = clientPhone,
            flavors = parsedFlavors,
            totalUnits = units,
            unitPrice = effectivePrice,
            totalPrice = OrderValidators.safeMultiply(units, effectivePrice),
            isPaid = isPaid,
            paymentMethod = paymentMethod,
            paymentDate = paymentDate,
            isDelivered = isDelivered,
            deliveredAt = deliveredAt,
            notes = notes,
            createdAt = createdAt
        )
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun fromDomain(order: Order): OrderEntity {
            val cleanFlavors = order.flavors
                .mapValues { (_, qty) -> qty.coerceIn(0, MAX_TRAYS_PER_FLAVOR) }
                .filterValues { it > 0 }
            val units = cleanFlavors.values.sumOf { it.toLong() }
                .coerceIn(0L, MAX_TRAYS_PER_ORDER.toLong())
                .toInt()
            val effectivePrice = if (order.unitPrice > 0) {
                order.unitPrice.coerceAtMost(MAX_UNIT_PRICE)
            } else {
                DEFAULT_UNIT_PRICE
            }
            return OrderEntity(
                id = order.id,
                clientName = order.clientName.trim().take(100),
                clientPhone = order.clientPhone?.trim()?.take(30)?.takeIf { it.isNotEmpty() },
                flavorsJson = json.encodeToString(cleanFlavors),
                totalUnits = units,
                unitPrice = effectivePrice,
                totalPrice = OrderValidators.safeMultiply(units, effectivePrice),
                isPaid = order.isPaid,
                paymentMethod = if (order.isPaid) order.paymentMethod else null,
                paymentDate = if (order.isPaid) order.paymentDate else null,
                isDelivered = order.isDelivered,
                deliveredAt = if (order.isDelivered) order.deliveredAt else null,
                notes = order.notes?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                createdAt = order.createdAt
            )
        }
    }
}
