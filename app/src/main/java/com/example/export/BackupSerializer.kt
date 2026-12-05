package com.example.export

import com.example.domain.model.DEFAULT_UNIT_PRICE
import com.example.domain.model.FlavorItem
import com.example.domain.model.Formatters
import com.example.domain.model.MAX_TRAYS_PER_FLAVOR
import com.example.domain.model.MAX_TRAYS_PER_ORDER
import com.example.domain.model.MAX_UNIT_PRICE
import com.example.domain.model.Order
import com.example.domain.model.OrderValidators
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import java.security.MessageDigest

@Serializable
data class StockolmoBackup(
    val version: Int = 2,
    val club: String = "Control de Pedidos",
    val exportedAt: String = Formatters.nowIsoTimestamp(),
    val integritySha256: String? = null,
    val flavors: List<FlavorItem> = emptyList(),
    val orders: List<Order>
)

data class DecodedBackup(
    val orders: List<Order>,
    val flavors: List<FlavorItem>,
    val hasIntegrityWarning: Boolean = false
)

object BackupSerializer {
    const val MAX_BACKUP_BYTES = 5 * 1024 * 1024 // 5 MB
    const val MAX_IMPORT_ORDERS = 5_000
    const val MAX_IMPORT_FLAVORS = 100

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = false
    }

    private val canonicalJson = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    internal fun computeIntegritySha256(orders: List<Order>, flavors: List<FlavorItem>): String {
        val payload = canonicalJson.encodeToString(flavors) + "\n" + canonicalJson.encodeToString(orders)
        val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun encodeBackup(orders: List<Order>, flavors: List<FlavorItem>): String {
        val backup = StockolmoBackup(
            version = 2,
            exportedAt = Formatters.nowIsoTimestamp(),
            integritySha256 = computeIntegritySha256(orders, flavors),
            flavors = flavors,
            orders = orders
        )
        return json.encodeToString(backup)
    }

    fun decodeBackup(rawJson: String): Result<DecodedBackup> = runCatching {
        require(rawJson.toByteArray(Charsets.UTF_8).size <= MAX_BACKUP_BYTES) {
            "El archivo supera el tamaño máximo permitido (5 MB)"
        }
        val element = json.parseToJsonElement(rawJson.trim())
        var importedFlavors: List<FlavorItem> = emptyList()
        var claimedSha256: String? = null

        val rawOrderElements = when (element) {
            is JsonObject -> {
                claimedSha256 = (element["integritySha256"] as? JsonPrimitive)
                    ?.takeIf { it.isString }
                    ?.content
                    ?.trim()
                    ?.lowercase()
                    ?.takeIf { it.isNotEmpty() }
                val flavorsArr = element["flavors"] as? JsonArray
                if (flavorsArr != null) {
                    importedFlavors = flavorsArr
                        .asSequence()
                        .take(MAX_IMPORT_FLAVORS)
                        .mapNotNull { parseFlavorItemSafe(it as? JsonObject) }
                        .distinctBy { it.id }
                        .toList()
                }
                val ordersArr = element["orders"] as? JsonArray
                ordersArr?.take(MAX_IMPORT_ORDERS) ?: listOf(element)
            }
            is JsonArray -> element.take(MAX_IMPORT_ORDERS)
            else -> error("Formato JSON no reconocido")
        }

        val validOrders = rawOrderElements.mapNotNull { orderEl ->
            val obj = orderEl as? JsonObject ?: return@mapNotNull null
            val clientName = (obj["clientName"] as? JsonPrimitive)
                ?.takeIf { it.isString }
                ?.content
                ?.let { OrderValidators.stripUnsafeControlChars(it) }
                ?.trim()
                ?.take(100)
                .orEmpty()
            if (clientName.isBlank()) return@mapNotNull null

            val flavorsObj = obj["flavors"] as? JsonObject ?: return@mapNotNull null
            val flavorMap = parseFlavorMap(flavorsObj)
            val totalUnitsLong = flavorMap.values.sumOf { it.toLong() }
            if (totalUnitsLong <= 0L || totalUnitsLong > MAX_TRAYS_PER_ORDER.toLong()) {
                return@mapNotNull null
            }
            val units = totalUnitsLong.toInt()

            val unitPrice = (obj["unitPrice"] as? JsonPrimitive)
                ?.takeIf { !it.isString }
                ?.intOrNull
                ?.takeIf { it in 1..MAX_UNIT_PRICE }
                ?: DEFAULT_UNIT_PRICE
            val isPaid = (obj["isPaid"] as? JsonPrimitive)
                ?.takeIf { !it.isString }
                ?.booleanOrNull
                ?: false
            val isDelivered = (obj["isDelivered"] as? JsonPrimitive)
                ?.takeIf { !it.isString }
                ?.booleanOrNull
                ?: false

            val rawId = (obj["id"] as? JsonPrimitive)
                ?.takeIf { it.isString }
                ?.content
                ?.trim()
                .orEmpty()
            val safeId = if (OrderValidators.isValidOrderId(rawId)) rawId else ""

            val rawPhone = (obj["clientPhone"] as? JsonPrimitive)
                ?.takeIf { it.isString }
                ?.content
                ?.let { OrderValidators.stripUnsafeControlChars(it) }
                ?.trim()
                ?.take(30)
                ?.takeIf { it.isNotEmpty() && it != "null" }

            val rawMethod = (obj["paymentMethod"] as? JsonPrimitive)
                ?.takeIf { it.isString }
                ?.content
                ?.let { OrderValidators.stripUnsafeControlChars(it) }
                ?.trim()
                ?.take(40)
                ?.takeIf { it.isNotEmpty() && it != "null" }

            val rawPaymentDate = (obj["paymentDate"] as? JsonPrimitive)
                ?.takeIf { it.isString }
                ?.content
                ?.trim()
                ?.takeIf { OrderValidators.isValidIsoDate(it) }

            val rawDeliveredAt = (obj["deliveredAt"] as? JsonPrimitive)
                ?.takeIf { it.isString }
                ?.content
                ?.trim()
                ?.takeIf { OrderValidators.isValidIsoDate(it) }

            val rawNotes = (obj["notes"] as? JsonPrimitive)
                ?.takeIf { it.isString }
                ?.content
                ?.let { OrderValidators.stripUnsafeControlChars(it, allowNewlines = true) }
                ?.trim()
                ?.take(500)
                ?.takeIf { it.isNotEmpty() && it != "null" }

            val rawCreatedAt = (obj["createdAt"] as? JsonPrimitive)
                ?.takeIf { it.isString }
                ?.content
                ?.trim()
                ?.take(40)
                ?.takeIf { it.length >= 10 && OrderValidators.isValidIsoDate(it.substring(0, 10)) }
                ?: Formatters.nowIsoTimestamp()

            Order(
                id = safeId,
                clientName = clientName,
                clientPhone = rawPhone,
                flavors = flavorMap,
                totalUnits = units,
                unitPrice = unitPrice,
                totalPrice = OrderValidators.safeMultiply(units, unitPrice),
                isPaid = isPaid,
                paymentMethod = if (isPaid) rawMethod else null,
                paymentDate = if (isPaid) rawPaymentDate else null,
                isDelivered = isDelivered,
                deliveredAt = if (isDelivered) rawDeliveredAt else null,
                notes = rawNotes,
                createdAt = rawCreatedAt
            )
        }

        val hasIntegrityWarning = claimedSha256 != null &&
            claimedSha256 != computeIntegritySha256(validOrders, importedFlavors)

        DecodedBackup(
            orders = validOrders,
            flavors = importedFlavors,
            hasIntegrityWarning = hasIntegrityWarning
        )
    }

    private fun parseFlavorItemSafe(obj: JsonObject?): FlavorItem? {
        if (obj == null) return null
        val displayName = (obj["displayName"] as? JsonPrimitive)
            ?.takeIf { it.isString }
            ?.content
            ?.let { OrderValidators.stripUnsafeControlChars(it) }
            ?.trim()
            ?.take(40)
            .orEmpty()
        if (displayName.isBlank()) return null

        val rawId = (obj["id"] as? JsonPrimitive)
            ?.takeIf { it.isString }
            ?.content
            .orEmpty()
        val safeId = OrderValidators.sanitizeFlavorId(rawId) ?: return null

        val emoji = (obj["emoji"] as? JsonPrimitive)
            ?.takeIf { it.isString }
            ?.content
            ?.let { OrderValidators.stripUnsafeControlChars(it) }
            ?.trim()
            ?.take(8)
            ?.ifBlank { "🥟" }
            ?: "🥟"

        val tagline = (obj["tagline"] as? JsonPrimitive)
            ?.takeIf { it.isString }
            ?.content
            ?.let { OrderValidators.stripUnsafeControlChars(it) }
            ?.trim()
            ?.take(120)
            .orEmpty()

        val colorHex = (obj["colorHex"] as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull ?: 0xFF1E3A8AL
        val isActive = (obj["isActive"] as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull ?: true
        val isArchived = (obj["isArchived"] as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull ?: false
        val sortOrder = (obj["sortOrder"] as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull?.coerceIn(0, 1000) ?: 0

        return FlavorItem(
            id = safeId,
            displayName = displayName,
            emoji = emoji,
            tagline = tagline,
            colorHex = colorHex,
            isActive = isActive,
            sortOrder = sortOrder,
            isArchived = isArchived
        )
    }

    private fun parseFlavorMap(obj: JsonObject): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        obj.forEach { (key, value) ->
            val primitive = value as? JsonPrimitive ?: return@forEach
            val qty = primitive.takeIf { !it.isString }?.intOrNull?.takeIf { it in 1..MAX_TRAYS_PER_FLAVOR } ?: return@forEach
            val normalizedKey = when (key) {
                "cuatroQuesos" -> "cuatro_quesos"
                "jamonQueso" -> "jamon_queso"
                "ricotaNuez" -> "ricota_nuez"
                else -> OrderValidators.sanitizeFlavorId(key) ?: return@forEach
            }
            val updated = (result[normalizedKey] ?: 0) + qty
            result[normalizedKey] = updated.coerceAtMost(MAX_TRAYS_PER_FLAVOR)
        }
        return result
    }
}
