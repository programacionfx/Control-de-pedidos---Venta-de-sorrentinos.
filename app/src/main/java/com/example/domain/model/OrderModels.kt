package com.example.domain.model

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

const val DEFAULT_UNIT_PRICE = 280
const val MAX_UNIT_PRICE = 100_000
const val MAX_TRAYS_PER_FLAVOR = 10_000
const val MAX_TRAYS_PER_ORDER = 10_000

@Serializable
data class FlavorItem(
    val id: String,
    val displayName: String,
    val emoji: String,
    val tagline: String,
    val colorHex: Long,
    val isActive: Boolean = true,
    val sortOrder: Int = 0,
    val isArchived: Boolean = false
) {
    val barColor: Color
        get() = Color(colorHex)

    companion object {
        val defaultFlavors: List<FlavorItem> = listOf(
            FlavorItem(
                id = "cuatro_quesos",
                displayName = "Cuatro Quesos",
                emoji = "🧀",
                tagline = "Muzzarella, Roquefort, Provolone y Parmesano",
                colorHex = 0xFFFACC15L,
                isActive = true,
                sortOrder = 0
            ),
            FlavorItem(
                id = "jamon_queso",
                displayName = "Jamón y Queso",
                emoji = "🥓",
                tagline = "Jamón cocido natural y muzzarella suave",
                colorHex = 0xFF2563EBL,
                isActive = true,
                sortOrder = 1
            ),
            FlavorItem(
                id = "capresse",
                displayName = "Capresse",
                emoji = "🍅",
                tagline = "Muzzarella, tomates secos y albahaca fresca",
                colorHex = 0xFF059669L,
                isActive = true,
                sortOrder = 2
            ),
            FlavorItem(
                id = "ricota_nuez",
                displayName = "Ricota y Nuez",
                emoji = "🌰",
                tagline = "Ricota magra fresca, nueces picadas y nuez moscada",
                colorHex = 0xFF1E3A8AL,
                isActive = true,
                sortOrder = 3
            )
        )

        val presetColorHexes: List<Long> = listOf(
            0xFFFACC15L, // Amarillo
            0xFF2563EBL, // Azul
            0xFF059669L, // Esmeralda
            0xFF1E3A8AL, // Azul Marino
            0xFFE11D48L, // Rojo Tomate
            0xFFF97316L, // Naranja Calabaza
            0xFF8B5CF6L, // Violeta Berenjena
            0xFF0EA5E9L  // Celeste
        )

        val presetEmojis: List<String> = listOf(
            "🥟", "🧀", "🥓", "🍅", "🌰", "🥬", "🍄", "🥩", "🎃", "🌿", "🍗", "🍤"
        )
    }
}

enum class PaymentMethod(val label: String, val emoji: String) {
    EFECTIVO("Efectivo", "💵"),
    TRANSFERENCIA("Transferencia", "🏦"),
    TARJETA_MP("Tarjeta / MP", "💳"),
    OTRO("Otro", "📝");

    companion object {
        fun fromLabel(label: String?): PaymentMethod? {
            if (label.isNullOrBlank()) return null
            return entries.firstOrNull { it.label.equals(label.trim(), ignoreCase = true) }
        }
    }
}

@Serializable
data class Order(
    val id: String,
    val clientName: String,
    val clientPhone: String?,
    val flavors: Map<String, Int>,
    val totalUnits: Int,
    val unitPrice: Int = DEFAULT_UNIT_PRICE,
    val totalPrice: Int,
    val isPaid: Boolean,
    val paymentMethod: String?,
    val paymentDate: String?,
    val isDelivered: Boolean = false,
    val deliveredAt: String? = null,
    val notes: String?,
    val createdAt: String
) {
    fun quantityFor(flavorId: String): Int = flavors[flavorId] ?: 0
}

data class OrderStats(
    val totalOrders: Int = 0,
    val totalTrays: Int = 0,
    val paidOrders: Int = 0,
    val paidTrays: Int = 0,
    val paidAmount: Long = 0L,
    val pendingOrders: Int = 0,
    val pendingTrays: Int = 0,
    val pendingAmount: Long = 0L,
    val deliveredOrders: Int = 0,
    val totalAmount: Long = 0L,
    val traysByFlavor: Map<String, Int> = emptyMap(),
    val revenueByFlavor: Map<String, Long> = emptyMap(),
    val amountByPaymentMethod: Map<PaymentMethod, Long> = emptyMap(),
    val countByPaymentMethod: Map<PaymentMethod, Int> = emptyMap()
)

enum class OrderStatusFilter(val label: String) {
    ALL("Todos"),
    PAID("Pagados"),
    PENDING("Pendientes")
}

enum class DeliveryFilter(val label: String) {
    ALL("Todos"),
    DELIVERED("Entregados"),
    NOT_DELIVERED("Sin entregar")
}

object OrderValidators {
    private val validOrderIdRegex = Regex("^ORD-\\d{3,6}$")
    private val validFlavorIdRegex = Regex("^[a-z0-9_]{1,40}$")
    private val isoDateRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun isValidOrderId(id: String): Boolean {
        if (!validOrderIdRegex.matches(id)) return false
        val num = id.removePrefix("ORD-").toIntOrNull() ?: return false
        return num >= 1
    }

    fun sanitizeFlavorId(id: String): String? {
        val trimmed = id.trim()
        return trimmed.takeIf { validFlavorIdRegex.matches(it) }
    }

    fun isValidIsoDate(value: String?): Boolean {
        if (value.isNullOrBlank()) return false
        return isoDateRegex.matches(value.trim())
    }

    fun safeMultiply(units: Int, unitPrice: Int): Int {
        val cleanUnits = units.coerceIn(0, MAX_TRAYS_PER_ORDER).toLong()
        val cleanPrice = unitPrice.coerceIn(1, MAX_UNIT_PRICE).toLong()
        return (cleanUnits * cleanPrice).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    fun stripUnsafeControlChars(text: String, allowNewlines: Boolean = false): String = buildString(text.length) {
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val charCount = Character.charCount(cp)
            val isBidiControl = cp in 0x202A..0x202E ||
                cp in 0x2066..0x2069 ||
                cp == 0x200E ||
                cp == 0x200F ||
                cp == 0x061C
            val isDisallowedControl = when {
                cp == '\n'.code -> !allowNewlines
                Character.isISOControl(cp) -> true
                else -> isBidiControl
            }
            if (!isDisallowedControl) {
                appendCodePoint(cp)
            }
            i += charCount
        }
    }

    fun sanitizePhoneForDial(phone: String?): String {
        if (phone.isNullOrBlank()) return ""
        val trimmed = phone.trim()
        val beforeMmi = trimmed.substringBefore('*').substringBefore('#').trim()
        if (beforeMmi.isEmpty()) return ""
        val hasLeadingPlus = beforeMmi.startsWith("+")
        val digitsOnly = beforeMmi.filter { it.isDigit() }.take(20)
        if (digitsOnly.isEmpty()) return ""
        return if (hasLeadingPlus) "+$digitsOnly" else digitsOnly
    }
}

object Formatters {
    private val esArSymbols = DecimalFormatSymbols(Locale.forLanguageTag("es-AR")).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }

    fun formatCurrency(amount: Int): String = formatCurrency(amount.toLong())

    fun formatCurrency(amount: Long): String {
        val formatter = DecimalFormat("#,##0", esArSymbols)
        return "$${formatter.format(amount)}"
    }

    fun todayIsoDate(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date())
    }

    fun nowIsoTimestamp(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date())
    }

    fun parseIsoDateToUtcMillis(isoDate: String?): Long? {
        if (isoDate.isNullOrBlank()) return null
        val datePart = isoDate.trim().take(10)
        if (!OrderValidators.isValidIsoDate(datePart)) return null
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = false
            }.parse(datePart)?.time
        }.getOrNull()
    }

    fun formatUtcMillisToIsoDate(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date(millis))
    }

    fun formatShortDate(isoString: String?): String {
        if (isoString.isNullOrBlank()) return ""
        return try {
            if (isoString.length >= 10) {
                val datePart = isoString.substring(0, 10)
                val parts = datePart.split("-")
                if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else isoString
            } else {
                isoString
            }
        } catch (_: Exception) {
            isoString
        }
    }
}
