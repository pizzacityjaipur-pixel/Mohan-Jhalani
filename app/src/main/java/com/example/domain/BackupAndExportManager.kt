package com.example.domain

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.db.AppDatabase
import com.example.data.db.AppSettingsEntity
import com.example.data.db.CashFlowVoucherEntity
import com.example.data.db.CompanyProfileEntity
import com.example.data.db.ExpenseEntity
import com.example.data.db.ItemEntity
import com.example.data.db.PartyEntity
import com.example.data.db.StockAdjustmentEntity
import com.example.data.db.VoucherEntity
import com.example.data.db.VoucherLineEntity
import com.example.util.IndianFormatters
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import java.io.OutputStream

@JsonClass(generateAdapter = true)
data class BackupPayload(
    val appName: String = "VyaparKhata",
    val schemaVersion: Int = AppDatabase.SCHEMA_VERSION,
    val exportedAtIso: String = IndianFormatters.todayIso(),
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val company: CompanyProfileEntity,
    val settings: AppSettingsEntity,
    val parties: List<PartyEntity>,
    val items: List<ItemEntity>,
    val vouchers: List<VoucherEntity>,
    val voucherLines: List<VoucherLineEntity>,
    val cashFlowVouchers: List<CashFlowVoucherEntity>,
    val expenses: List<ExpenseEntity>,
    val stockAdjustments: List<StockAdjustmentEntity>
)

data class ExportReportSpec(
    val title: String,
    val subtitle: String,
    val filePrefix: String,
    val headers: List<String>,
    val rows: List<List<String>>,
    val footerSummary: String = ""
)

object BackupAndExportManager {

    private val moshi: Moshi = Moshi.Builder().build()
    private val backupAdapter = moshi.adapter(BackupPayload::class.java).indent("  ")

    fun serializeBackup(payload: BackupPayload): String {
        return backupAdapter.toJson(payload)
    }

    fun deserializeBackup(json: String): BackupPayload {
        val parsed = backupAdapter.fromJson(json)
            ?: throw IllegalArgumentException("Backup file is empty or unreadable.")
        if (parsed.schemaVersion <= 0 || parsed.schemaVersion > AppDatabase.SCHEMA_VERSION) {
            throw IllegalArgumentException(
                "Unsupported backup schema version ${parsed.schemaVersion} (supported up to ${AppDatabase.SCHEMA_VERSION})."
            )
        }
        return parsed
    }

    /** Generates Excel-compatible UTF-8 CSV (with BOM) for clean rupee symbol rendering in Excel. */
    fun generateCsv(spec: ExportReportSpec): String {
        val sb = StringBuilder("\uFEFF")
        sb.appendLine(csvRow(listOf(spec.title, spec.subtitle)))
        sb.appendLine()
        sb.appendLine(csvRow(spec.headers))
        for (row in spec.rows) {
            sb.appendLine(csvRow(row))
        }
        if (spec.footerSummary.isNotBlank()) {
            sb.appendLine()
            sb.appendLine(csvRow(listOf("Summary", spec.footerSummary)))
        }
        return sb.toString()
    }

    private fun csvRow(cols: List<String>): String =
        cols.joinToString(",") { cell ->
            val escaped = cell.replace("\"", "\"\"")
            "\"$escaped\""
        }

    /**
     * Generates a clean, printable multi-page A4 PDF report completely offline using
     * Android's native PdfDocument API (zero external libraries or network required).
     */
    fun writePdfReport(
        company: CompanyProfileEntity,
        spec: ExportReportSpec,
        outputStream: OutputStream
    ) {
        val pdf = PdfDocument()
        // Landscape A4 in PostScript points (842 x 595) for comfortable wide accounting tables
        val pageWidth = 842
        val pageHeight = 595
        val margin = 36f
        val contentWidth = pageWidth - margin * 2f

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 37, 68)
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 84, 103)
            textSize = 9.5f
        }
        val headerBgPaint = Paint().apply {
            color = Color.rgb(15, 37, 68)
            style = Paint.Style.FILL
        }
        val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val zebraPaint = Paint().apply {
            color = Color.rgb(245, 247, 251)
            style = Paint.Style.FILL
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(16, 24, 40)
            textSize = 8.2f
        }
        val linePaint = Paint().apply {
            color = Color.rgb(221, 228, 238)
            strokeWidth = 0.8f
        }

        val colCount = spec.headers.size.coerceAtLeast(1)
        val colWidth = contentWidth / colCount
        val rowHeight = 20f
        val rowsPerPage = ((pageHeight - 170f) / rowHeight).toInt().coerceAtLeast(10)
        val totalPages = ((spec.rows.size + rowsPerPage - 1) / rowsPerPage).coerceAtLeast(1)

        for (pageIndex in 0 until totalPages) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex + 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas

            // Header Block
            canvas.drawText(company.companyName, margin, 44f, titlePaint)
            val meta = "GSTIN: ${company.gstin.ifBlank { "N/A" }}  |  State: ${company.state} (${company.stateCode})  |  FY: ${company.activeFinancialYear}"
            canvas.drawText(meta, margin, 58f, subtitlePaint)
            canvas.drawText("${spec.title} — ${spec.subtitle}", margin, 74f, subtitlePaint)
            canvas.drawLine(margin, 82f, pageWidth - margin, 82f, linePaint)

            // Table Header
            var y = 92f
            canvas.drawRect(margin, y, pageWidth - margin, y + 22f, headerBgPaint)
            spec.headers.forEachIndexed { idx, h ->
                val text = ellipsize(h, headerTextPaint, colWidth - 6f)
                canvas.drawText(text, margin + idx * colWidth + 3f, y + 14.5f, headerTextPaint)
            }
            y += 22f

            // Table Rows
            val start = pageIndex * rowsPerPage
            val end = minOf(spec.rows.size, start + rowsPerPage)
            for (r in start until end) {
                if ((r - start) % 2 == 1) {
                    canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, zebraPaint)
                }
                val row = spec.rows[r]
                row.forEachIndexed { idx, value ->
                    if (idx < colCount) {
                        val text = ellipsize(value, cellPaint, colWidth - 6f)
                        canvas.drawText(text, margin + idx * colWidth + 3f, y + 13.5f, cellPaint)
                    }
                }
                canvas.drawLine(margin, y + rowHeight, pageWidth - margin, y + rowHeight, linePaint)
                y += rowHeight
            }

            if (pageIndex == totalPages - 1 && spec.footerSummary.isNotBlank()) {
                canvas.drawText(spec.footerSummary, margin, y + 18f, titlePaint.apply { textSize = 10f })
            }

            // Footer
            canvas.drawText(
                "Generated offline by VyaparKhata on ${IndianFormatters.isoToDisplay(IndianFormatters.todayIso())}  •  Page ${pageIndex + 1} of $totalPages",
                margin,
                pageHeight - 20f,
                subtitlePaint
            )
            pdf.finishPage(page)
        }

        pdf.writeTo(outputStream)
        pdf.close()
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }

    // ---- Built-in Report Spec Builders ----

    fun stockRegisterReport(snapshot: AccountingSnapshot): ExportReportSpec = ExportReportSpec(
        title = "Stock Register (Weighted Average)",
        subtitle = "FY ${snapshot.activeFinancialYear}",
        filePrefix = "stock_register",
        headers = listOf("Code", "Item", "Unit", "Opening", "Pur Qty", "Sale Qty", "Ret/Adj", "Closing", "Avg Cost", "Stock Value"),
        rows = snapshot.stockRegister.map { r ->
            listOf(
                r.item.itemCode,
                r.item.name,
                r.item.unit,
                IndianFormatters.formatQty(r.openingStock),
                IndianFormatters.formatQty(r.purchaseQty),
                IndianFormatters.formatQty(r.salesQty),
                IndianFormatters.formatQty(r.netReturnQty + r.netAdjustment),
                IndianFormatters.formatQty(r.closingStock),
                IndianFormatters.formatInr(r.weightedAvgCost),
                IndianFormatters.formatInr(r.stockValue)
            )
        },
        footerSummary = "Total Stock Value: ${IndianFormatters.formatInr(snapshot.stockRegister.sumOf { it.stockValue })}"
    )

    fun monthlyPnlReport(snapshot: AccountingSnapshot): ExportReportSpec = ExportReportSpec(
        title = "Monthly Profit & Loss Statement",
        subtitle = "FY ${snapshot.activeFinancialYear}",
        filePrefix = "monthly_pnl",
        headers = listOf("Month", "Sales", "Returns", "Net Sales", "COGS", "Gross Profit", "Fixed Exp", "Var Exp", "Net Profit", "Margin %"),
        rows = snapshot.monthlyPnl.map { r ->
            listOf(
                r.monthLabel,
                IndianFormatters.formatInr(r.totalSales),
                IndianFormatters.formatInr(r.salesReturns),
                IndianFormatters.formatInr(r.netSales),
                IndianFormatters.formatInr(r.cogs),
                IndianFormatters.formatInr(r.grossProfit),
                IndianFormatters.formatInr(r.fixedExpenses),
                IndianFormatters.formatInr(r.variableExpenses),
                IndianFormatters.formatInr(r.netProfit),
                "${r.profitMarginPercent}%"
            )
        },
        footerSummary = "Total Net Profit: ${IndianFormatters.formatInr(snapshot.monthlyPnl.sumOf { it.netProfit })}"
    )

    fun dailyPnlReport(snapshot: AccountingSnapshot): ExportReportSpec = ExportReportSpec(
        title = "Daily Profit & Loss Statement",
        subtitle = "FY ${snapshot.activeFinancialYear}",
        filePrefix = "daily_pnl",
        headers = listOf("Date", "Net Sales", "COGS", "Gross Profit", "Fixed Alloc", "Var Exp", "Day Net P&L", "Cumulative P&L"),
        rows = snapshot.dailyPnl.map { r ->
            listOf(
                IndianFormatters.isoToDisplay(r.dateIso),
                IndianFormatters.formatInr(r.netSales),
                IndianFormatters.formatInr(r.cogs),
                IndianFormatters.formatInr(r.grossProfit),
                IndianFormatters.formatInr(r.fixedExpenseAllocated),
                IndianFormatters.formatInr(r.variableExpenses),
                IndianFormatters.formatInr(r.netProfit),
                IndianFormatters.formatInr(r.cumulativePnl)
            )
        },
        footerSummary = "Closing Cumulative P&L: ${IndianFormatters.formatInr(snapshot.dailyPnl.lastOrNull()?.cumulativePnl ?: 0.0)}"
    )

    fun gstSummaryReport(snapshot: AccountingSnapshot): ExportReportSpec = ExportReportSpec(
        title = "GST Summary Report (Month-Wise)",
        subtitle = "FY ${snapshot.activeFinancialYear} — Local verification only (not auto-filed)",
        filePrefix = "gst_summary",
        headers = listOf("Period", "Taxable Sales", "Out CGST", "Out SGST", "Out IGST", "Pur Taxable", "In CGST", "In SGST", "In IGST", "Net Payable"),
        rows = snapshot.gstSummary.monthWise.map { r ->
            listOf(
                r.periodLabel,
                IndianFormatters.formatInr(r.taxableSales),
                IndianFormatters.formatInr(r.outputCgst),
                IndianFormatters.formatInr(r.outputSgst),
                IndianFormatters.formatInr(r.outputIgst),
                IndianFormatters.formatInr(r.purchaseTaxable),
                IndianFormatters.formatInr(r.inputCgst),
                IndianFormatters.formatInr(r.inputSgst),
                IndianFormatters.formatInr(r.inputIgst),
                IndianFormatters.formatInr(r.netGstPayable)
            )
        },
        footerSummary = "Net GST Payable / (Credit): ${IndianFormatters.formatInr(snapshot.gstSummary.netGstPayable)}"
    )

    fun partyLedgerReport(report: PartyLedgerReport, fy: String): ExportReportSpec = ExportReportSpec(
        title = "Party Ledger — ${report.party.name} (${report.party.partyCode})",
        subtitle = "FY $fy | GSTIN: ${report.party.gstin.ifBlank { "N/A" }}",
        filePrefix = "ledger_${report.party.partyCode.lowercase()}",
        headers = listOf("Date", "Voucher No", "Type", "Particulars", "Debit", "Credit", "Balance"),
        rows = report.entries.map { e ->
            val balSuffix = if (e.runningBalanceSigned >= 0) " Dr" else " Cr"
            listOf(
                IndianFormatters.isoToDisplay(e.dateIso),
                e.voucherNumber,
                e.voucherTypeLabel,
                e.particulars,
                if (e.debit > 0) IndianFormatters.formatInr(e.debit) else "-",
                if (e.credit > 0) IndianFormatters.formatInr(e.credit) else "-",
                IndianFormatters.formatInr(kotlin.math.abs(e.runningBalanceSigned)) + balSuffix
            )
        },
        footerSummary = "Closing Balance: ${IndianFormatters.formatInr(kotlin.math.abs(report.closingBalanceSigned))} ${if (report.closingBalanceSigned >= 0) "Dr" else "Cr"}"
    )

    fun cashBankBookReport(book: CashBankBookReport, fy: String): ExportReportSpec = ExportReportSpec(
        title = book.accountName,
        subtitle = "FY $fy | Opening: ${IndianFormatters.formatInr(book.openingBalance)}",
        filePrefix = book.accountName.lowercase().replace(" ", "_"),
        headers = listOf("Date", "Voucher", "Type", "Particulars", "Mode", "Inflow", "Outflow", "Balance"),
        rows = book.entries.map { e ->
            listOf(
                IndianFormatters.isoToDisplay(e.dateIso),
                e.voucherNumber,
                e.entryType,
                e.particulars,
                e.paymentMode,
                if (e.inflow > 0) IndianFormatters.formatInr(e.inflow) else "-",
                if (e.outflow > 0) IndianFormatters.formatInr(e.outflow) else "-",
                IndianFormatters.formatInr(e.runningBalance)
            )
        },
        footerSummary = "Closing Balance: ${IndianFormatters.formatInr(book.closingBalance)}"
    )

    fun outstandingReport(
        title: String,
        rows: List<OutstandingRow>,
        fy: String
    ): ExportReportSpec = ExportReportSpec(
        title = title,
        subtitle = "FY $fy",
        filePrefix = title.lowercase().replace(" ", "_"),
        headers = listOf("Party", "Voucher No", "Date", "Amount", "Settled", "Balance", "Due Days"),
        rows = rows.map { r ->
            listOf(
                r.partyName,
                r.voucherNumber,
                IndianFormatters.isoToDisplay(r.dateIso),
                IndianFormatters.formatInr(r.invoiceAmount),
                IndianFormatters.formatInr(r.settledAmount),
                IndianFormatters.formatInr(r.balanceAmount),
                "${r.dueDays} days"
            )
        },
        footerSummary = "Total Outstanding: ${IndianFormatters.formatInr(rows.sumOf { it.balanceAmount })}"
    )

    fun itemSalesReport(snapshot: AccountingSnapshot): ExportReportSpec = ExportReportSpec(
        title = "Item-Wise Sales Report",
        subtitle = "FY ${snapshot.activeFinancialYear}",
        filePrefix = "item_sales_report",
        headers = listOf("Code", "Item", "Net Qty", "Taxable Sales", "GST", "Net Sales", "COGS", "Gross Profit", "Margin %"),
        rows = snapshot.itemSalesReport.map { r ->
            listOf(
                r.itemCode,
                r.itemName,
                "${IndianFormatters.formatQty(r.netQty)} ${r.unit}",
                IndianFormatters.formatInr(r.taxableSales),
                IndianFormatters.formatInr(r.gstTotal),
                IndianFormatters.formatInr(r.netSalesWithTax),
                IndianFormatters.formatInr(r.cogs),
                IndianFormatters.formatInr(r.grossProfit),
                "${r.marginPercent}%"
            )
        },
        footerSummary = "Total Net Sales: ${IndianFormatters.formatInr(snapshot.itemSalesReport.sumOf { it.netSalesWithTax })}"
    )

    fun partySalesReport(snapshot: AccountingSnapshot): ExportReportSpec = ExportReportSpec(
        title = "Party-Wise Sales Report",
        subtitle = "FY ${snapshot.activeFinancialYear}",
        filePrefix = "party_sales_report",
        headers = listOf("Code", "Customer", "State", "Invoices", "Total Sales", "Returns", "Net Sales", "Receipts", "Outstanding"),
        rows = snapshot.partySalesReport.map { r ->
            listOf(
                r.partyCode,
                r.partyName,
                r.state,
                r.invoiceCount.toString(),
                IndianFormatters.formatInr(r.totalSales),
                IndianFormatters.formatInr(r.salesReturns),
                IndianFormatters.formatInr(r.netSales),
                IndianFormatters.formatInr(r.totalReceipts),
                IndianFormatters.formatInr(r.outstandingBalance)
            )
        },
        footerSummary = "Total Net Sales: ${IndianFormatters.formatInr(snapshot.partySalesReport.sumOf { it.netSales })}"
    )
}
