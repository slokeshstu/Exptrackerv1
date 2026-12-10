package com.expensetracker.autofetch.data.local

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import com.expensetracker.autofetch.model.KhataEntryEntity
import com.expensetracker.autofetch.model.KhataEntryType
import com.expensetracker.autofetch.ui.viewmodel.KhataCustomerSummary
import com.expensetracker.autofetch.ui.viewmodel.KhatabookUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ExportedPdfResult(
    val cacheFile: File,
    val fileName: String,
    val savedToDownloads: Boolean,
    val downloadsLocationNote: String
)

object KhatabookPdfExporter {

    private const val PAGE_WIDTH = 595   // A4 width in points
    private const val PAGE_HEIGHT = 842  // A4 height in points
    private const val MARGIN_X = 28f
    private const val CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN_X

    private val COLOR_BLUE_DARK = Color.parseColor("#1E3A8A")
    private val COLOR_BG_LIGHT = Color.parseColor("#F8FAFC")
    private val COLOR_ROW_ALT = Color.parseColor("#F1F5F9")
    private val COLOR_BORDER = Color.parseColor("#CBD5E1")
    private val COLOR_TEXT_DARK = Color.parseColor("#0F172A")
    private val COLOR_TEXT_GRAY = Color.parseColor("#475569")
    private val COLOR_RED = Color.parseColor("#DC2626")
    private val COLOR_RED_BG = Color.parseColor("#FEF2F2")
    private val COLOR_GREEN = Color.parseColor("#059669")
    private val COLOR_GREEN_BG = Color.parseColor("#ECFDF5")

    private data class LedgerPdfRow(
        val dateText: String,
        val detailLines: List<String>,
        val gaveText: String,
        val gotText: String,
        val balanceText: String,
        val entryType: KhataEntryType,
        val netAfter: Double
    )

    private data class BillAppendixItem(
        val partyName: String,
        val entry: KhataEntryEntity,
        val billFile: File
    )

    suspend fun exportPartyStatementPdf(
        context: Context,
        summary: KhataCustomerSummary,
        entries: List<KhataEntryEntity>,
        ownerName: String = "",
        saveCopyToDownloads: Boolean = true
    ): ExportedPdfResult = withContext(Dispatchers.IO) {
        val currencyFmt = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
            maximumFractionDigits = 0
        }
        val dateTimeFmt = SimpleDateFormat("dd MMM yy, hh:mm a", Locale.getDefault())
        val generatedFmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())

        val chronological = entries.sortedWith(
            compareBy<KhataEntryEntity> { it.timestamp }.thenBy { it.id }
        )

        var running = 0.0
        val rows = chronological.map { entry ->
            running += if (entry.type == KhataEntryType.GAVE) entry.amount else -entry.amount
            val billFile = KhataBillAttachmentHelper.resolveBillFile(entry.billUri)
            val detailParts = buildString {
                if (entry.note.isNotBlank()) {
                    append(entry.note.trim())
                } else {
                    append(entry.type.label)
                }
                if (billFile != null) {
                    append(" • [Bill attached]")
                }
            }
            val balText = when {
                running > 0.01 -> "${currencyFmt.format(running)} Get"
                running < -0.01 -> "${currencyFmt.format(-running)} Give"
                else -> "₹0 Settled"
            }
            LedgerPdfRow(
                dateText = dateTimeFmt.format(Date(entry.timestamp)),
                detailLines = wrapText(detailParts, 26),
                gaveText = if (entry.type == KhataEntryType.GAVE) currencyFmt.format(entry.amount) else "-",
                gotText = if (entry.type == KhataEntryType.GOT) currencyFmt.format(entry.amount) else "-",
                balanceText = balText,
                entryType = entry.type,
                netAfter = running
            )
        }

        val doc = PdfDocument()
        try {
            val customer = summary.customer
            val titleOwner = ownerName.takeIf { it.isNotBlank() }?.let { "$it • " } ?: ""
            val generatedStr = "Generated on ${generatedFmt.format(Date())}"

            var pageNumber = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            var canvas = page.canvas

            // Page 1 Header Banner
            var y = drawHeaderBanner(
                canvas = canvas,
                title = "${titleOwner}Handy Book Cashflow",
                subtitle = "Account Statement: ${customer.name} (${customer.partyType.label})" +
                    if (customer.phoneNumber.isNotBlank()) " • ${customer.phoneNumber}" else "",
                rightNote = generatedStr
            )

            // Party Summary Box
            y = drawPartySummaryCard(
                canvas = canvas,
                startY = y + 12f,
                entryCount = entries.size,
                totalGave = summary.totalGave,
                totalGot = summary.totalGot,
                netBalance = summary.netBalance,
                currencyFmt = currencyFmt
            )

            y += 14f
            y = drawPartyTableHeader(canvas, y)

            val footerLimitY = PAGE_HEIGHT - 44f

            if (rows.isEmpty()) {
                val pEmpty = createPaint(COLOR_TEXT_GRAY, 11f)
                canvas.drawText("No ledger entries recorded for this party yet.", MARGIN_X + 10f, y + 24f, pEmpty)
                y += 38f
            } else {
                rows.forEachIndexed { idx, row ->
                    val rowHeight = maxOf(26f, 12f + row.detailLines.size * 12f)
                    if (y + rowHeight > footerLimitY) {
                        drawPageFooter(canvas, pageNumber)
                        doc.finishPage(page)

                        pageNumber++
                        page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                        canvas = page.canvas
                        y = drawCompactContinuationHeader(canvas, "${customer.name} • Account Statement")
                        y += 8f
                        y = drawPartyTableHeader(canvas, y)
                    }
                    y = drawPartyTableRow(canvas, y, rowHeight, idx, row)
                }

                // Totals Row
                val totalsHeight = 28f
                if (y + totalsHeight > footerLimitY) {
                    drawPageFooter(canvas, pageNumber)
                    doc.finishPage(page)

                    pageNumber++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas
                    y = drawCompactContinuationHeader(canvas, "${customer.name} • Account Statement")
                    y += 8f
                }
                drawPartyTotalsRow(
                    canvas = canvas,
                    y = y,
                    rowHeight = totalsHeight,
                    totalGave = summary.totalGave,
                    totalGot = summary.totalGot,
                    netBalance = summary.netBalance,
                    currencyFmt = currencyFmt
                )
            }

            drawPageFooter(canvas, pageNumber)
            doc.finishPage(page)

            // Append attached bill images / PDF pages
            val partyBillItems = chronological.mapNotNull { entry ->
                KhataBillAttachmentHelper.resolveBillFile(entry.billUri)?.let { file ->
                    BillAppendixItem(
                        partyName = customer.name,
                        entry = entry,
                        billFile = file
                    )
                }
            }
            if (partyBillItems.isNotEmpty()) {
                pageNumber = appendBillAppendixPages(
                    doc = doc,
                    lastPageNumber = pageNumber,
                    headerTitle = "${customer.name} • Attached Bills",
                    items = partyBillItems,
                    dateTimeFmt = dateTimeFmt,
                    currencyFmt = currencyFmt
                )
            }

            val baos = ByteArrayOutputStream()
            doc.writeTo(baos)
            val pdfBytes = baos.toByteArray()

            val safeParty = customer.name
                .replace(Regex("[^A-Za-z0-9_-]+"), "_")
                .trim('_')
                .ifBlank { "Party" }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val fileName = "Cashflow_${safeParty}_$stamp.pdf"
            val cacheFile = File(context.cacheDir, fileName)
            cacheFile.writeBytes(pdfBytes)

            val saved = if (saveCopyToDownloads) {
                savePdfToDownloadsFolder(context, fileName, pdfBytes)
            } else {
                false to ""
            }

            ExportedPdfResult(
                cacheFile = cacheFile,
                fileName = fileName,
                savedToDownloads = saved.first,
                downloadsLocationNote = saved.second
            )
        } finally {
            doc.close()
        }
    }

    suspend fun exportAllPartiesReportPdf(
        context: Context,
        state: KhatabookUiState,
        ownerName: String = "",
        saveCopyToDownloads: Boolean = true
    ): ExportedPdfResult = withContext(Dispatchers.IO) {
        val currencyFmt = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
            maximumFractionDigits = 0
        }
        val dateOnlyFmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        val dateTimeFmt = SimpleDateFormat("dd MMM yy, hh:mm a", Locale.getDefault())
        val generatedFmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())

        val customerNameById = state.customers.associate { it.customer.id to it.customer.name }
        val allBillItems = state.allEntries
            .sortedWith(compareBy<KhataEntryEntity> { it.timestamp }.thenBy { it.id })
            .mapNotNull { entry ->
                KhataBillAttachmentHelper.resolveBillFile(entry.billUri)?.let { file ->
                    BillAppendixItem(
                        partyName = customerNameById[entry.customerId] ?: "Party #${entry.customerId}",
                        entry = entry,
                        billFile = file
                    )
                }
            }

        val doc = PdfDocument()
        try {
            val titleOwner = ownerName.takeIf { it.isNotBlank() }?.let { "$it • " } ?: ""
            var pageNumber = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            var canvas = page.canvas

            val billNote = if (allBillItems.isNotEmpty()) " • ${allBillItems.size} bill(s) attached" else ""
            var y = drawHeaderBanner(
                canvas = canvas,
                title = "${titleOwner}Handy Book Cashflow",
                subtitle = "All Parties Balance Report (${state.customers.size} accounts$billNote)",
                rightNote = "Generated on ${generatedFmt.format(Date())}"
            )

            val net = state.totalYouWillGet - state.totalYouWillGive
            y = drawPartySummaryCard(
                canvas = canvas,
                startY = y + 12f,
                entryCount = state.allEntries.size,
                totalGave = state.totalYouWillGive,
                totalGot = state.totalYouWillGet,
                netBalance = net,
                currencyFmt = currencyFmt,
                gaveLabel = "Total You'll Give",
                gotLabel = "Total You'll Get",
                countLabel = "Total Entries"
            )

            y += 14f
            y = drawAllPartiesTableHeader(canvas, y)

            val footerLimitY = PAGE_HEIGHT - 44f
            if (state.customers.isEmpty()) {
                val pEmpty = createPaint(COLOR_TEXT_GRAY, 11f)
                canvas.drawText("No customer or supplier accounts recorded yet.", MARGIN_X + 10f, y + 24f, pEmpty)
            } else {
                state.customers.forEachIndexed { idx, summary ->
                    val rowHeight = 28f
                    if (y + rowHeight > footerLimitY) {
                        drawPageFooter(canvas, pageNumber)
                        doc.finishPage(page)

                        pageNumber++
                        page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                        canvas = page.canvas
                        y = drawCompactContinuationHeader(canvas, "Cashflow • All Parties Report")
                        y += 8f
                        y = drawAllPartiesTableHeader(canvas, y)
                    }
                    y = drawAllPartiesRow(canvas, y, rowHeight, idx, summary, currencyFmt, dateOnlyFmt)
                }
            }

            drawPageFooter(canvas, pageNumber)
            doc.finishPage(page)

            if (allBillItems.isNotEmpty()) {
                pageNumber = appendBillAppendixPages(
                    doc = doc,
                    lastPageNumber = pageNumber,
                    headerTitle = "Cashflow • Attached Bills",
                    items = allBillItems,
                    dateTimeFmt = dateTimeFmt,
                    currencyFmt = currencyFmt
                )
            }

            val baos = ByteArrayOutputStream()
            doc.writeTo(baos)
            val pdfBytes = baos.toByteArray()

            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val fileName = "Cashflow_AllParties_$stamp.pdf"
            val cacheFile = File(context.cacheDir, fileName)
            cacheFile.writeBytes(pdfBytes)

            val saved = if (saveCopyToDownloads) {
                savePdfToDownloadsFolder(context, fileName, pdfBytes)
            } else {
                false to ""
            }

            ExportedPdfResult(
                cacheFile = cacheFile,
                fileName = fileName,
                savedToDownloads = saved.first,
                downloadsLocationNote = saved.second
            )
        } finally {
            doc.close()
        }
    }

    private fun drawHeaderBanner(
        canvas: Canvas,
        title: String,
        subtitle: String,
        rightNote: String
    ): Float {
        val bannerHeight = 76f
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BLUE_DARK }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), bannerHeight, bgPaint)

        val titlePaint = createPaint(Color.WHITE, 17f, bold = true)
        val subPaint = createPaint(Color.parseColor("#DBEAFE"), 11f)
        val rightPaint = createPaint(Color.parseColor("#BFDBFE"), 9.5f).apply {
            textAlign = Paint.Align.RIGHT
        }

        canvas.drawText(title, MARGIN_X, 30f, titlePaint)
        canvas.drawText(subtitle, MARGIN_X, 50f, subPaint)
        canvas.drawText(rightNote, PAGE_WIDTH - MARGIN_X, 30f, rightPaint)
        return bannerHeight
    }

    private fun drawCompactContinuationHeader(canvas: Canvas, title: String): Float {
        val h = 38f
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BLUE_DARK }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), h, bgPaint)
        val titlePaint = createPaint(Color.WHITE, 12f, bold = true)
        canvas.drawText(title, MARGIN_X, 24f, titlePaint)
        return h
    }

    private fun drawPartySummaryCard(
        canvas: Canvas,
        startY: Float,
        entryCount: Int,
        totalGave: Double,
        totalGot: Double,
        netBalance: Double,
        currencyFmt: NumberFormat,
        gaveLabel: String = "Total You Gave (-)",
        gotLabel: String = "Total You Got (+)",
        countLabel: String = "Entries"
    ): Float {
        val cardHeight = 56f
        val rect = RectF(MARGIN_X, startY, PAGE_WIDTH - MARGIN_X, startY + cardHeight)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BG_LIGHT }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRoundRect(rect, 8f, 8f, fillPaint)
        canvas.drawRoundRect(rect, 8f, 8f, strokePaint)

        val colW = CONTENT_WIDTH / 4f
        val labelPaint = createPaint(COLOR_TEXT_GRAY, 9.5f)
        val valPaint = createPaint(COLOR_TEXT_DARK, 13f, bold = true)

        // Divider lines
        for (i in 1..3) {
            val dx = MARGIN_X + colW * i
            canvas.drawLine(dx, startY + 10f, dx, startY + cardHeight - 10f, strokePaint)
        }

        // Col 1: Count
        canvas.drawText(countLabel, MARGIN_X + 12f, startY + 21f, labelPaint)
        canvas.drawText("$entryCount", MARGIN_X + 12f, startY + 41f, valPaint)

        // Col 2: Gave
        val redValPaint = createPaint(COLOR_RED, 13f, bold = true)
        canvas.drawText(gaveLabel, MARGIN_X + colW + 12f, startY + 21f, labelPaint)
        canvas.drawText(currencyFmt.format(totalGave), MARGIN_X + colW + 12f, startY + 41f, redValPaint)

        // Col 3: Got
        val greenValPaint = createPaint(COLOR_GREEN, 13f, bold = true)
        canvas.drawText(gotLabel, MARGIN_X + colW * 2 + 12f, startY + 21f, labelPaint)
        canvas.drawText(currencyFmt.format(totalGot), MARGIN_X + colW * 2 + 12f, startY + 41f, greenValPaint)

        // Col 4: Net
        val (netTitle, netValColor, netStr) = when {
            netBalance > 0.01 -> Triple("Net (You'll Get)", COLOR_GREEN, currencyFmt.format(netBalance))
            netBalance < -0.01 -> Triple("Net (You'll Give)", COLOR_RED, currencyFmt.format(-netBalance))
            else -> Triple("Net Balance", COLOR_TEXT_DARK, "₹0 Settled")
        }
        val netPaint = createPaint(netValColor, 13f, bold = true)
        canvas.drawText(netTitle, MARGIN_X + colW * 3 + 12f, startY + 21f, labelPaint)
        canvas.drawText(netStr, MARGIN_X + colW * 3 + 12f, startY + 41f, netPaint)

        return startY + cardHeight
    }

    // Column X boundaries for Party Statement Table (total width = 539f)
    // Date (108) | Details (165) | You Gave (86) | You Got (86) | Balance (94)
    private fun partyColBounds(): FloatArray = floatArrayOf(
        MARGIN_X,
        MARGIN_X + 108f,
        MARGIN_X + 273f,
        MARGIN_X + 359f,
        MARGIN_X + 445f,
        PAGE_WIDTH - MARGIN_X
    )

    private fun drawPartyTableHeader(canvas: Canvas, y: Float): Float {
        val h = 24f
        val bounds = partyColBounds()
        val bgPaint = Paint().apply { color = COLOR_ROW_ALT }
        canvas.drawRect(bounds[0], y, bounds[5], y + h, bgPaint)

        val borderPaint = Paint().apply { color = COLOR_BORDER; strokeWidth = 1f }
        canvas.drawLine(bounds[0], y, bounds[5], y, borderPaint)
        canvas.drawLine(bounds[0], y + h, bounds[5], y + h, borderPaint)

        val hGray = createPaint(COLOR_TEXT_GRAY, 9.5f, bold = true)
        val hRed = createPaint(COLOR_RED, 9.5f, bold = true).apply { textAlign = Paint.Align.RIGHT }
        val hGreen = createPaint(COLOR_GREEN, 9.5f, bold = true).apply { textAlign = Paint.Align.RIGHT }
        val hBal = createPaint(COLOR_TEXT_GRAY, 9.5f, bold = true).apply { textAlign = Paint.Align.RIGHT }

        canvas.drawText("DATE & TIME", bounds[0] + 6f, y + 15.5f, hGray)
        canvas.drawText("DETAILS / NOTE", bounds[1] + 6f, y + 15.5f, hGray)
        canvas.drawText("YOU GAVE", bounds[3] - 6f, y + 15.5f, hRed)
        canvas.drawText("YOU GOT", bounds[4] - 6f, y + 15.5f, hGreen)
        canvas.drawText("BALANCE", bounds[5] - 6f, y + 15.5f, hBal)
        return y + h
    }

    private fun drawPartyTableRow(
        canvas: Canvas,
        y: Float,
        rowHeight: Float,
        index: Int,
        row: LedgerPdfRow
    ): Float {
        val bounds = partyColBounds()
        if (index % 2 == 1) {
            val altPaint = Paint().apply { color = COLOR_BG_LIGHT }
            canvas.drawRect(bounds[0], y, bounds[5], y + rowHeight, altPaint)
        }
        // Subtle tint on Gave / Got cell matching Khatabook
        if (row.entryType == KhataEntryType.GAVE) {
            val p = Paint().apply { color = COLOR_RED_BG }
            canvas.drawRect(bounds[2] + 2f, y + 2f, bounds[3] - 2f, y + rowHeight - 2f, p)
        } else {
            val p = Paint().apply { color = COLOR_GREEN_BG }
            canvas.drawRect(bounds[3] + 2f, y + 2f, bounds[4] - 2f, y + rowHeight - 2f, p)
        }

        val borderPaint = Paint().apply { color = COLOR_ROW_ALT; strokeWidth = 0.8f }
        canvas.drawLine(bounds[0], y + rowHeight, bounds[5], y + rowHeight, borderPaint)

        val datePaint = createPaint(COLOR_TEXT_GRAY, 9f)
        val detailPaint = createPaint(COLOR_TEXT_DARK, 9.5f)
        val gavePaint = createPaint(COLOR_RED, 10f, bold = row.entryType == KhataEntryType.GAVE).apply {
            textAlign = Paint.Align.RIGHT
        }
        val gotPaint = createPaint(COLOR_GREEN, 10f, bold = row.entryType == KhataEntryType.GOT).apply {
            textAlign = Paint.Align.RIGHT
        }
        val balColor = when {
            row.netAfter > 0.01 -> COLOR_GREEN
            row.netAfter < -0.01 -> COLOR_RED
            else -> COLOR_TEXT_GRAY
        }
        val balPaint = createPaint(balColor, 9f, bold = true).apply {
            textAlign = Paint.Align.RIGHT
        }

        canvas.drawText(row.dateText, bounds[0] + 6f, y + 16f, datePaint)
        row.detailLines.forEachIndexed { lineIdx, line ->
            canvas.drawText(line, bounds[1] + 6f, y + 15f + lineIdx * 12f, detailPaint)
        }
        canvas.drawText(row.gaveText, bounds[3] - 6f, y + 16f, gavePaint)
        canvas.drawText(row.gotText, bounds[4] - 6f, y + 16f, gotPaint)
        canvas.drawText(row.balanceText, bounds[5] - 6f, y + 16f, balPaint)

        return y + rowHeight
    }

    private fun drawPartyTotalsRow(
        canvas: Canvas,
        y: Float,
        rowHeight: Float,
        totalGave: Double,
        totalGot: Double,
        netBalance: Double,
        currencyFmt: NumberFormat
    ) {
        val bounds = partyColBounds()
        val bgPaint = Paint().apply { color = COLOR_ROW_ALT }
        canvas.drawRect(bounds[0], y, bounds[5], y + rowHeight, bgPaint)

        val borderPaint = Paint().apply { color = COLOR_BORDER; strokeWidth = 1f }
        canvas.drawLine(bounds[0], y, bounds[5], y, borderPaint)
        canvas.drawLine(bounds[0], y + rowHeight, bounds[5], y + rowHeight, borderPaint)

        val boldDark = createPaint(COLOR_TEXT_DARK, 10f, bold = true)
        val boldRed = createPaint(COLOR_RED, 10f, bold = true).apply { textAlign = Paint.Align.RIGHT }
        val boldGreen = createPaint(COLOR_GREEN, 10f, bold = true).apply { textAlign = Paint.Align.RIGHT }
        val netLabel = when {
            netBalance > 0.01 -> "${currencyFmt.format(netBalance)} Get"
            netBalance < -0.01 -> "${currencyFmt.format(-netBalance)} Give"
            else -> "₹0 Settled"
        }
        val netColor = when {
            netBalance > 0.01 -> COLOR_GREEN
            netBalance < -0.01 -> COLOR_RED
            else -> COLOR_TEXT_DARK
        }
        val boldNet = createPaint(netColor, 10f, bold = true).apply { textAlign = Paint.Align.RIGHT }

        canvas.drawText("TOTAL", bounds[0] + 6f, y + 18f, boldDark)
        canvas.drawText(currencyFmt.format(totalGave), bounds[3] - 6f, y + 18f, boldRed)
        canvas.drawText(currencyFmt.format(totalGot), bounds[4] - 6f, y + 18f, boldGreen)
        canvas.drawText(netLabel, bounds[5] - 6f, y + 18f, boldNet)
    }

    // All Parties Report columns: Name (170) | Type (75) | Last Entry (90) | You Gave (66) | You Got (66) | Net Balance (72)
    private fun allPartiesColBounds(): FloatArray = floatArrayOf(
        MARGIN_X,
        MARGIN_X + 170f,
        MARGIN_X + 245f,
        MARGIN_X + 335f,
        MARGIN_X + 401f,
        MARGIN_X + 467f,
        PAGE_WIDTH - MARGIN_X
    )

    private fun drawAllPartiesTableHeader(canvas: Canvas, y: Float): Float {
        val h = 24f
        val b = allPartiesColBounds()
        canvas.drawRect(b[0], y, b[6], y + h, Paint().apply { color = COLOR_ROW_ALT })
        val border = Paint().apply { color = COLOR_BORDER; strokeWidth = 1f }
        canvas.drawLine(b[0], y, b[6], y, border)
        canvas.drawLine(b[0], y + h, b[6], y + h, border)

        val hGray = createPaint(COLOR_TEXT_GRAY, 9f, bold = true)
        val hRed = createPaint(COLOR_RED, 9f, bold = true).apply { textAlign = Paint.Align.RIGHT }
        val hGreen = createPaint(COLOR_GREEN, 9f, bold = true).apply { textAlign = Paint.Align.RIGHT }
        val hBal = createPaint(COLOR_TEXT_GRAY, 9f, bold = true).apply { textAlign = Paint.Align.RIGHT }

        canvas.drawText("PARTY NAME", b[0] + 6f, y + 15.5f, hGray)
        canvas.drawText("TYPE", b[1] + 6f, y + 15.5f, hGray)
        canvas.drawText("LAST ENTRY", b[2] + 6f, y + 15.5f, hGray)
        canvas.drawText("GAVE", b[4] - 6f, y + 15.5f, hRed)
        canvas.drawText("GOT", b[5] - 6f, y + 15.5f, hGreen)
        canvas.drawText("NET BAL", b[6] - 6f, y + 15.5f, hBal)
        return y + h
    }

    private fun drawAllPartiesRow(
        canvas: Canvas,
        y: Float,
        h: Float,
        index: Int,
        summary: KhataCustomerSummary,
        currencyFmt: NumberFormat,
        dateFmt: SimpleDateFormat
    ): Float {
        val b = allPartiesColBounds()
        if (index % 2 == 1) {
            canvas.drawRect(b[0], y, b[6], y + h, Paint().apply { color = COLOR_BG_LIGHT })
        }
        canvas.drawLine(b[0], y + h, b[6], y + h, Paint().apply { color = COLOR_ROW_ALT; strokeWidth = 0.8f })

        val darkPaint = createPaint(COLOR_TEXT_DARK, 9.5f, bold = true)
        val grayPaint = createPaint(COLOR_TEXT_GRAY, 9f)
        val redPaint = createPaint(COLOR_RED, 9.5f).apply { textAlign = Paint.Align.RIGHT }
        val greenPaint = createPaint(COLOR_GREEN, 9.5f).apply { textAlign = Paint.Align.RIGHT }

        val (netColor, netStr) = when {
            summary.netBalance > 0.01 -> COLOR_GREEN to "${currencyFmt.format(summary.netBalance)} Get"
            summary.netBalance < -0.01 -> COLOR_RED to "${currencyFmt.format(-summary.netBalance)} Give"
            else -> COLOR_TEXT_GRAY to "₹0"
        }
        val netPaint = createPaint(netColor, 9.5f, bold = true).apply { textAlign = Paint.Align.RIGHT }

        val nameTrunc = summary.customer.name.let { if (it.length > 26) it.take(25) + "…" else it }
        val lastDate = summary.lastEntry?.let { dateFmt.format(Date(it.timestamp)) } ?: "—"

        canvas.drawText(nameTrunc, b[0] + 6f, y + 18f, darkPaint)
        canvas.drawText(summary.customer.partyType.label, b[1] + 6f, y + 18f, grayPaint)
        canvas.drawText(lastDate, b[2] + 6f, y + 18f, grayPaint)
        canvas.drawText(currencyFmt.format(summary.totalGave), b[4] - 6f, y + 18f, redPaint)
        canvas.drawText(currencyFmt.format(summary.totalGot), b[5] - 6f, y + 18f, greenPaint)
        canvas.drawText(netStr, b[6] - 6f, y + 18f, netPaint)
        return y + h
    }

    private fun appendBillAppendixPages(
        doc: PdfDocument,
        lastPageNumber: Int,
        headerTitle: String,
        items: List<BillAppendixItem>,
        dateTimeFmt: SimpleDateFormat,
        currencyFmt: NumberFormat
    ): Int {
        var pageNumber = lastPageNumber
        for ((idx, item) in items.withIndex()) {
            val bitmaps = renderBillFileToBitmaps(item.billFile)
            if (bitmaps.isEmpty()) {
                pageNumber++
                val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                val canvas = page.canvas
                val y = drawCompactContinuationHeader(canvas, headerTitle)
                val infoY = drawBillMetaBox(canvas, y + 12f, idx + 1, items.size, item, dateTimeFmt, currencyFmt)
                val p = createPaint(COLOR_TEXT_GRAY, 11f)
                canvas.drawText("Bill file attached (${item.billFile.name}), preview unavailable.", MARGIN_X, infoY + 28f, p)
                drawPageFooter(canvas, pageNumber)
                doc.finishPage(page)
                continue
            }

            bitmaps.forEachIndexed { pageIdx, bmp ->
                pageNumber++
                val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                val canvas = page.canvas
                val y = drawCompactContinuationHeader(canvas, headerTitle)
                val metaTitleSuffix = if (bitmaps.size > 1) " (Page ${pageIdx + 1}/${bitmaps.size})" else ""
                val infoBottom = drawBillMetaBox(
                    canvas = canvas,
                    startY = y + 12f,
                    billIndex = idx + 1,
                    totalBills = items.size,
                    item = item,
                    dateTimeFmt = dateTimeFmt,
                    currencyFmt = currencyFmt,
                    suffix = metaTitleSuffix
                )

                val availTop = infoBottom + 12f
                val availBottom = PAGE_HEIGHT - 42f
                val availW = CONTENT_WIDTH
                val availH = (availBottom - availTop).coerceAtLeast(100f)

                val scale = minOf(availW / bmp.width.toFloat(), availH / bmp.height.toFloat())
                val drawW = bmp.width * scale
                val drawH = bmp.height * scale
                val left = MARGIN_X + (availW - drawW) / 2f
                val dest = RectF(left, availTop, left + drawW, availTop + drawH)

                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_BORDER
                    style = Paint.Style.STROKE
                    strokeWidth = 1f
                }
                canvas.drawBitmap(bmp, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
                canvas.drawRect(dest, borderPaint)
                bmp.recycle()

                drawPageFooter(canvas, pageNumber)
                doc.finishPage(page)
            }
        }
        return pageNumber
    }

    private fun drawBillMetaBox(
        canvas: Canvas,
        startY: Float,
        billIndex: Int,
        totalBills: Int,
        item: BillAppendixItem,
        dateTimeFmt: SimpleDateFormat,
        currencyFmt: NumberFormat,
        suffix: String = ""
    ): Float {
        val boxHeight = 46f
        val rect = RectF(MARGIN_X, startY, PAGE_WIDTH - MARGIN_X, startY + boxHeight)
        canvas.drawRoundRect(rect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BG_LIGHT })
        canvas.drawRoundRect(
            rect,
            8f,
            8f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BORDER
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
        )

        val titlePaint = createPaint(COLOR_TEXT_DARK, 10.5f, bold = true)
        val subPaint = createPaint(COLOR_TEXT_GRAY, 9.5f)
        val amtColor = if (item.entry.type == KhataEntryType.GAVE) COLOR_RED else COLOR_GREEN
        val amtPaint = createPaint(amtColor, 11f, bold = true).apply { textAlign = Paint.Align.RIGHT }

        val title = "Bill $billIndex of $totalBills$suffix • ${item.partyName}"
        val notePart = item.entry.note.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
        val sub = "${dateTimeFmt.format(Date(item.entry.timestamp))}$notePart (${item.billFile.name})"
        val subTrim = if (sub.length > 76) sub.take(75) + "…" else sub

        canvas.drawText(title, MARGIN_X + 10f, startY + 18f, titlePaint)
        canvas.drawText(subTrim, MARGIN_X + 10f, startY + 35f, subPaint)
        canvas.drawText(
            "${item.entry.type.label}: ${currencyFmt.format(item.entry.amount)}",
            PAGE_WIDTH - MARGIN_X - 10f,
            startY + 26f,
            amtPaint
        )
        return startY + boxHeight
    }

    private fun renderBillFileToBitmaps(billFile: File): List<Bitmap> {
        return try {
            if (KhataBillAttachmentHelper.isPdfBill(billFile)) {
                val out = mutableListOf<Bitmap>()
                ParcelFileDescriptor.open(billFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val maxPages = minOf(renderer.pageCount, 5)
                        val targetW = 1000
                        for (i in 0 until maxPages) {
                            renderer.openPage(i).use { page ->
                                val targetH = ((targetW.toFloat() / page.width.toFloat()) * page.height)
                                    .toInt()
                                    .coerceAtLeast(1)
                                val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                                Canvas(bmp).drawColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                out += bmp
                            }
                        }
                    }
                }
                out
            } else {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(billFile.absolutePath, opts)
                val maxDim = 1400
                var sample = 1
                while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) {
                    sample *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                val raw = BitmapFactory.decodeFile(billFile.absolutePath, decodeOpts) ?: return emptyList()
                val rotated = applyExifOrientation(raw, billFile.absolutePath)
                if (rotated !== raw) raw.recycle()
                listOf(rotated)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap, path: String): Bitmap {
        return try {
            val exif = ExifInterface(path)
            val orientation = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
                else -> return bitmap
            }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (_: Exception) {
            bitmap
        }
    }

    private fun drawPageFooter(canvas: Canvas, pageNumber: Int) {
        val footerPaint = createPaint(COLOR_TEXT_GRAY, 9f)
        canvas.drawText("Handy Book • Cashflow Statement", MARGIN_X, PAGE_HEIGHT - 20f, footerPaint)
        val rightPaint = createPaint(COLOR_TEXT_GRAY, 9f).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Page $pageNumber", PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 20f, rightPaint)
    }

    private fun createPaint(color: Int, sizeSp: Float, bold: Boolean = false): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = sizeSp
            typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }

    private fun wrapText(text: String, maxCharsPerLine: Int): List<String> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return listOf("-")
        val words = trimmed.split(Regex("\\s+"))
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (w in words) {
            if (current.isEmpty()) {
                if (w.length <= maxCharsPerLine) {
                    current.append(w)
                } else {
                    lines += w.chunked(maxCharsPerLine)
                }
            } else if (current.length + 1 + w.length <= maxCharsPerLine) {
                current.append(' ').append(w)
            } else {
                lines += current.toString()
                current = StringBuilder()
                if (w.length <= maxCharsPerLine) {
                    current.append(w)
                } else {
                    lines += w.chunked(maxCharsPerLine)
                }
            }
        }
        if (current.isNotEmpty()) lines += current.toString()
        return lines.ifEmpty { listOf("-") }
    }

    suspend fun saveCachedPdfToDownloads(
        context: Context,
        fileName: String,
        cacheFile: File
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (!cacheFile.exists()) return@withContext false to ""
        savePdfToDownloadsFolder(context, fileName, cacheFile.readBytes())
    }

    private fun savePdfToDownloadsFolder(
        context: Context,
        fileName: String,
        bytes: ByteArray
    ): Pair<Boolean, String> {
        return try {
            val mimeType = "application/pdf"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    true to "Downloads/$fileName"
                } else {
                    false to ""
                }
            } else {
                @Suppress("DEPRECATION")
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!dir.exists()) dir.mkdirs()
                val outFile = File(dir, fileName)
                outFile.writeBytes(bytes)
                true to outFile.absolutePath
            }
        } catch (_: Exception) {
            false to ""
        }
    }
}
