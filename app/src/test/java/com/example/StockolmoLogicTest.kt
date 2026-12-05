package com.example

import com.example.data.repository.OrderRepository
import com.example.domain.model.DEFAULT_UNIT_PRICE
import com.example.domain.model.FlavorItem
import com.example.domain.model.Formatters
import com.example.domain.model.Order
import com.example.domain.model.PaymentMethod
import com.example.export.BackupSerializer
import com.example.export.ExcelExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class StockolmoLogicTest {

    private val defaultFlavors = FlavorItem.defaultFlavors

    private val sampleOrders = listOf(
        Order(
            id = "ORD-001",
            clientName = "Lucía Fernández",
            clientPhone = "099111222",
            flavors = mapOf("cuatro_quesos" to 2, "jamon_queso" to 3),
            totalUnits = 5,
            unitPrice = DEFAULT_UNIT_PRICE,
            totalPrice = 5 * DEFAULT_UNIT_PRICE,
            isPaid = true,
            paymentMethod = PaymentMethod.TRANSFERENCIA.label,
            paymentDate = "2026-11-26",
            isDelivered = true,
            deliveredAt = "2026-11-26",
            notes = "Sin sal",
            createdAt = "2026-11-26T10:00:00Z"
        ),
        Order(
            id = "ORD-002",
            clientName = "Martín Silva",
            clientPhone = null,
            flavors = mapOf("jamon_queso" to 1, "capresse" to 2, "ricota_nuez" to 1),
            totalUnits = 4,
            unitPrice = 300,
            totalPrice = 4 * 300,
            isPaid = false,
            paymentMethod = null,
            paymentDate = null,
            isDelivered = false,
            deliveredAt = null,
            notes = null,
            createdAt = "2026-11-26T11:00:00Z"
        )
    )

    @Test
    fun `order number starts at 001 and currency formats cleanly`() {
        assertEquals("ORD-001", OrderRepository.formatOrderNumber(1))
        assertEquals("ORD-012", OrderRepository.formatOrderNumber(12))
        assertEquals("$1.400", Formatters.formatCurrency(5 * DEFAULT_UNIT_PRICE))
    }

    @Test
    fun `stats calculation aggregates orders, dynamic flavors, delivery, and payment methods`() {
        val stats = OrderRepository.calculateStats(sampleOrders, defaultFlavors)
        assertEquals(2, stats.totalOrders)
        assertEquals(9, stats.totalTrays)
        assertEquals(2600L, stats.totalAmount)
        assertEquals(1, stats.paidOrders)
        assertEquals(1400L, stats.paidAmount)
        assertEquals(1, stats.pendingOrders)
        assertEquals(1200L, stats.pendingAmount)
        assertEquals(1, stats.deliveredOrders)
        assertEquals(2, stats.traysByFlavor["cuatro_quesos"])
        assertEquals(4, stats.traysByFlavor["jamon_queso"])
        assertEquals(2, stats.traysByFlavor["capresse"])
        assertEquals(1, stats.traysByFlavor["ricota_nuez"])
        assertEquals(1400L, stats.amountByPaymentMethod[PaymentMethod.TRANSFERENCIA])
    }

    @Test
    fun `backup json round trip preserves orders, flavors, and delivery state`() {
        val encoded = BackupSerializer.encodeBackup(sampleOrders, defaultFlavors)
        val decoded = BackupSerializer.decodeBackup(encoded).getOrThrow()
        assertEquals(2, decoded.orders.size)
        assertEquals(4, decoded.flavors.size)
        assertEquals("ORD-001", decoded.orders[0].id)
        assertTrue(decoded.orders[0].isDelivered)
        assertEquals(1400, decoded.orders[0].totalPrice)
        assertEquals(300, decoded.orders[1].unitPrice)
    }

    @Test
    fun `backup decoder strips path traversal id, rejects huge payloads, and survives malformed types`() {
        val malformedJson = """
            {
              "version": 2,
              "flavors": [
                {"id": "../bad", "displayName": "Bad"},
                {"id": "espinaca_queso", "displayName": "Espinaca", "emoji": "🥬", "tagline": "Fresco", "colorHex": 4280391411}
              ],
              "orders": [
                {
                  "id": "../../evil",
                  "clientName": "Ana",
                  "flavors": {"cuatro_quesos": 999999999, "bad_key!": 2, "jamon_queso": 3},
                  "unitPrice": "not_a_number",
                  "isPaid": "true",
                  "paymentDate": "not-a-date"
                },
                {
                  "id": "ORD-009",
                  "clientName": 12345,
                  "flavors": {"cuatro_quesos": 1}
                }
              ]
            }
        """.trimIndent()

        val decoded = BackupSerializer.decodeBackup(malformedJson).getOrThrow()
        assertEquals(1, decoded.flavors.size)
        assertEquals("espinaca_queso", decoded.flavors[0].id)
        assertEquals(1, decoded.orders.size)
        assertEquals("", decoded.orders[0].id) // Path traversal ID cleared for safe regeneration
        assertEquals(3, decoded.orders[0].totalUnits) // Huge/invalid quantities skipped
        assertEquals(3 * DEFAULT_UNIT_PRICE, decoded.orders[0].totalPrice)
        assertEquals(false, decoded.orders[0].isPaid)

        val oversized = "a".repeat(BackupSerializer.MAX_BACKUP_BYTES + 1)
        assertTrue(BackupSerializer.decodeBackup(oversized).isFailure)
    }

    @Test
    fun `xml escaping removes invalid XML 1_0 control chars and preserves emojis`() {
        val raw = "Cliente & <test>\u0000\u0008\u007F\uFFFF\n🥟 \"Hola\""
        val escaped = ExcelExporter.escapeXml(raw)
        assertEquals("Cliente &amp; &lt;test&gt;\n🥟 &quot;Hola&quot;", escaped)
    }

    @Test
    fun `utc date picker helpers round trip without day shift`() {
        val iso = "2026-11-26"
        val millis = Formatters.parseIsoDateToUtcMillis(iso)!!
        assertEquals(iso, Formatters.formatUtcMillisToIsoDate(millis))
    }

    @Test
    fun `phone dial sanitizer strips MMI and special characters while preserving plus and digits`() {
        assertEquals("+59899111222", com.example.domain.model.OrderValidators.sanitizePhoneForDial(" +598 (99) 111-222 *21# "))
        assertEquals("099111222", com.example.domain.model.OrderValidators.sanitizePhoneForDial("099 111-222"))
        assertEquals("", com.example.domain.model.OrderValidators.sanitizePhoneForDial("*#06#"))
    }

    @Test
    fun `excel formula guard neutralizes dangerous prefixes while preserving phone numbers`() {
        assertEquals("'=HYPERLINK(\"http://evil\")", ExcelExporter.sanitizeFormulaCell("=HYPERLINK(\"http://evil\")"))
        assertEquals("' =HYPERLINK(\"http://evil\")", ExcelExporter.sanitizeFormulaCell(" =HYPERLINK(\"http://evil\")"))
        assertEquals("'\n=1+1", ExcelExporter.sanitizeFormulaCell("\n=1+1"))
        assertEquals("'@SUM(A1)", ExcelExporter.sanitizeFormulaCell("@SUM(A1)"))
        assertEquals("'+cmd", ExcelExporter.sanitizeFormulaCell("+cmd"))
        assertEquals("+598 99 111-222", ExcelExporter.sanitizeFormulaCell("+598 99 111-222"))
    }

    @Test
    fun `backup decoder deduplicates flavors and normalizes invalid createdAt timestamps`() {
        val dupFlavorsJson = """
            {
              "version": 2,
              "flavors": [
                {"id": "capresse", "displayName": "Capresse 1"},
                {"id": "capresse", "displayName": "Capresse 2"}
              ],
              "orders": [
                {"clientName": "Luis", "flavors": {"capresse": 1}, "createdAt": "bad-timestamp"}
              ]
            }
        """.trimIndent()
        val decoded = BackupSerializer.decodeBackup(dupFlavorsJson).getOrThrow()
        assertEquals(1, decoded.flavors.size)
        assertEquals("Capresse 1", decoded.flavors[0].displayName)
        assertEquals(1, decoded.orders.size)
        assertTrue(com.example.domain.model.OrderValidators.isValidIsoDate(decoded.orders[0].createdAt.substring(0, 10)))
    }

    @Test
    fun `excel exporter produces valid xlsx zip with two worksheets`() {
        val stats = OrderRepository.calculateStats(sampleOrders, defaultFlavors)
        val out = ByteArrayOutputStream()
        ExcelExporter.writeWorkbook(out, sampleOrders, defaultFlavors, stats)

        val entries = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                entries.add(entry.name)
                entry = zip.nextEntry
            }
        }
        assertTrue(entries.contains("xl/workbook.xml"))
        assertTrue(entries.contains("xl/worksheets/sheet1.xml"))
        assertTrue(entries.contains("xl/worksheets/sheet2.xml"))
        assertTrue(entries.contains("xl/styles.xml"))
    }

    @Test
    fun `order id validator rejects ORD-000 and accepts ORD-001`() {
        assertTrue(!com.example.domain.model.OrderValidators.isValidOrderId("ORD-000"))
        assertTrue(com.example.domain.model.OrderValidators.isValidOrderId("ORD-001"))
    }

    @Test
    fun `unicode control sanitizer strips bidi overrides while keeping emojis and optional newlines`() {
        val dirty = "\u202EMaría\u0007 \u2066Pérez\u2069 🧑‍🍳\nLínea 2"
        assertEquals(
            "María Pérez 🧑‍🍳Línea 2",
            com.example.domain.model.OrderValidators.stripUnsafeControlChars(dirty, allowNewlines = false)
        )
        assertEquals(
            "María Pérez 🧑‍🍳\nLínea 2",
            com.example.domain.model.OrderValidators.stripUnsafeControlChars(dirty, allowNewlines = true)
        )
    }

    @Test
    fun `backup integrity sha256 flags tampered json payloads`() {
        val encoded = BackupSerializer.encodeBackup(sampleOrders, defaultFlavors)
        val untampered = BackupSerializer.decodeBackup(encoded).getOrThrow()
        assertTrue(!untampered.hasIntegrityWarning)

        val tamperedJson = encoded.replace("Lucía Fernández", "Nombre Editado")
        val tampered = BackupSerializer.decodeBackup(tamperedJson).getOrThrow()
        assertTrue(tampered.hasIntegrityWarning)
    }

    @Test
    fun `database key manager aes-gcm envelope detects tampering`() {
        val keyGen = javax.crypto.KeyGenerator.getInstance("AES").apply { init(256) }
        val key = keyGen.generateKey()
        val secret = "a1b2c3d4".repeat(8).toByteArray(Charsets.US_ASCII)

        val envelope = com.example.data.local.DatabaseKeyManager.encryptEnvelope(secret, key)
        val decrypted = com.example.data.local.DatabaseKeyManager.decryptEnvelope(envelope, key)
        assertTrue(secret.contentEquals(decrypted))

        val tamperedEnvelope = envelope.copyOf().apply {
            this[lastIndex] = (this[lastIndex].toInt() xor 0xFF).toByte()
        }
        var failed = false
        try {
            com.example.data.local.DatabaseKeyManager.decryptEnvelope(tamperedEnvelope, key)
        } catch (_: javax.crypto.AEADBadTagException) {
            failed = true
        }
        assertTrue(failed)
    }
}
