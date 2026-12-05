package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.R
import com.example.domain.model.FlavorItem
import com.example.domain.model.Formatters
import com.example.domain.model.Order
import com.example.domain.model.OrderStats
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object PdfExporter {

    private const val PAGE_WIDTH = 595   // A4 points (72 dpi)
    private const val PAGE_HEIGHT = 842
    private const val TEMP_TTL_MS = 24L * 60L * 60L * 1000L

    private val colorNavyDark = Color.parseColor("#061426")
    private val colorNavyBlue = Color.parseColor("#1E3A8A")
    private val colorBlueSoft = Color.parseColor("#EFF6FF")
    private val colorBlueBorder = Color.parseColor("#DBEAFE")
    private val colorYellow = Color.parseColor("#FACC15")
    private val colorTextDark = Color.parseColor("#0A192F")
    private val colorTextMuted = Color.parseColor("#475569")
    private val colorPaidBg = Color.parseColor("#D1FAE5")
    private val colorPaidText = Color.parseColor("#064E3B")
    private val colorPendingBg = Color.parseColor("#FEF9C3")
    private val colorPendingText = Color.parseColor("#713F12")
    private val colorDivider = Color.parseColor("#CBD5E1")

    private fun getExportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        cleanupStaleExports(dir)
        return dir.canonicalFile
    }

    private fun cleanupStaleExports(dir: File) {
        val cutoff = System.currentTimeMillis() - TEMP_TTL_MS
        runCatching {
            dir.listFiles()?.forEach { file ->
                if (file.isFile && file.lastModified() < cutoff) {
                    file.delete()
                }
            }
        }
    }

    internal fun safeExportFile(context: Context, filename: String): File {
        val exportsDir = getExportsDir(context)
        val safeName = filename
            .replace("..", "_")
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trimStart('.')
            .ifBlank { "export_file" }
        val candidate = File(exportsDir, safeName).canonicalFile
        require(candidate.path.startsWith(exportsDir.path + File.separator)) {
            "Ruta de archivo de exportación no permitida"
        }
        return candidate
    }

    private fun loadLogoBitmap(context: Context): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, R.drawable.sorrentinos_logo, bounds)
            var sampleSize = 1
            val targetPx = 160
            while (bounds.outWidth / sampleSize > targetPx || bounds.outHeight / sampleSize > targetPx) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeResource(context.resources, R.drawable.sorrentinos_logo, opts)
        }.getOrNull()
    }

    fun generateOrderTicketPdf(context: Context, order: Order, flavors: List<FlavorItem>): File {
        val pdf = PdfDocument()
        val logo = loadLogoBitmap(context)
        try {
            drawOrderTicketPages(pdf, logo, order, flavors)
            val safeOrderId = order.id.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "SIN_ID" }
            val outFile = safeExportFile(context, "Pedido_$safeOrderId.pdf")
            FileOutputStream(outFile).use { pdf.writeTo(it) }
            return outFile
        } finally {
            logo?.recycle()
            pdf.close()
        }
    }

    private fun drawOrderTicketPages(
        pdf: PdfDocument,
        logo: Bitmap?,
        order: Order,
        flavors: List<FlavorItem>
    ) {
        val margin = 36f
        val footerTopY = PAGE_HEIGHT - margin - 44f
        val maxContentY = footerTopY - 16f
        val flavorLookup = flavors.associateBy { it.id }

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas

        val linePaint = Paint().apply {
            color = colorDivider
            strokeWidth = 1f
        }
        val rowSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextMuted
            textSize = 10f
        }
        val cardFill = Paint().apply { color = colorBlueSoft }
        val cardStroke = Paint().apply {
            color = colorBlueBorder
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextMuted
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextDark
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val normalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextDark
            textSize = 12f
        }

        fun drawTicketFooter(c: Canvas, currentPage: Int) {
            c.drawLine(margin, footerTopY, PAGE_WIDTH - margin, footerTopY, linePaint)
            if (logo != null) {
                c.drawBitmap(logo, null, RectF(margin, footerTopY + 8f, margin + 28f, footerTopY + 36f), null)
            }
            c.drawText(
                "Control de Pedidos — Pastas y Sorrentinos Artesanales",
                margin + 36f,
                footerTopY + 26f,
                rowSubPaint
            )
            if (currentPage > 1) {
                val pPaint = Paint(rowSubPaint).apply { textAlign = Paint.Align.RIGHT }
                c.drawText("Pág. $currentPage", PAGE_WIDTH - margin, footerTopY + 26f, pPaint)
            }
        }

        fun drawTicketHeader(c: Canvas, isContinuation: Boolean): Float {
            c.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), Paint().apply { color = Color.WHITE })
            val headerRect = RectF(margin, margin, PAGE_WIDTH - margin, margin + 96f)
            c.drawRoundRect(headerRect, 14f, 14f, Paint().apply { color = colorNavyDark })
            c.drawRect(margin + 12f, margin + 92f, PAGE_WIDTH - margin - 12f, margin + 98f, Paint().apply { color = colorYellow })

            if (logo != null) {
                c.drawBitmap(logo, null, RectF(margin + 16f, margin + 16f, margin + 80f, margin + 80f), null)
            }
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorYellow
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val idBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 15f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            val dateTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.LTGRAY
                textSize = 10f
                textAlign = Paint.Align.RIGHT
            }

            c.drawText("CONTROL DE PEDIDOS", margin + 94f, margin + 42f, titlePaint)
            val subText = if (isContinuation) {
                "PEDIDO OFICIAL (CONT.) • PASTAS Y SORRENTINOS"
            } else {
                "PEDIDO OFICIAL • PASTAS Y SORRENTINOS ARTESANALES"
            }
            c.drawText(subText, margin + 94f, margin + 62f, subtitlePaint)
            c.drawText(order.id, PAGE_WIDTH - margin - 18f, margin + 42f, idBadgePaint)
            c.drawText("Fecha: ${Formatters.formatShortDate(order.createdAt)}", PAGE_WIDTH - margin - 18f, margin + 62f, dateTextPaint)
            return margin + 124f
        }

        fun drawItemsTableHeader(c: Canvas, topY: Float): Float {
            val tableHeaderRect = RectF(margin, topY, PAGE_WIDTH - margin, topY + 32f)
            c.drawRoundRect(tableHeaderRect, 8f, 8f, Paint().apply { color = colorNavyBlue })

            val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val thRight = Paint(thPaint).apply { textAlign = Paint.Align.RIGHT }

            c.drawText("VARIEDAD DE SORRENTINOS", margin + 14f, topY + 20f, thPaint)
            c.drawText("BANDEJAS", PAGE_WIDTH - margin - 160f, topY + 20f, thRight)
            c.drawText("UNIT.", PAGE_WIDTH - margin - 90f, topY + 20f, thRight)
            c.drawText("SUBTOTAL", PAGE_WIDTH - margin - 14f, topY + 20f, thRight)
            return topY + 40f
        }

        fun startNextPage(withTableHeader: Boolean): Float {
            drawTicketFooter(canvas, pageNum)
            pdf.finishPage(page)
            pageNum++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            canvas = page.canvas
            val headerEndY = drawTicketHeader(canvas, isContinuation = true)
            return if (withTableHeader) drawItemsTableHeader(canvas, headerEndY) else headerEndY
        }

        var y = drawTicketHeader(canvas, isContinuation = false)

        // Client Card
        val clientRect = RectF(margin, y, PAGE_WIDTH - margin, y + 78f)
        canvas.drawRoundRect(clientRect, 12f, 12f, cardFill)
        canvas.drawRoundRect(clientRect, 12f, 12f, cardStroke)

        canvas.drawText("CLIENTE", margin + 16f, y + 22f, labelPaint)
        canvas.drawText(order.clientName.take(36), margin + 16f, y + 42f, valuePaint)
        val phoneDisplay = order.clientPhone?.takeIf { it.isNotBlank() } ?: "Sin teléfono registrado"
        canvas.drawText("Tel: ${phoneDisplay.take(30)}", margin + 16f, y + 62f, normalPaint)

        val statusRect = RectF(PAGE_WIDTH - margin - 150f, y + 18f, PAGE_WIDTH - margin - 16f, y + 54f)
        val statusFill = Paint().apply { color = if (order.isPaid) colorPaidBg else colorPendingBg }
        canvas.drawRoundRect(statusRect, 18f, 18f, statusFill)
        val statusTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (order.isPaid) colorPaidText else colorPendingText
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(if (order.isPaid) "PAGADO" else "PENDIENTE", statusRect.centerX(), statusRect.centerY() + 4f, statusTextPaint)

        y += 102f
        y = drawItemsTableHeader(canvas, y)

        val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextDark
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rowRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTextDark
            textSize = 12.5f
            textAlign = Paint.Align.RIGHT
        }

        order.flavors.forEach { (flavorId, qty) ->
            if (qty > 0) {
                if (y + 42f > maxContentY) {
                    y = startNextPage(withTableHeader = true)
                }
                val flavor = flavorLookup[flavorId]
                val name = (flavor?.let { "${it.emoji}  ${it.displayName}" } ?: "🥟  $flavorId").take(34)
                val tagline = flavor?.tagline.orEmpty().take(54)
                canvas.drawText(name, margin + 14f, y + 14f, rowPaint)
                if (tagline.isNotBlank()) {
                    canvas.drawText(tagline, margin + 14f, y + 29f, rowSubPaint)
                }
                canvas.drawText(qty.toString(), PAGE_WIDTH - margin - 160f, y + 18f, rowRightPaint)
                canvas.drawText(Formatters.formatCurrency(order.unitPrice), PAGE_WIDTH - margin - 90f, y + 18f, rowRightPaint)
                canvas.drawText(
                    Formatters.formatCurrency(qty.toLong() * order.unitPrice.toLong()),
                    PAGE_WIDTH - margin - 14f,
                    y + 18f,
                    Paint(rowRightPaint).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
                )
                y += 42f
                canvas.drawLine(margin + 8f, y - 4f, PAGE_WIDTH - margin - 8f, y - 4f, linePaint)
            }
        }

        y += 14f

        // Check space for Totals Box + Payment/Delivery details
        if (y + 130f > maxContentY) {
            y = startNextPage(withTableHeader = false)
        }

        val totalBox = RectF(margin, y, PAGE_WIDTH - margin, y + 66f)
        canvas.drawRoundRect(totalBox, 12f, 12f, Paint().apply { color = colorNavyDark })

        val totalLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val totalSubLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.LTGRAY
            textSize = 10.5f
        }
        val totalAmountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorYellow
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }

        canvas.drawText("TOTAL DEL PEDIDO", margin + 18f, y + 27f, totalLabelPaint)
        canvas.drawText(
            "${order.totalUnits} ${if (order.totalUnits == 1) "bandeja" else "bandejas"} × ${Formatters.formatCurrency(order.unitPrice)}",
            margin + 18f,
            y + 47f,
            totalSubLabelPaint
        )
        canvas.drawText(
            Formatters.formatCurrency(order.totalPrice),
            PAGE_WIDTH - margin - 18f,
            y + 42f,
            totalAmountPaint
        )

        y += 88f

        if (order.isPaid) {
            val method = order.paymentMethod ?: "Efectivo"
            val pDate = Formatters.formatShortDate(order.paymentDate)
            canvas.drawText("Detalle de Pago: Abonado vía $method el $pDate", margin + 6f, y, normalPaint)
        } else {
            canvas.drawText("Detalle de Pago: Pendiente de cobro.", margin + 6f, y, normalPaint)
        }
        y += 20f

        val deliveryText = if (order.isDelivered) {
            "Entrega: Entregado ${order.deliveredAt?.let { "(${Formatters.formatShortDate(it)})" } ?: ""}"
        } else {
            "Entrega: Pendiente de entrega"
        }
        canvas.drawText(deliveryText, margin + 6f, y, normalPaint)
        y += 22f

        if (!order.notes.isNullOrBlank()) {
            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorTextDark
                textSize = 11.5f
            }
            val notesMaxWidth = (PAGE_WIDTH - margin * 2 - 24f).toInt().coerceAtLeast(100)
            val layout = StaticLayout.Builder.obtain(
                order.notes.take(500),
                0,
                order.notes.take(500).length,
                textPaint,
                notesMaxWidth
            )
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2f, 1.0f)
                .build()
            val boxHeight = (layout.height + 24f).coerceAtLeast(46f)
            if (y + 28f + boxHeight > maxContentY) {
                y = startNextPage(withTableHeader = false)
            }
            canvas.drawText("Observaciones:", margin + 6f, y + 6f, labelPaint)
            y += 20f
            val notesRect = RectF(margin, y, PAGE_WIDTH - margin, y + boxHeight)
            canvas.drawRoundRect(notesRect, 10f, 10f, cardFill)
            canvas.save()
            canvas.translate(margin + 12f, y + 12f)
            layout.draw(canvas)
            canvas.restore()
        }

        drawTicketFooter(canvas, pageNum)
        pdf.finishPage(page)
    }

    fun generateReportPdf(
        context: Context,
        orders: List<Order>,
        flavors: List<FlavorItem>,
        stats: OrderStats
    ): File {
        val pdf = PdfDocument()
        val logo = loadLogoBitmap(context)
        try {
            val flavorLookup = flavors.associateBy { it.id }
            var pageNum = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            var canvas = page.canvas

            val margin = 32f
            var y = margin

            fun drawHeader(c: Canvas, title: String) {
                c.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), Paint().apply { color = Color.WHITE })
                val rect = RectF(margin, margin, PAGE_WIDTH - margin, margin + 68f)
                c.drawRoundRect(rect, 12f, 12f, Paint().apply { color = colorNavyDark })
                if (logo != null) {
                    c.drawBitmap(logo, null, RectF(margin + 12f, margin + 12f, margin + 56f, margin + 56f), null)
                }
                val tPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 15f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val sPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorYellow
                    textSize = 10f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                c.drawText(title, margin + 68f, margin + 32f, tPaint)
                c.drawText(
                    "Control de Pedidos • Generado: ${Formatters.formatShortDate(Formatters.todayIsoDate())}",
                    margin + 68f,
                    margin + 50f,
                    sPaint
                )
            }

            fun drawTableHeader(c: Canvas, topY: Float) {
                c.drawRoundRect(
                    RectF(margin, topY, PAGE_WIDTH - margin, topY + 24f),
                    6f,
                    6f,
                    Paint().apply { color = colorNavyBlue }
                )
                val th = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 9.5f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                c.drawText("PEDIDO", margin + 8f, topY + 16f, th)
                c.drawText("CLIENTE", margin + 62f, topY + 16f, th)
                c.drawText("DETALLE", margin + 195f, topY + 16f, th)
                c.drawText("BAND.", margin + 355f, topY + 16f, th)
                c.drawText("TOTAL", margin + 398f, topY + 16f, th)
                c.drawText("ESTADO", margin + 458f, topY + 16f, th)
            }

            drawHeader(canvas, "REPORTE GENERAL DE PEDIDOS")
            y = margin + 84f

            // KPI Summary Row
            val kpiWidth = (PAGE_WIDTH - margin * 2 - 24f) / 4f
            val kpis = listOf(
                Triple("PEDIDOS", "${stats.totalOrders} (${stats.totalTrays} band.)", colorBlueSoft),
                Triple("RECAUDADO", Formatters.formatCurrency(stats.paidAmount), colorPaidBg),
                Triple("PENDIENTE", Formatters.formatCurrency(stats.pendingAmount), colorPendingBg),
                Triple("ENTREGADOS", "${stats.deliveredOrders} de ${stats.totalOrders}", colorBlueSoft)
            )
            kpis.forEachIndexed { idx, (label, value, bgColor) ->
                val left = margin + idx * (kpiWidth + 8f)
                val rect = RectF(left, y, left + kpiWidth, y + 54f)
                canvas.drawRoundRect(rect, 8f, 8f, Paint().apply { color = bgColor })
                canvas.save()
                canvas.clipRect(rect)
                canvas.drawText(
                    label,
                    left + 8f,
                    y + 18f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = colorTextMuted
                        textSize = 9f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                )
                val kpiValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorTextDark
                    textSize = if (value.length > 11) 9.5f else 11.5f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                canvas.drawText(value, left + 8f, y + 39f, kpiValuePaint)
                canvas.restore()
            }
            y += 70f

            // Dynamic Flavor Production Summary
            canvas.drawText(
                "PRODUCCIÓN POR VARIEDAD (${stats.totalTrays} BANDEJAS TOTALES)",
                margin,
                y,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorNavyBlue
                    textSize = 11f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
            )
            y += 12f
            val activeOrUsed = flavors.filter { !it.isArchived || (stats.traysByFlavor[it.id] ?: 0) > 0 }
            val colW = (PAGE_WIDTH - margin * 2) / 2f
            val rowPairs = activeOrUsed.chunked(2)
            val prodPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorTextDark
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val prodBgPaint = Paint().apply { color = colorBlueSoft }
            var pairIdx = 0
            while (pairIdx < rowPairs.size) {
                val maxRowsThisPage = (((PAGE_HEIGHT - 56f) - y - 20f) / 26f).toInt()
                if (maxRowsThisPage <= 0) {
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                    canvas = page.canvas
                    drawHeader(canvas, "REPORTE DE PRODUCCIÓN (PÁG. $pageNum)")
                    y = margin + 84f
                    continue
                }
                val endIdx = (pairIdx + maxRowsThisPage).coerceAtMost(rowPairs.size)
                val slice = rowPairs.subList(pairIdx, endIdx)
                val sliceHeight = 20f + slice.size * 26f
                val prodRect = RectF(margin, y, PAGE_WIDTH - margin, y + sliceHeight)
                canvas.drawRoundRect(prodRect, 8f, 8f, prodBgPaint)
                slice.forEachIndexed { localRow, pair ->
                    pair.forEachIndexed { col, flavor ->
                        val x = margin + 12f + col * colW
                        val fy = y + 24f + localRow * 26f
                        val trays = stats.traysByFlavor[flavor.id] ?: 0
                        val rev = stats.revenueByFlavor[flavor.id] ?: 0L
                        canvas.drawText(
                            "${flavor.emoji} ${flavor.displayName.take(18)}: $trays band. (${Formatters.formatCurrency(rev)})",
                            x,
                            fy,
                            prodPaint
                        )
                    }
                }
                y += sliceHeight + 16f
                pairIdx = endIdx
            }
            y += 4f

            if (y + 56f > PAGE_HEIGHT - 40f) {
                pdf.finishPage(page)
                pageNum++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                canvas = page.canvas
                drawHeader(canvas, "REPORTE DE PEDIDOS (PÁG. $pageNum)")
                y = margin + 84f
            }

            drawTableHeader(canvas, y)
            y += 30f

            val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorTextDark
                textSize = 9f
            }
            val boldCellPaint = Paint(cellPaint).apply {
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val linePaint = Paint().apply { color = colorDivider; strokeWidth = 0.8f }

            orders.forEach { order ->
                if (y > PAGE_HEIGHT - 56f) {
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                    canvas = page.canvas
                    drawHeader(canvas, "REPORTE DE PEDIDOS (PÁG. $pageNum)")
                    y = margin + 84f
                    drawTableHeader(canvas, y)
                    y += 30f
                }

                canvas.drawText(order.id, margin + 8f, y + 12f, boldCellPaint)
                canvas.drawText(order.clientName.take(20), margin + 62f, y + 12f, cellPaint)
                val summary = order.flavors.entries
                    .filter { it.value > 0 }
                    .joinToString(", ") { (id, qty) ->
                        val name = flavorLookup[id]?.displayName?.take(8) ?: id.take(8)
                        "$name:$qty"
                    }.take(26)
                canvas.drawText(summary, margin + 195f, y + 12f, cellPaint)
                canvas.drawText("${order.totalUnits}", margin + 362f, y + 12f, cellPaint)
                canvas.drawText(Formatters.formatCurrency(order.totalPrice), margin + 398f, y + 12f, boldCellPaint)
                val statusStr = buildString {
                    append(if (order.isPaid) "PAG" else "PEN")
                    if (order.isDelivered) append(" • ENT")
                }
                val stPaint = Paint(boldCellPaint).apply {
                    color = if (order.isPaid) colorPaidText else colorPendingText
                }
                canvas.drawText(statusStr, margin + 458f, y + 12f, stPaint)
                y += 22f
                canvas.drawLine(margin, y, PAGE_WIDTH - margin, y, linePaint)
                y += 4f
            }

            pdf.finishPage(page)
            val outFile = safeExportFile(context, "Control_Pedidos_Reporte_${Formatters.todayIsoDate()}.pdf")
            FileOutputStream(outFile).use { pdf.writeTo(it) }
            return outFile
        } finally {
            logo?.recycle()
            pdf.close()
        }
    }

    fun printPdfFile(context: Context, pdfFile: File, jobName: String): Boolean {
        val activity = context as? android.app.Activity ?: return false
        if (activity.isFinishing || activity.isDestroyed) return false
        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return false
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        return runCatching {
            printManager.print(jobName, adapter, PrintAttributes.Builder().build())
            true
        }.getOrDefault(false)
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun buildWhatsAppOrderText(order: Order, flavors: List<FlavorItem>): String {
        val lookup = flavors.associateBy { it.id }
        val sb = StringBuilder()
        sb.appendLine("🥟 *CONTROL DE PEDIDOS*")
        sb.appendLine("📋 *Pedido ${order.id}*")
        sb.appendLine("👤 Cliente: *${order.clientName}*")
        if (!order.clientPhone.isNullOrBlank()) {
            sb.appendLine("📱 Tel: ${order.clientPhone}")
        }
        sb.appendLine("━━━━━━━━━━━━━━━━━━")
        order.flavors.forEach { (flavorId, qty) ->
            if (qty > 0) {
                val item = lookup[flavorId]
                val label = item?.let { "${it.emoji} ${it.displayName}" } ?: "🥟 $flavorId"
                sb.appendLine("$label: *$qty* ${if (qty == 1) "bandeja" else "bandejas"} (${Formatters.formatCurrency(qty.toLong() * order.unitPrice.toLong())})")
            }
        }
        sb.appendLine("━━━━━━━━━━━━━━━━━━")
        sb.appendLine("📦 Total bandejas: *${order.totalUnits}*")
        sb.appendLine("💰 *TOTAL: ${Formatters.formatCurrency(order.totalPrice)}*")
        if (order.isPaid) {
            sb.appendLine("✅ Pago: *PAGADO* (${order.paymentMethod ?: "Efectivo"} • ${Formatters.formatShortDate(order.paymentDate)})")
        } else {
            sb.appendLine("⏳ Pago: *PENDIENTE DE PAGO*")
        }
        if (order.isDelivered) {
            sb.appendLine("🚚 Entrega: *ENTREGADO*")
        }
        if (!order.notes.isNullOrBlank()) {
            sb.appendLine("📝 Obs: ${order.notes}")
        }
        sb.append("¡Gracias por tu pedido!")
        return sb.toString()
    }

    fun shareOrderText(context: Context, order: Order, flavors: List<FlavorItem>): Boolean {
        return runCatching {
            val text = buildWhatsAppOrderText(order, flavors)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                putExtra(Intent.EXTRA_SUBJECT, "Pedido ${order.id} - Control de Pedidos")
            }
            val chooser = Intent.createChooser(intent, "Compartir pedido ${order.id}").apply {
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }
}
