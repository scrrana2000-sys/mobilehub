package com.example.utils

import android.content.ContentValues
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.RepairRecord
import com.example.data.ReceivedAmountEntity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

object PdfExporter {

    private data class DailySummaryRow(
        val date: String,
        val jobs: Int,
        val gross: Double,
        val parts: Double,
        val myProfit: Double,
        val withdrawn: Double,
        val balance: Double
    )

    private fun truncateText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var truncated = text
        while (truncated.isNotEmpty() && paint.measureText("$truncated...") > maxWidth) {
            truncated = truncated.dropLast(1)
        }
        return if (truncated.isEmpty()) "" else "$truncated..."
    }

    fun exportMonthPdf(
        context: Context,
        monthLabel: String,
        year: Int,
        records: List<RepairRecord>,
        receivedAmounts: List<ReceivedAmountEntity>,
        onComplete: (Uri?) -> Unit
    ) {
        val pdfDocument = PdfDocument()
        
        // A4 Landscape orientation: Width 842, Height 595
        val pageWidth = 842
        val pageHeight = 595
        var pageNumber = 1
        
        var pageBuilder = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber)
        var currentPage = pdfDocument.startPage(pageBuilder.create())
        var canvas = currentPage.canvas
        
        // Margin boundaries
        val startX = 40f
        val rightMargin = pageWidth - 40f
        var currentY = 40f
        
        // Format Currency Helper
        fun formatCurrency(amount: Double): String {
            return String.format(Locale.getDefault(), "₹%,.2f", amount)
        }

        // Styles & Paint Setup
        val paintMainHeader = Paint().apply {
            color = android.graphics.Color.parseColor("#1E3A8A") // Navy Primary
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val paintSubHeader = Paint().apply {
            color = android.graphics.Color.parseColor("#0F766E") // Teal Secondary
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val paintMetaLabel = Paint().apply {
            color = android.graphics.Color.parseColor("#475569") // Slate Gray
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val paintMetaValue = Paint().apply {
            color = android.graphics.Color.parseColor("#1E293B") // Dark Slate
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            isAntiAlias = true
        }
        val paintDayHeaderBg = Paint().apply {
            color = android.graphics.Color.parseColor("#F1F5F9") // Slate Gray light
            style = Paint.Style.FILL
        }
        val paintDayHeaderBorder = Paint().apply {
            color = android.graphics.Color.parseColor("#CBD5E1")
            strokeWidth = 1f
            style = Paint.Style.STROKE
        }
        val paintDayHeaderLabel = Paint().apply {
            color = android.graphics.Color.parseColor("#0F172A") // Slate 900
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val paintTableHeaderBg = Paint().apply {
            color = android.graphics.Color.parseColor("#E2E8F0")
            style = Paint.Style.FILL
        }
        val paintTableHeaderText = Paint().apply {
            color = android.graphics.Color.parseColor("#334155") // Slate 700
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val paintRowBgOdd = Paint().apply {
            color = android.graphics.Color.parseColor("#F8FAFC")
            style = Paint.Style.FILL
        }
        val paintRowBgEven = Paint().apply {
            color = android.graphics.Color.WHITE
            style = Paint.Style.FILL
        }
        val paintCellText = Paint().apply {
            color = android.graphics.Color.parseColor("#1E293B")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            isAntiAlias = true
        }
        val paintCellTextBold = Paint().apply {
            color = android.graphics.Color.parseColor("#1E293B")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val paintGridLine = Paint().apply {
            color = android.graphics.Color.parseColor("#E2E8F0")
            strokeWidth = 0.5f
            style = Paint.Style.STROKE
        }
        val paintFooter = Paint().apply {
            color = android.graphics.Color.parseColor("#94A3B8")
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            isAntiAlias = true
        }

        // Methods for page breaks
        fun startNewPage() {
            canvas.drawText("Page $pageNumber", pageWidth / 2f - 15f, pageHeight - 20f, paintFooter)
            pdfDocument.finishPage(currentPage)
            
            pageNumber++
            pageBuilder = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber)
            currentPage = pdfDocument.startPage(pageBuilder.create())
            canvas = currentPage.canvas
            
            // Clean Running Header
            currentY = 40f
            val paintHeaderLine = Paint().apply {
                color = android.graphics.Color.parseColor("#CBD5E1")
                strokeWidth = 1f
            }
            val paintRunningHeader = Paint().apply {
                color = android.graphics.Color.parseColor("#64748B")
                textSize = 8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                isAntiAlias = true
            }
            canvas.drawText("Mobile Repair Hub — Monthly Report ($monthLabel $year) — Page $pageNumber", 40f, currentY + 10f, paintRunningHeader)
            canvas.drawLine(40f, currentY + 15f, pageWidth - 40f, currentY + 15f, paintHeaderLine)
            currentY += 30f
        }

        fun ensureSpace(spaceNeeded: Float) {
            if (currentY + spaceNeeded > pageHeight - 45f) {
                startNewPage()
            }
        }

        // Create Header on first page
        canvas.drawText("Mobile Repair Hub", startX, currentY + 20f, paintMainHeader)
        canvas.drawText("MONTHLY BUSINESS REPORT", startX, currentY + 38f, paintSubHeader)
        
        val sdfDate = SimpleDateFormat("MMMM d, yyyy 'at' h:mm a", Locale.getDefault())
        val generatedDateStr = sdfDate.format(Date())
        val periodText = "Month: $monthLabel $year"
        val metaText = "Issued: $generatedDateStr"
        
        canvas.drawText(periodText, rightMargin - paintMetaLabel.measureText(periodText), currentY + 20f, paintMetaLabel)
        canvas.drawText(metaText, rightMargin - paintMetaValue.measureText(metaText), currentY + 38f, paintMetaValue)
        
        currentY += 48f
        val paintSeparator = Paint().apply {
            color = android.graphics.Color.parseColor("#1E3A8A")
            strokeWidth = 2f
        }
        canvas.drawLine(startX, currentY, rightMargin, currentY, paintSeparator)
        currentY += 25f

        // Obtain all unique dates that exist in records or received amounts for chronology
        val allDates = (records.map { it.date } + receivedAmounts.map { it.date }).distinct().sorted()

        // 1. DATED BREAKDOWN SECTION
        for (date in allDates) {
            val dayRecords = records.filter { it.date == date }
            val dayReceived = receivedAmounts.filter { it.date == date }
            
            val dayGross = dayRecords.sumOf { it.customerAmount }
            val dayParts = dayRecords.sumOf { it.wholesalerAmount }
            val dayNet = dayGross - dayParts
            val dayMyShare = dayNet / 2.0
            val dayWithdrawn = dayReceived.sumOf { it.amountReceived }
            val dayBalance = dayMyShare - dayWithdrawn

            // Measure height of this date block: Header (20) + Table header (16) + Rows + Margin (8) + Summary Cards (70) + Padding (20)
            val tableHeight = if (dayRecords.isNotEmpty()) 16f + (dayRecords.size * 16f) else 0f
            val blockHeight = 20f + tableHeight + 8f + 70f + 25f
            
            // If block is large and we aren't at page top, force page break before listing the block
            if (currentY + blockHeight > pageHeight - 45f && currentY > 100f) {
                startNewPage()
            } else {
                ensureSpace(20f + 20f) // Keep basic minimal padding checks safe
            }
            
            // Draw Date Header bar
            canvas.drawRect(startX, currentY, rightMargin, currentY + 20f, paintDayHeaderBg)
            canvas.drawRect(startX, currentY, rightMargin, currentY + 20f, paintDayHeaderBorder)
            canvas.drawText("DATE : $date", startX + 10f, currentY + 14f, paintDayHeaderLabel)
            
            currentY += 20f
            
            // Draw Sub-table of repair jobs for this day
            if (dayRecords.isNotEmpty()) {
                val rowHeight = 16f
                canvas.drawRect(startX, currentY, rightMargin, currentY + rowHeight, paintTableHeaderBg)
                
                // Column specs: index (30), model (200), problem (200), gross paid (110), part cost (110), profit (112) -> total 762
                val subColWidths = floatArrayOf(35f, 205f, 200f, 105f, 105f, 112f)
                val subColPositions = FloatArray(6)
                var currentSubX = startX
                for (i in subColWidths.indices) {
                    subColPositions[i] = currentSubX
                    currentSubX += subColWidths[i]
                }
                
                val headers = listOf("#", "Device / Model", "Problem Details", "Gross Received", "Part Cost", "My Profit (50%)")
                for (i in headers.indices) {
                    val alignRight = i >= 3
                    val posX = if (alignRight) {
                        subColPositions[i] + subColWidths[i] - 10f - paintTableHeaderText.measureText(headers[i])
                    } else {
                        subColPositions[i] + 10f
                    }
                    canvas.drawText(headers[i], posX, currentY + 11f, paintTableHeaderText)
                }
                
                currentY += rowHeight
                
                for ((index, item) in dayRecords.withIndex()) {
                    val rowPaintBg = if (index % 2 == 1) paintRowBgOdd else paintRowBgEven
                    canvas.drawRect(startX, currentY, rightMargin, currentY + rowHeight, rowPaintBg)
                    canvas.drawLine(startX, currentY + rowHeight, rightMargin, currentY + rowHeight, paintGridLine)
                    
                    // Col 0: Index
                    canvas.drawText((index + 1).toString(), subColPositions[0] + 10f, currentY + 11f, paintCellText)
                    
                    // Col 1: Model Name
                    val modelNameText = truncateText("${item.brand} ${item.modelName}", paintCellTextBold, subColWidths[1] - 15f)
                    canvas.drawText(modelNameText, subColPositions[1] + 10f, currentY + 11f, paintCellTextBold)
                    
                    // Col 2: Problem
                    val problemText = truncateText(item.problem, paintCellText, subColWidths[2] - 15f)
                    canvas.drawText(problemText, subColPositions[2] + 10f, currentY + 11f, paintCellText)
                    
                    // Col 3: Paid amount
                    val paidValStr = formatCurrency(item.customerAmount)
                    canvas.drawText(paidValStr, subColPositions[3] + subColWidths[3] - 10f - paintCellText.measureText(paidValStr), currentY + 11f, paintCellText)
                    
                    // Col 4: Cost amount
                    val costValStr = formatCurrency(item.wholesalerAmount)
                    canvas.drawText(costValStr, subColPositions[4] + subColWidths[4] - 10f - paintCellText.measureText(costValStr), currentY + 11f, paintCellText)
                    
                    // Col 5: Profit share
                    val profitValStr = formatCurrency(item.myProfit)
                    canvas.drawText(profitValStr, subColPositions[5] + subColWidths[5] - 10f - paintCellTextBold.measureText(profitValStr), currentY + 11f, paintCellTextBold)
                    
                    currentY += rowHeight
                }
            }
            
            currentY += 8f
            
            // Draw summary cards side-by-side
            val summaryBoxWidth = 240f
            val summaryBoxHeight = 70f
            val summaryBoxSpacing = 21f
            
            val x1 = startX
            val x2 = startX + summaryBoxWidth + summaryBoxSpacing
            val x3 = startX + (summaryBoxWidth * 2) + (summaryBoxSpacing * 2)
            
            val sBoxBgPaint = Paint().apply {
                color = android.graphics.Color.parseColor("#FAFAFA")
                style = Paint.Style.FILL
            }
            val sBoxBorderPaint = Paint().apply {
                color = android.graphics.Color.parseColor("#CBD5E1")
                strokeWidth = 0.5f
                style = Paint.Style.STROKE
            }
            val paintSLabel = Paint().apply {
                color = android.graphics.Color.parseColor("#475569") // Gray 600
                textSize = 7.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val paintSValue = Paint().apply {
                color = android.graphics.Color.parseColor("#0F172A") // Slate 900
                textSize = 9f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                isAntiAlias = true
            }
            val paintSValueBold = Paint().apply {
                color = android.graphics.Color.parseColor("#0F172A")
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            
            // Box 1: Daily Summary
            canvas.drawRect(x1, currentY, x1 + summaryBoxWidth, currentY + summaryBoxHeight, sBoxBgPaint)
            canvas.drawRect(x1, currentY, x1 + summaryBoxWidth, currentY + summaryBoxHeight, sBoxBorderPaint)
            
            canvas.drawText("DAILY SUMMARY", x1 + 8f, currentY + 12f, paintSLabel)
            canvas.drawLine(x1, currentY + 16f, x1 + summaryBoxWidth, currentY + 16f, paintGridLine)
            
            canvas.drawText("Gross Cash: ${formatCurrency(dayGross)}", x1 + 8f, currentY + 27f, paintSValue)
            canvas.drawText("Parts Cost: ${formatCurrency(dayParts)}", x1 + 8f, currentY + 39f, paintSValue)
            canvas.drawText("Net Profit: ${formatCurrency(dayNet)}", x1 + 8f, currentY + 51f, paintSValue)
            canvas.drawText("My Share (50%): ${formatCurrency(dayMyShare)}", x1 + 8f, currentY + 63f, paintSValueBold)
            
            // Box 2: Wallet Withdrawn
            canvas.drawRect(x2, currentY, x2 + summaryBoxWidth, currentY + summaryBoxHeight, sBoxBgPaint)
            canvas.drawRect(x2, currentY, x2 + summaryBoxWidth, currentY + summaryBoxHeight, sBoxBorderPaint)
            
            canvas.drawText("WALLET WITHDRAWN", x2 + 8f, currentY + 12f, paintSLabel)
            canvas.drawLine(x2, currentY + 16f, x2 + summaryBoxWidth, currentY + 16f, paintGridLine)
            
            if (dayReceived.isEmpty()) {
                canvas.drawText("No wallet entries registered", x2 + 8f, currentY + 38f, paintSValue)
            } else {
                var startTextY = currentY + 28f
                for (w in dayReceived.take(3)) {
                    val desc = if (w.description.isNotBlank()) " — ${w.description}" else ""
                    val lineText = "${formatCurrency(w.amountReceived)}$desc"
                    canvas.drawText(truncateText(lineText, paintSValue, summaryBoxWidth - 15f), x2 + 8f, startTextY, paintSValue)
                    startTextY += 12f
                }
                if (dayReceived.size > 3) {
                    canvas.drawText("+ ${dayReceived.size - 3} more", x2 + 8f, startTextY, paintSValue)
                }
            }
            
            // Box 3: Available Balance Summary (Nice soft teal style)
            val balanceBoxBgPaint = Paint().apply {
                color = android.graphics.Color.parseColor("#F0FDFA") // Soft Teal
                style = Paint.Style.FILL
            }
            val balanceBoxBorderPaint = Paint().apply {
                color = android.graphics.Color.parseColor("#99F6E4")
                strokeWidth = 1f
                style = Paint.Style.STROKE
            }
            val paintBalanceTitle = Paint().apply {
                color = android.graphics.Color.parseColor("#0F766E") // Dark Teal
                textSize = 7.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val paintBalanceBigAmountLabel = Paint().apply {
                color = android.graphics.Color.parseColor("#115E59") // Deep Teal accent
                textSize = 14f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            
            canvas.drawRect(x3, currentY, x3 + summaryBoxWidth, currentY + summaryBoxHeight, balanceBoxBgPaint)
            canvas.drawRect(x3, currentY, x3 + summaryBoxWidth, currentY + summaryBoxHeight, balanceBoxBorderPaint)
            
            canvas.drawText("BALANCE AFTER WITHDRAWAL", x3 + 8f, currentY + 12f, paintBalanceTitle)
            canvas.drawLine(x3, currentY + 16f, x3 + summaryBoxWidth, currentY + 16f, paintGridLine)
            
            canvas.drawText("Outstanding share balance for this date:", x3 + 8f, currentY + 32f, paintSValue)
            canvas.drawText(formatCurrency(dayBalance), x3 + 8f, currentY + 54f, paintBalanceBigAmountLabel)
            
            currentY += summaryBoxHeight + 25f
        }

        // 2. EXPLICIT FRESH PAGE FOR THE MONTHLY SUMMARY & PERFORMANCE LEDGER TABLE
        startNewPage()
        
        // Calculations for monthly summaries
        val totalJobs = records.size
        val totalGross = records.sumOf { it.customerAmount }
        val totalParts = records.sumOf { it.wholesalerAmount }
        val totalNet = totalGross - totalParts
        val totalMyProfit = totalNet / 2.0
        val totalReceived = receivedAmounts.sumOf { it.amountReceived }
        val finalAvailableBalance = totalMyProfit - totalReceived
        
        val paintReportSectionTitle = Paint().apply {
            color = android.graphics.Color.parseColor("#1E3A8A") // Navy Primary
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        
        canvas.drawText("MONTHLY FINANCIAL ANALYTICS SUMMARY", startX, currentY + 12f, paintRunningHeaderStyleOverride(paintReportSectionTitle))
        currentY += 24f
        
        // Drawing Colored Summary Cards
        // Row 1 (4 cards side-by-side): Total Jobs, Gross Cash, Total Parts Cost, Net Profit
        // Row 2 (3 cards side-by-side): My Profit (50%), Total Wallet Withdrawn, Available Balance
        
        fun drawColouredCard(
            x: Float,
            y: Float,
            w: Float,
            h: Float,
            label: String,
            value: String,
            bgColorHex: String,
            borderColorHex: String,
            textColorHex: String
        ) {
            val cardBgPaint = Paint().apply {
                color = android.graphics.Color.parseColor(bgColorHex)
                style = Paint.Style.FILL
            }
            val cardBorderPaint = Paint().apply {
                color = android.graphics.Color.parseColor(borderColorHex)
                strokeWidth = 1f
                style = Paint.Style.STROKE
            }
            val cardLabelPaint = Paint().apply {
                color = android.graphics.Color.parseColor(textColorHex)
                textSize = 7.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val cardValuePaint = Paint().apply {
                color = android.graphics.Color.parseColor(textColorHex)
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            
            val rect = RectF(x, y, x + w, y + h)
            canvas.drawRoundRect(rect, 8f, 8f, cardBgPaint)
            canvas.drawRoundRect(rect, 8f, 8f, cardBorderPaint)
            canvas.drawText(label.uppercase(Locale.getDefault()), x + 10f, y + 15f, cardLabelPaint)
            canvas.drawText(value, x + 10f, y + 36f, cardValuePaint)
        }
        
        // Coordinates definition for Row 1 (4 Cards): available width 762f
        val r1ColWidth = (762f - (3f * 15f)) / 4f // 179.25f each
        val r1Spacing = 15f
        
        drawColouredCard(startX, currentY, r1ColWidth, 48f, "Total Jobs", "$totalJobs Jobs", "#F8FAFC", "#E2E8F0", "#334155")
        drawColouredCard(startX + (r1ColWidth + r1Spacing), currentY, r1ColWidth, 48f, "Gross Cash", formatCurrency(totalGross), "#EFF6FF", "#BFDBFE", "#1E40AF")
        drawColouredCard(startX + (r1ColWidth + r1Spacing) * 2, currentY, r1ColWidth, 48f, "Parts Cost", formatCurrency(totalParts), "#FEF2F2", "#FECACA", "#991B1B")
        drawColouredCard(startX + (r1ColWidth + r1Spacing) * 3, currentY, r1ColWidth, 48f, "Net Profit", formatCurrency(totalNet), "#F0FDF4", "#BBF7D0", "#166534")
        
        currentY += 48f + r1Spacing
        
        // Coordinates definition for Row 2 (3 Cards): available width 762f
        val r2ColWidth = (762f - (2f * 15f)) / 3f // 244f each
        val r2Spacing = 15f
        
        drawColouredCard(startX, currentY, r2ColWidth, 48f, "My Share (50%)", formatCurrency(totalMyProfit), "#EEF2FF", "#C7D2FE", "#3730A3")
        drawColouredCard(startX + (r2ColWidth + r2Spacing), currentY, r2ColWidth, 48f, "Total Wallet Withdrawn", formatCurrency(totalReceived), "#FFF7ED", "#FED7AA", "#9A3412")
        drawColouredCard(startX + (r2ColWidth + r2Spacing) * 2, currentY, r2ColWidth, 48f, "Current Available Balance", formatCurrency(finalAvailableBalance), "#F0FDFA", "#99F6E4", "#115E59")
        
        currentY += 48f + 30f
        
        // 3. DAILY PERFORMANCE SUMMARY LEDGER TABLE
        canvas.drawText("DAILY PERFORMANCE LEDGER SUMMARY", startX, currentY + 12f, paintRunningHeaderStyleOverride(paintReportSectionTitle))
        currentY += 24f
        
        val recordTableBg = Paint().apply {
            color = android.graphics.Color.parseColor("#1E3A8A") // Dark Navy headers
            style = Paint.Style.FILL
        }
        val recordTableHeadText = Paint().apply {
            color = android.graphics.Color.WHITE
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        
        // Row parameters & Columns: Date (120f), Jobs (70f), Gross Cost (110f), Parts (110f), My Profit (110f), Withdrawn (110f), Balance (132f) => 762f
        val mainColWidths = floatArrayOf(120f, 70f, 110f, 110f, 110f, 110f, 132f)
        val mainColPositions = FloatArray(7)
        var currentMainX = startX
        for (i in mainColWidths.indices) {
            mainColPositions[i] = currentMainX
            currentMainX += mainColWidths[i]
        }
        
        val summaryHeaders = listOf("Date", "Jobs Count", "Gross Cash", "Parts Cost", "My Profit (50%)", "Withdrawn", "Status Balance")
        
        canvas.drawRect(startX, currentY, rightMargin, currentY + 18f, recordTableBg)
        for (i in summaryHeaders.indices) {
            val alignRight = i >= 2
            val posX = if (alignRight) {
                mainColPositions[i] + mainColWidths[i] - 10f - recordTableHeadText.measureText(summaryHeaders[i])
            } else {
                mainColPositions[i] + 10f
            }
            canvas.drawText(summaryHeaders[i], posX, currentY + 13f, recordTableHeadText)
        }
        currentY += 18f
        
        // Loop and print daily summary list
        val dailySummaries = allDates.map { d ->
            val dayRecs = records.filter { it.date == d }
            val dayRecAmt = receivedAmounts.filter { it.date == d }
            
            val gross = dayRecs.sumOf { it.customerAmount }
            val parts = dayRecs.sumOf { it.wholesalerAmount }
            val profit = dayRecs.sumOf { it.myProfit }
            val withdrawn = dayRecAmt.sumOf { it.amountReceived }
            val balance = profit - withdrawn
            
            DailySummaryRow(
                date = d,
                jobs = dayRecs.size,
                gross = gross,
                parts = parts,
                myProfit = profit,
                withdrawn = withdrawn,
                balance = balance
            )
        }
        
        for ((index, row) in dailySummaries.withIndex()) {
            ensureSpace(16f)
            
            val cellBg = if (index % 2 == 1) paintRowBgOdd else paintRowBgEven
            canvas.drawRect(startX, currentY, rightMargin, currentY + 16f, cellBg)
            canvas.drawLine(startX, currentY + 16f, rightMargin, currentY + 16f, paintGridLine)
            
            // Col 0: Date
            canvas.drawText(row.date, mainColPositions[0] + 10f, currentY + 11f, paintCellTextBold)
            
            // Col 1: Jobs Count
            canvas.drawText(row.jobs.toString(), mainColPositions[1] + 10f, currentY + 11f, paintCellText)
            
            // Col 2: Gross Cash
            val grossStr = formatCurrency(row.gross)
            canvas.drawText(grossStr, mainColPositions[2] + mainColWidths[2] - 10f - paintCellText.measureText(grossStr), currentY + 11f, paintCellText)
            
            // Col 3: Parts Cost
            val partsStr = formatCurrency(row.parts)
            canvas.drawText(partsStr, mainColPositions[3] + mainColWidths[3] - 10f - paintCellText.measureText(partsStr), currentY + 11f, paintCellText)
            
            // Col 4: My profit
            val pfStr = formatCurrency(row.myProfit)
            canvas.drawText(pfStr, mainColPositions[4] + mainColWidths[4] - 10f - paintCellText.measureText(pfStr), currentY + 11f, paintCellText)
            
            // Col 5: Withdrawn
            val wdStr = formatCurrency(row.withdrawn)
            canvas.drawText(wdStr, mainColPositions[5] + mainColWidths[5] - 10f - paintCellText.measureText(wdStr), currentY + 11f, paintCellText)
            
            // Col 6: Balance
            val balStr = formatCurrency(row.balance)
            val balPaint = Paint(paintCellTextBold).apply {
                color = if (row.balance >= 0) android.graphics.Color.parseColor("#115E59") else android.graphics.Color.parseColor("#991B1B")
            }
            canvas.drawText(balStr, mainColPositions[6] + mainColWidths[6] - 10f - balPaint.measureText(balStr), currentY + 11f, balPaint)
            
            currentY += 16f
        }
        
        // Grand totals row at the bottom of the Daily summary ledger table
        ensureSpace(20f)
        val grandTableTotalBg = Paint().apply {
            color = android.graphics.Color.parseColor("#F1F5F9")
            style = Paint.Style.FILL
        }
        canvas.drawRect(startX, currentY, rightMargin, currentY + 18f, grandTableTotalBg)
        canvas.drawRect(startX, currentY, rightMargin, currentY + 18f, paintDayHeaderBorder)
        
        val paintGrandLabelText = Paint().apply {
            color = android.graphics.Color.parseColor("#1E293B")
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        
        canvas.drawText("GRAND SUMMARY:", mainColPositions[0] + 10f, currentY + 12f, paintGrandLabelText)
        
        // Total Jobs count
        canvas.drawText(totalJobs.toString(), mainColPositions[1] + 10f, currentY + 12f, paintGrandLabelText)
        
        // Total Gross Cash
        val stringGross = formatCurrency(totalGross)
        canvas.drawText(stringGross, mainColPositions[2] + mainColWidths[2] - 10f - paintGrandLabelText.measureText(stringGross), currentY + 12f, paintGrandLabelText)
        
        // Total Parts Cost
        val stringParts = formatCurrency(totalParts)
        canvas.drawText(stringParts, mainColPositions[3] + mainColWidths[3] - 10f - paintGrandLabelText.measureText(stringParts), currentY + 12f, paintGrandLabelText)
        
        // Total My Profit (50%)
        val stringProfit = formatCurrency(totalMyProfit)
        canvas.drawText(stringProfit, mainColPositions[4] + mainColWidths[4] - 10f - paintGrandLabelText.measureText(stringProfit), currentY + 12f, paintGrandLabelText)
        
        // Total Amount withdrawn
        val stringReceived = formatCurrency(totalReceived)
        canvas.drawText(stringReceived, mainColPositions[5] + mainColWidths[5] - 10f - paintGrandLabelText.measureText(stringReceived), currentY + 12f, paintGrandLabelText)
        
        // Grand final balance
        val stringFinalBal = formatCurrency(finalAvailableBalance)
        val grandBalPaint = Paint(paintGrandLabelText).apply {
            color = if (finalAvailableBalance >= 0) android.graphics.Color.parseColor("#0F766E") else android.graphics.Color.parseColor("#991B1B")
        }
        canvas.drawText(stringFinalBal, mainColPositions[6] + mainColWidths[6] - 10f - grandBalPaint.measureText(stringFinalBal), currentY + 12f, grandBalPaint)
        
        currentY += 18f
        
        // Draw last page footer info
        canvas.drawText("Mobile Repair Hub Financial Management Ledger", startX, pageHeight - 35f, paintFooter)
        canvas.drawText("Page $pageNumber", pageWidth / 2f - 15f, pageHeight - 20f, paintFooter)
        
        pdfDocument.finishPage(currentPage)
        
        // Save the generated document
        val fileName = "MobileRepairHub_${monthLabel}_${year}_FinancialReport.pdf"
        val savedUri = saveFileToPublicDownloads(context, pdfDocument, fileName)
        
        pdfDocument.close()
        onComplete(savedUri)
    }

    fun exportDailyPdf(
        context: Context,
        dateStr: String,
        records: List<RepairRecord>,
        receivedAmounts: List<ReceivedAmountEntity>,
        onComplete: (Uri?) -> Unit
    ) {
        val pdfDocument = PdfDocument()
        
        // A4 Landscape orientation: Width 842, Height 595
        val pageWidth = 842
        val pageHeight = 595
        var pageNumber = 1
        
        var pageBuilder = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber)
        var currentPage = pdfDocument.startPage(pageBuilder.create())
        var canvas = currentPage.canvas
        
        // Margin boundaries
        val startX = 40f
        val rightMargin = pageWidth - 40f
        var currentY = 40f
        
        // Format Currency Helper
        fun formatCurrency(amount: Double): String {
            return String.format(Locale.getDefault(), "₹%,.2f", amount)
        }

        // Styles & Paint Setup
        val paintMainHeader = Paint().apply {
            color = android.graphics.Color.parseColor("#1E3A8A") // Navy Primary
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val paintSubHeader = Paint().apply {
            color = android.graphics.Color.parseColor("#0F766E") // Teal Secondary
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val paintMetaLabel = Paint().apply {
            color = android.graphics.Color.parseColor("#475569") // Slate Gray
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val paintMetaValue = Paint().apply {
            color = android.graphics.Color.parseColor("#1E293B") // Dark Slate
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            isAntiAlias = true
        }
        val paintTableHeaderBg = Paint().apply {
            color = android.graphics.Color.parseColor("#E2E8F0")
            style = Paint.Style.FILL
        }
        val paintTableHeaderText = Paint().apply {
            color = android.graphics.Color.parseColor("#334155") // Slate 700
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val paintRowBgOdd = Paint().apply {
            color = android.graphics.Color.parseColor("#F8FAFC")
            style = Paint.Style.FILL
        }
        val paintRowBgEven = Paint().apply {
            color = android.graphics.Color.WHITE
            style = Paint.Style.FILL
        }
        val paintCellText = Paint().apply {
            color = android.graphics.Color.parseColor("#1E293B")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            isAntiAlias = true
        }
        val paintCellTextBold = Paint().apply {
            color = android.graphics.Color.parseColor("#1E293B")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val paintGridLine = Paint().apply {
            color = android.graphics.Color.parseColor("#E2E8F0")
            strokeWidth = 0.5f
            style = Paint.Style.STROKE
        }
        val paintFooter = Paint().apply {
            color = android.graphics.Color.parseColor("#94A3B8")
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            isAntiAlias = true
        }

        fun startNewPage() {
            canvas.drawText("Page $pageNumber", pageWidth / 2f - 15f, pageHeight - 20f, paintFooter)
            pdfDocument.finishPage(currentPage)
            
            pageNumber++
            pageBuilder = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber)
            currentPage = pdfDocument.startPage(pageBuilder.create())
            canvas = currentPage.canvas
            
            currentY = 40f
            val paintHeaderLine = Paint().apply {
                color = android.graphics.Color.parseColor("#CBD5E1")
                strokeWidth = 1f
            }
            val paintRunningHeader = Paint().apply {
                color = android.graphics.Color.parseColor("#64748B")
                textSize = 8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                isAntiAlias = true
            }
            canvas.drawText("Mobile Repair Hub — Daily Report ($dateStr) — Page $pageNumber", 40f, currentY + 10f, paintRunningHeader)
            canvas.drawLine(40f, currentY + 15f, pageWidth - 40f, currentY + 15f, paintHeaderLine)
            currentY += 30f
        }

        fun ensureSpace(spaceNeeded: Float) {
            if (currentY + spaceNeeded > pageHeight - 45f) {
                startNewPage()
            }
        }

        // Draw Header
        canvas.drawText("Mobile Repair Hub", startX, currentY + 20f, paintMainHeader)
        canvas.drawText("DAILY REPAIR & PROFIT REPORT", startX, currentY + 38f, paintSubHeader)
        
        val sdfDate = SimpleDateFormat("MMMM d, yyyy 'at' h:mm a", Locale.getDefault())
        val generatedDateStr = sdfDate.format(Date())
        val periodText = "Date: $dateStr"
        val metaText = "Issued: $generatedDateStr"
        
        canvas.drawText(periodText, rightMargin - paintMetaLabel.measureText(periodText), currentY + 20f, paintMetaLabel)
        canvas.drawText(metaText, rightMargin - paintMetaValue.measureText(metaText), currentY + 38f, paintMetaValue)
        
        currentY += 48f
        val paintSeparator = Paint().apply {
            color = android.graphics.Color.parseColor("#1E3A8A")
            strokeWidth = 2f
        }
        canvas.drawLine(startX, currentY, rightMargin, currentY, paintSeparator)
        currentY += 25f

        // Calculations
        val totalJobs = records.size
        val totalGross = records.sumOf { it.customerAmount }
        val totalParts = records.sumOf { it.wholesalerAmount }
        val totalNet = totalGross - totalParts
        val totalMyProfit = totalNet / 2.0
        val totalReceived = receivedAmounts.sumOf { it.amountReceived }
        val remainingBalance = totalMyProfit - totalReceived

        // Draw Analytics Cards
        fun drawColouredCard(
            x: Float,
            y: Float,
            w: Float,
            h: Float,
            label: String,
            value: String,
            bgColorHex: String,
            borderColorHex: String,
            textColorHex: String
        ) {
            val cardBgPaint = Paint().apply {
                color = android.graphics.Color.parseColor(bgColorHex)
                style = Paint.Style.FILL
            }
            val cardBorderPaint = Paint().apply {
                color = android.graphics.Color.parseColor(borderColorHex)
                strokeWidth = 1f
                style = Paint.Style.STROKE
            }
            val cardLabelPaint = Paint().apply {
                color = android.graphics.Color.parseColor(textColorHex)
                textSize = 7.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val cardValuePaint = Paint().apply {
                color = android.graphics.Color.parseColor(textColorHex)
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            
            val rect = RectF(x, y, x + w, y + h)
            canvas.drawRoundRect(rect, 8f, 8f, cardBgPaint)
            canvas.drawRoundRect(rect, 8f, 8f, cardBorderPaint)
            canvas.drawText(label.uppercase(Locale.getDefault()), x + 10f, y + 15f, cardLabelPaint)
            canvas.drawText(value, x + 10f, y + 36f, cardValuePaint)
        }

        val r1ColWidth = (762f - (3f * 15f)) / 4f
        val r1Spacing = 15f
        
        drawColouredCard(startX, currentY, r1ColWidth, 48f, "Total Jobs", "$totalJobs Jobs", "#F8FAFC", "#E2E8F0", "#334155")
        drawColouredCard(startX + (r1ColWidth + r1Spacing), currentY, r1ColWidth, 48f, "Gross Cash", formatCurrency(totalGross), "#EFF6FF", "#BFDBFE", "#1E40AF")
        drawColouredCard(startX + (r1ColWidth + r1Spacing) * 2, currentY, r1ColWidth, 48f, "Parts Cost", formatCurrency(totalParts), "#FEF2F2", "#FECACA", "#991B1B")
        drawColouredCard(startX + (r1ColWidth + r1Spacing) * 3, currentY, r1ColWidth, 48f, "Net Profit", formatCurrency(totalNet), "#F0FDF4", "#BBF7D0", "#166534")
        
        currentY += 48f + r1Spacing

        val r2ColWidth = (762f - (2f * 15f)) / 3f
        val r2Spacing = 15f
        
        drawColouredCard(startX, currentY, r2ColWidth, 48f, "My Share (50%)", formatCurrency(totalMyProfit), "#EEF2FF", "#C7D2FE", "#3730A3")
        drawColouredCard(startX + (r2ColWidth + r2Spacing), currentY, r2ColWidth, 48f, "Total Wallet Withdrawn", formatCurrency(totalReceived), "#FFF7ED", "#FED7AA", "#9A3412")
        drawColouredCard(startX + (r2ColWidth + r2Spacing) * 2, currentY, r2ColWidth, 48f, "Remaining Balance", formatCurrency(remainingBalance), "#F0FDFA", "#99F6E4", "#115E59")
        
        currentY += 48f + 30f

        // Draw Repair Jobs table header
        val paintReportSectionTitle = Paint().apply {
            color = android.graphics.Color.parseColor("#1E3A8A")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        
        canvas.drawText("TODAY'S COMPLETED REPAIR JOBS LIST", startX, currentY + 12f, paintRunningHeaderStyleOverride(paintReportSectionTitle))
        currentY += 24f

        val rowHeight = 16f
        canvas.drawRect(startX, currentY, rightMargin, currentY + rowHeight, paintTableHeaderBg)

        // Columns: index (35f), model (205f), problem (200f), gross paid (105f), part cost (105f), profit (112f)
        val subColWidths = floatArrayOf(35f, 205f, 200f, 105f, 105f, 112f)
        val subColPositions = FloatArray(6)
        var currentSubX = startX
        for (i in subColWidths.indices) {
            subColPositions[i] = currentSubX
            currentSubX += subColWidths[i]
        }
        
        val headers = listOf("#", "Device / Model", "Problem Details", "Gross Received", "Part Cost", "My Profit (50%)")
        for (i in headers.indices) {
            val alignRight = i >= 3
            val posX = if (alignRight) {
                subColPositions[i] + subColWidths[i] - 10f - paintTableHeaderText.measureText(headers[i])
            } else {
                subColPositions[i] + 10f
            }
            canvas.drawText(headers[i], posX, currentY + 11f, paintTableHeaderText)
        }
        
        currentY += rowHeight

        if (records.isEmpty()) {
            ensureSpace(20f)
            canvas.drawRect(startX, currentY, rightMargin, currentY + 20f, paintRowBgEven)
            canvas.drawText("No repair jobs completed on this date.", startX + 10f, currentY + 13f, paintCellText)
            currentY += 20f
        } else {
            for ((index, item) in records.withIndex()) {
                ensureSpace(rowHeight)
                val rowPaintBg = if (index % 2 == 1) paintRowBgOdd else paintRowBgEven
                canvas.drawRect(startX, currentY, rightMargin, currentY + rowHeight, rowPaintBg)
                canvas.drawLine(startX, currentY + rowHeight, rightMargin, currentY + rowHeight, paintGridLine)
                
                // Col 0: Index
                canvas.drawText((index + 1).toString(), subColPositions[0] + 10f, currentY + 11f, paintCellText)
                
                // Col 1: Model Name
                val modelNameText = truncateText("${item.brand} ${item.modelName}", paintCellTextBold, subColWidths[1] - 15f)
                canvas.drawText(modelNameText, subColPositions[1] + 10f, currentY + 11f, paintCellTextBold)
                
                // Col 2: Problem
                val problemText = truncateText(item.problem, paintCellText, subColWidths[2] - 15f)
                canvas.drawText(problemText, subColPositions[2] + 10f, currentY + 11f, paintCellText)
                
                // Col 3: Paid amount
                val paidValStr = formatCurrency(item.customerAmount)
                canvas.drawText(paidValStr, subColPositions[3] + subColWidths[3] - 10f - paintCellText.measureText(paidValStr), currentY + 11f, paintCellText)
                
                // Col 4: Cost amount
                val costValStr = formatCurrency(item.wholesalerAmount)
                canvas.drawText(costValStr, subColPositions[4] + subColWidths[4] - 10f - paintCellText.measureText(costValStr), currentY + 11f, paintCellText)
                
                // Col 5: Profit share
                val profitValStr = formatCurrency(item.myProfit)
                canvas.drawText(profitValStr, subColPositions[5] + subColWidths[5] - 10f - paintCellTextBold.measureText(profitValStr), currentY + 11f, paintCellTextBold)
                
                currentY += rowHeight
            }
        }

        currentY += 20f

        // Draw Wallet Withdrawals table if any exist
        ensureSpace(30f)
        canvas.drawText("TODAY'S WALLET WITHDRAWALS / RECEIVED LIST", startX, currentY + 12f, paintRunningHeaderStyleOverride(paintReportSectionTitle))
        currentY += 24f

        canvas.drawRect(startX, currentY, rightMargin, currentY + rowHeight, paintTableHeaderBg)
        
        // Col spacing for withdrawals: Index (50f), Date (150f), Amount (150f), Description (412f)
        val wdColWidths = floatArrayOf(50f, 150f, 150f, 412f)
        val wdColPositions = FloatArray(4)
        var currentWdX = startX
        for (i in wdColWidths.indices) {
            wdColPositions[i] = currentWdX
            currentWdX += wdColWidths[i]
        }

        val wdHeaders = listOf("#", "Date", "Amount Received", "Description / Note")
        for (i in wdHeaders.indices) {
            val alignRight = i == 2
            val posX = if (alignRight) {
                wdColPositions[i] + wdColWidths[i] - 10f - paintTableHeaderText.measureText(wdHeaders[i])
            } else {
                wdColPositions[i] + 10f
            }
            canvas.drawText(wdHeaders[i], posX, currentY + 11f, paintTableHeaderText)
        }
        currentY += rowHeight

        if (receivedAmounts.isEmpty()) {
            ensureSpace(20f)
            canvas.drawRect(startX, currentY, rightMargin, currentY + 20f, paintRowBgEven)
            canvas.drawText("No wallet entry registered on this date.", startX + 10f, currentY + 13f, paintCellText)
            currentY += 20f
        } else {
            for ((index, item) in receivedAmounts.withIndex()) {
                ensureSpace(rowHeight)
                val rowPaintBg = if (index % 2 == 1) paintRowBgOdd else paintRowBgEven
                canvas.drawRect(startX, currentY, rightMargin, currentY + rowHeight, rowPaintBg)
                canvas.drawLine(startX, currentY + rowHeight, rightMargin, currentY + rowHeight, paintGridLine)

                // Index
                canvas.drawText((index + 1).toString(), wdColPositions[0] + 10f, currentY + 11f, paintCellText)

                // Date
                canvas.drawText(item.date, wdColPositions[1] + 10f, currentY + 11f, paintCellText)

                // Amount
                val amtStr = formatCurrency(item.amountReceived)
                canvas.drawText(amtStr, wdColPositions[2] + wdColWidths[2] - 10f - paintCellTextBold.measureText(amtStr), currentY + 11f, paintCellTextBold)

                // Desc
                val descStr = if (item.description.isNotBlank()) item.description else "N/A"
                canvas.drawText(truncateText(descStr, paintCellText, wdColWidths[3] - 15f), wdColPositions[3] + 10f, currentY + 11f, paintCellText)

                currentY += rowHeight
            }
        }

        // Footer at the bottom
        canvas.drawText("Mobile Repair Hub Financial Management Ledger", startX, pageHeight - 35f, paintFooter)
        canvas.drawText("Page $pageNumber", pageWidth / 2f - 15f, pageHeight - 20f, paintFooter)
        
        pdfDocument.finishPage(currentPage)
        
        // Save the generated document
        val fileName = "MobileRepairHub_${dateStr}_DailyBusinessReport.pdf"
        val savedUri = saveFileToPublicDownloads(context, pdfDocument, fileName)
        
        pdfDocument.close()
        onComplete(savedUri)
    }

    private fun paintRunningHeaderStyleOverride(paint: Paint): Paint {
        return paint.apply {
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }

    private fun saveFileToPublicDownloads(context: Context, pdfDocument: PdfDocument, fileName: String): Uri? {
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
            if (uri != null) {
                try {
                    resolver.openOutputStream(uri)?.use { outputStream ->
                        pdfDocument.writeTo(outputStream)
                    }
                    return uri
                } catch (e: Exception) {
                    e.printStackTrace()
                    resolver.delete(uri, null, null)
                }
            }
        } else {
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val file = File(downloadsDir, fileName)
            try {
                FileOutputStream(file).use { outputStream ->
                    pdfDocument.writeTo(outputStream)
                }
                return Uri.fromFile(file)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return null
    }
}
