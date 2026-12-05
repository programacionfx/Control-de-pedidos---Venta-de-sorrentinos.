package com.example.export

import android.content.Context
import com.example.domain.model.FlavorItem
import com.example.domain.model.Formatters
import com.example.domain.model.Order
import com.example.domain.model.OrderStats
import com.example.domain.model.PaymentMethod
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Generates a valid Office Open XML (.xlsx) workbook with 2 worksheets:
 * 1) "Pedidos" (detailed orders table + totals, dynamic flavor columns, delivery status)
 * 2) "Resumen Producción" (KPIs, varieties breakdown, payment methods breakdown)
 */
object ExcelExporter {

    private const val TEMP_TTL_MS = 24L * 60L * 60L * 1000L

    fun generateTempWorkbook(
        context: Context,
        orders: List<Order>,
        flavors: List<FlavorItem>,
        stats: OrderStats
    ): File {
        val dir = File(context.cacheDir, "exports").apply {
            if (!exists()) mkdirs()
            val cutoff = System.currentTimeMillis() - TEMP_TTL_MS
            runCatching {
                listFiles()?.forEach { f -> if (f.isFile && f.lastModified() < cutoff) f.delete() }
            }
        }
        val file = File(dir, "Control_Pedidos_${Formatters.todayIsoDate()}.xlsx")
        FileOutputStream(file).use { out ->
            writeWorkbook(out, orders, flavors, stats)
        }
        return file
    }

    fun writeWorkbook(
        outputStream: OutputStream,
        orders: List<Order>,
        flavors: List<FlavorItem>,
        stats: OrderStats
    ) {
        val activeOrUsedFlavors = resolveReportFlavors(orders, flavors)
        ZipOutputStream(outputStream).use { zip ->
            fun putEntry(path: String, content: String) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }

            putEntry("[Content_Types].xml", contentTypesXml())
            putEntry("_rels/.rels", rootRelsXml())
            putEntry("xl/workbook.xml", workbookXml())
            putEntry("xl/_rels/workbook.xml.rels", workbookRelsXml())
            putEntry("xl/styles.xml", stylesXml())
            putEntry("xl/worksheets/sheet1.xml", ordersSheetXml(orders, activeOrUsedFlavors, stats))
            putEntry("xl/worksheets/sheet2.xml", summarySheetXml(activeOrUsedFlavors, stats))
        }
    }

    private fun resolveReportFlavors(orders: List<Order>, flavors: List<FlavorItem>): List<FlavorItem> {
        val usedIds = orders.flatMap { it.flavors.keys }.toSet()
        val known = flavors.filter { (!it.isArchived && it.isActive) || usedIds.contains(it.id) }.toMutableList()
        val knownIds = known.map { it.id }.toSet()
        usedIds.filterNot { knownIds.contains(it) }.forEach { extraId ->
            known.add(
                FlavorItem(
                    id = extraId,
                    displayName = extraId,
                    emoji = "🥟",
                    tagline = "",
                    colorHex = 0xFF1E3A8AL,
                    isActive = false
                )
            )
        }
        return known
    }

    private fun contentTypesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
          <Default Extension="rels" ContentType="application/vnd.openxmlformats-officedocument.relationships+xml"/>
          <Default Extension="xml" ContentType="application/xml"/>
          <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
          <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
          <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
          <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
        </Types>
    """.trimIndent()

    private fun rootRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
        </Relationships>
    """.trimIndent()

    private fun workbookXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                  xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
          <sheets>
            <sheet name="Pedidos" sheetId="1" r:id="rId1"/>
            <sheet name="Resumen Producción" sheetId="2" r:id="rId2"/>
          </sheets>
        </workbook>
    """.trimIndent()

    private fun workbookRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
          <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
          <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
        </Relationships>
    """.trimIndent()

    private fun stylesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
          <numFmts count="1">
            <numFmt numFmtId="164" formatCode="&quot;$&quot;#,##0"/>
          </numFmts>
          <fonts count="5">
            <font><sz val="11"/><name val="Calibri"/></font>
            <font><b/><sz val="14"/><color rgb="FF061426"/><name val="Calibri"/></font>
            <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
            <font><b/><sz val="11"/><color rgb="FF064E3B"/><name val="Calibri"/></font>
            <font><b/><sz val="11"/><color rgb="FF713F12"/><name val="Calibri"/></font>
          </fonts>
          <fills count="6">
            <fill><patternFill patternType="none"/></fill>
            <fill><patternFill patternType="gray125"/></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FF091F3A"/></patternFill></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FFFEF9C3"/></patternFill></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FFD1FAE5"/></patternFill></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FFEFF6FF"/></patternFill></fill>
          </fills>
          <borders count="2">
            <border><left/><right/><top/><bottom/><diagonal/></border>
            <border>
              <left style="thin"><color rgb="FFCBD5E1"/></left>
              <right style="thin"><color rgb="FFCBD5E1"/></right>
              <top style="thin"><color rgb="FFCBD5E1"/></top>
              <bottom style="thin"><color rgb="FFCBD5E1"/></bottom>
              <diagonal/>
            </border>
          </borders>
          <cellStyleXfs count="1">
            <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
          </cellStyleXfs>
          <cellXfs count="8">
            <xf numFmtId="0" fontId="0" fillId="0" borderId="1" applyBorder="1"/>
            <xf numFmtId="0" fontId="1" fillId="0" borderId="0" applyFont="1"/>
            <xf numFmtId="0" fontId="2" fillId="2" borderId="1" applyFont="1" applyFill="1" applyBorder="1"/>
            <xf numFmtId="0" fontId="1" fillId="3" borderId="1" applyFont="1" applyFill="1" applyBorder="1"/>
            <xf numFmtId="164" fontId="0" fillId="0" borderId="1" applyNumberFormat="1" applyBorder="1"/>
            <xf numFmtId="164" fontId="1" fillId="3" borderId="1" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1"/>
            <xf numFmtId="0" fontId="3" fillId="4" borderId="1" applyFont="1" applyFill="1" applyBorder="1"/>
            <xf numFmtId="0" fontId="4" fillId="3" borderId="1" applyFont="1" applyFill="1" applyBorder="1"/>
          </cellXfs>
        </styleSheet>
    """.trimIndent()

    private fun ordersSheetXml(
        orders: List<Order>,
        flavors: List<FlavorItem>,
        stats: OrderStats
    ): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")

        val headers = mutableListOf("Pedido", "Fecha", "Cliente", "Teléfono")
        flavors.forEach { headers.add(it.displayName) }
        headers.addAll(
            listOf(
                "Total Bandejas",
                "Precio Bandeja",
                "Total ($)",
                "Pago",
                "Medio de Pago",
                "Fecha de Pago",
                "Entrega",
                "Observaciones"
            )
        )

        sb.append("""<cols>""")
        headers.forEachIndexed { idx, h ->
            val width = when (idx) {
                0 -> 12
                1 -> 14
                2 -> 24
                3 -> 16
                headers.lastIndex -> 28
                else -> (h.length + 5).coerceAtLeast(13)
            }
            sb.append("""<col min="${idx + 1}" max="${idx + 1}" width="$width" customWidth="1"/>""")
        }
        sb.append("""</cols>""")
        sb.append("""<sheetData>""")

        sb.append(rowXml(1, listOf(strCell("A1", "CONTROL DE PEDIDOS — PASTAS Y SORRENTINOS ARTESANALES", 1))))
        sb.append(rowXml(2, headers.mapIndexed { idx, h -> strCell(cellRef(idx, 2), h, 2) }))

        orders.forEachIndexed { i, order ->
            val r = i + 3
            val statusStyle = if (order.isPaid) 6 else 7
            val statusLabel = if (order.isPaid) "PAGADO" else "PENDIENTE"
            val deliveryLabel = if (order.isDelivered) "ENTREGADO" else "SIN ENTREGAR"
            val deliveryStyle = if (order.isDelivered) 6 else 0

            val cells = mutableListOf<String>()
            var col = 0
            cells.add(strCell(cellRef(col++, r), order.id, 0))
            cells.add(strCell(cellRef(col++, r), Formatters.formatShortDate(order.createdAt), 0))
            cells.add(strCell(cellRef(col++, r), order.clientName, 0))
            cells.add(strCell(cellRef(col++, r), order.clientPhone ?: "", 0))
            flavors.forEach { flavor ->
                cells.add(numCell(cellRef(col++, r), order.quantityFor(flavor.id), 0))
            }
            cells.add(numCell(cellRef(col++, r), order.totalUnits, 0))
            cells.add(numCell(cellRef(col++, r), order.unitPrice, 4))
            cells.add(numCell(cellRef(col++, r), order.totalPrice, 4))
            cells.add(strCell(cellRef(col++, r), statusLabel, statusStyle))
            cells.add(strCell(cellRef(col++, r), order.paymentMethod ?: "", 0))
            cells.add(strCell(cellRef(col++, r), Formatters.formatShortDate(order.paymentDate), 0))
            cells.add(strCell(cellRef(col++, r), deliveryLabel, deliveryStyle))
            cells.add(strCell(cellRef(col, r), order.notes ?: "", 0))
            sb.append(rowXml(r, cells))
        }

        val tr = orders.size + 3
        val totalCells = mutableListOf<String>()
        var tCol = 0
        totalCells.add(strCell(cellRef(tCol++, tr), "TOTALES", 3))
        totalCells.add(strCell(cellRef(tCol++, tr), "${orders.size} pedidos", 3))
        totalCells.add(strCell(cellRef(tCol++, tr), "", 3))
        totalCells.add(strCell(cellRef(tCol++, tr), "", 3))
        flavors.forEach { flavor ->
            totalCells.add(numCell(cellRef(tCol++, tr), stats.traysByFlavor[flavor.id] ?: 0, 3))
        }
        totalCells.add(numCell(cellRef(tCol++, tr), stats.totalTrays, 3))
        totalCells.add(strCell(cellRef(tCol++, tr), "", 3))
        totalCells.add(numCell(cellRef(tCol++, tr), stats.totalAmount, 5))
        totalCells.add(strCell(cellRef(tCol++, tr), "", 3))
        totalCells.add(strCell(cellRef(tCol++, tr), "", 3))
        totalCells.add(strCell(cellRef(tCol++, tr), "", 3))
        totalCells.add(strCell(cellRef(tCol++, tr), "${stats.deliveredOrders} ent.", 3))
        totalCells.add(strCell(cellRef(tCol, tr), "", 3))
        sb.append(rowXml(tr, totalCells))

        sb.append("""</sheetData></worksheet>""")
        return sb.toString()
    }

    private fun summarySheetXml(flavors: List<FlavorItem>, stats: OrderStats): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.append("""<cols><col min="1" max="1" width="32" customWidth="1"/><col min="2" max="2" width="16" customWidth="1"/><col min="3" max="3" width="18" customWidth="1"/></cols>""")
        sb.append("""<sheetData>""")

        sb.append(rowXml(1, listOf(strCell("A1", "RESUMEN DE CAMPAÑA Y PRODUCCIÓN — CONTROL DE PEDIDOS", 1))))

        sb.append(rowXml(3, listOf(strCell("A3", "INDICADOR GENERAL", 2), strCell("B3", "CANTIDAD", 2), strCell("C3", "MONTO ($)", 2))))
        sb.append(rowXml(4, listOf(strCell("A4", "Pedidos Totales", 0), numCell("B4", stats.totalOrders, 0), numCell("C4", stats.totalAmount, 4))))
        sb.append(rowXml(5, listOf(strCell("A5", "Pedidos Pagados", 6), numCell("B5", stats.paidOrders, 6), numCell("C5", stats.paidAmount, 4))))
        sb.append(rowXml(6, listOf(strCell("A6", "Pedidos Pendientes", 7), numCell("B6", stats.pendingOrders, 7), numCell("C6", stats.pendingAmount, 4))))
        sb.append(rowXml(7, listOf(strCell("A7", "Pedidos Entregados", 0), numCell("B7", stats.deliveredOrders, 0), strCell("C7", "", 0))))
        sb.append(rowXml(8, listOf(strCell("A8", "Total Bandejas Vendidas", 3), numCell("B8", stats.totalTrays, 3), numCell("C8", stats.totalAmount, 5))))

        sb.append(rowXml(10, listOf(strCell("A10", "PRODUCCIÓN POR VARIEDAD", 2), strCell("B10", "BANDEJAS", 2), strCell("C10", "SUBTOTAL ($)", 2))))
        flavors.forEachIndexed { idx, flavor ->
            val r = 11 + idx
            val trays = stats.traysByFlavor[flavor.id] ?: 0
            val revenue = stats.revenueByFlavor[flavor.id] ?: 0L
            sb.append(rowXml(r, listOf(
                strCell("A$r", "${flavor.emoji} ${flavor.displayName}", 0),
                numCell("B$r", trays, 0),
                numCell("C$r", revenue, 4)
            )))
        }
        val totalFlavorRow = 11 + flavors.size
        sb.append(rowXml(totalFlavorRow, listOf(
            strCell("A$totalFlavorRow", "TOTAL PRODUCCIÓN", 3),
            numCell("B$totalFlavorRow", stats.totalTrays, 3),
            numCell("C$totalFlavorRow", stats.totalAmount, 5)
        )))

        val payStart = totalFlavorRow + 2
        sb.append(rowXml(payStart, listOf(strCell("A$payStart", "RECAUDACIÓN POR MEDIO DE PAGO", 2), strCell("B$payStart", "PEDIDOS", 2), strCell("C$payStart", "MONTO ($)", 2))))
        PaymentMethod.entries.forEachIndexed { idx, method ->
            val r = payStart + 1 + idx
            val count = stats.countByPaymentMethod[method] ?: 0
            val amount = stats.amountByPaymentMethod[method] ?: 0L
            sb.append(rowXml(r, listOf(
                strCell("A$r", "${method.emoji} ${method.label}", 0),
                numCell("B$r", count, 0),
                numCell("C$r", amount, 4)
            )))
        }

        sb.append("""</sheetData></worksheet>""")
        return sb.toString()
    }

    private fun rowXml(rowNum: Int, cells: List<String>): String =
        "<row r=\"$rowNum\">${cells.joinToString("")}</row>"

    private fun strCell(ref: String, value: String, styleIndex: Int, guardFormula: Boolean = true): String {
        val safeValue = if (guardFormula) sanitizeFormulaCell(value) else value
        return "<c r=\"$ref\" s=\"$styleIndex\" t=\"inlineStr\"><is><t>${escapeXml(safeValue)}</t></is></c>"
    }

    fun sanitizeFormulaCell(value: String): String {
        if (value.isEmpty()) return value
        val first = value.first()
        val trimmedFirst = value.trimStart().firstOrNull()
        val isDangerousPrefix = first == '=' || first == '@' || first == '\t' || first == '\r' || first == '\n' ||
            trimmedFirst == '=' || trimmedFirst == '@' ||
            ((first == '+' || first == '-') && value.drop(1).any { !it.isDigit() && it != ' ' && it != '-' && it != '(' && it != ')' })
        return if (isDangerousPrefix) "'$value" else value
    }

    private fun numCell(ref: String, value: Int, styleIndex: Int): String =
        "<c r=\"$ref\" s=\"$styleIndex\"><v>$value</v></c>"

    private fun numCell(ref: String, value: Long, styleIndex: Int): String =
        "<c r=\"$ref\" s=\"$styleIndex\"><v>$value</v></c>"

    private fun cellRef(colIndex: Int, rowNum: Int): String {
        var idx = colIndex
        val sb = StringBuilder()
        while (idx >= 0) {
            sb.insert(0, ('A' + (idx % 26)))
            idx = (idx / 26) - 1
        }
        return "$sb$rowNum"
    }

    fun escapeXml(input: String): String = buildString(input.length) {
        var i = 0
        while (i < input.length) {
            val cp = input.codePointAt(i)
            val charCount = Character.charCount(cp)
            when (cp) {
                '&'.code -> append("&amp;")
                '<'.code -> append("&lt;")
                '>'.code -> append("&gt;")
                '"'.code -> append("&quot;")
                '\''.code -> append("&apos;")
                0x9, 0xA, 0xD -> appendCodePoint(cp)
                else -> {
                    val isValidXmlChar = (cp in 0x20..0xD7FF && cp != 0x7F) ||
                        (cp in 0xE000..0xFFFD) ||
                        (cp in 0x10000..0x10FFFF)
                    if (isValidXmlChar) {
                        appendCodePoint(cp)
                    }
                }
            }
            i += charCount
        }
    }
}
