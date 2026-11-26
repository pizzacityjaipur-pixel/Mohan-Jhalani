package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.StackedBarChart
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.AccountingSnapshot
import com.example.domain.BackupAndExportManager
import com.example.domain.ChartPoint
import com.example.domain.ExportReportSpec
import com.example.ui.components.DateRangeFilterBar
import com.example.ui.components.DividerLine
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ExportActionButtons
import com.example.ui.components.KeyValueLine
import com.example.ui.components.LedgerCard
import com.example.ui.components.SampleTagBadge
import com.example.ui.components.SearchBarField
import com.example.ui.components.SectionHeader
import com.example.ui.components.SignedPnlBarChart
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalAccountingColors
import com.example.ui.theme.MonoNumberStyle
import com.example.util.IndianFormatters
import kotlin.math.abs

// ==================== MODULE 13: DAILY PROFIT & LOSS ====================
@Composable
fun DailyPnlScreen(
    snapshot: AccountingSnapshot,
    onExportCsv: (ExportReportSpec) -> Unit,
    onExportPdf: (ExportReportSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAccountingColors.current
    var fromDisplay by remember { mutableStateOf("") }
    var toDisplay by remember { mutableStateOf("") }

    val filtered = remember(snapshot.dailyPnl, fromDisplay, toDisplay) {
        val fromIso = IndianFormatters.displayToIso(fromDisplay)
        val toIso = IndianFormatters.displayToIso(toDisplay)
        snapshot.dailyPnl.filter { row ->
            (fromIso == null || row.dateIso >= fromIso) && (toIso == null || row.dateIso <= toIso)
        }.reversed()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("daily_pnl_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "Daily Profit & Loss",
                subtitle = "COGS-based Gross Profit • Monthly Fixed Expenses allocated per day without double counting",
                trailing = {
                    ExportActionButtons(
                        onExportCsv = { onExportCsv(BackupAndExportManager.dailyPnlReport(snapshot)) },
                        onExportPdf = { onExportPdf(BackupAndExportManager.dailyPnlReport(snapshot)) }
                    )
                }
            )
        }
        item {
            DateRangeFilterBar(fromDisplay, { fromDisplay = it }, toDisplay, { toDisplay = it }, { fromDisplay = ""; toDisplay = "" })
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                    title = "No daily P&L activity",
                    subtitle = "Sales, returns, and expenses will automatically populate daily P&L rows."
                )
            }
        } else {
            items(filtered, key = { it.dateIso }) { row ->
                LedgerCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(IndianFormatters.isoToDisplay(row.dateIso), style = MaterialTheme.typography.titleMedium)
                        StatusPill(
                            text = "Day P&L: ${IndianFormatters.formatInr(row.netProfit)}",
                            textColor = if (row.netProfit >= 0) ext.profit else ext.loss,
                            bgColor = if (row.netProfit >= 0) ext.profitContainer else ext.lossContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    KeyValueLine("Opening Cumulative P&L", IndianFormatters.formatInr(row.openingPnl))
                    KeyValueLine("Sales", IndianFormatters.formatInr(row.sales))
                    if (row.salesReturns > 0) KeyValueLine("Less: Sales Returns", "-${IndianFormatters.formatInr(row.salesReturns)}", ext.loss)
                    KeyValueLine("Net Sales (Taxable)", IndianFormatters.formatInr(row.netSales), bold = true)
                    KeyValueLine("Less: COGS (Weighted Avg)", IndianFormatters.formatInr(row.cogs))
                    KeyValueLine("Gross Profit", IndianFormatters.formatInr(row.grossProfit), if (row.grossProfit >= 0) ext.profit else ext.loss, bold = true)
                    KeyValueLine("Fixed Expense Allocation (Daily)", IndianFormatters.formatInr(row.fixedExpenseAllocated))
                    KeyValueLine("Variable Expenses", IndianFormatters.formatInr(row.variableExpenses))
                    DividerLine()
                    KeyValueLine("Cumulative P&L Till Date", IndianFormatters.formatInr(row.cumulativePnl), if (row.cumulativePnl >= 0) ext.profit else ext.loss, bold = true)
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

// ==================== MODULE 14: MONTHLY PROFIT & LOSS ====================
@Composable
fun MonthlyPnlScreen(
    snapshot: AccountingSnapshot,
    onExportCsv: (ExportReportSpec) -> Unit,
    onExportPdf: (ExportReportSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAccountingColors.current
    val rows = snapshot.monthlyPnl
    val totalNetSales = rows.sumOf { it.netSales }
    val totalGrossProfit = rows.sumOf { it.grossProfit }
    val totalNetProfit = rows.sumOf { it.netProfit }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("monthly_pnl_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "Monthly Profit & Loss",
                subtitle = "FY ${snapshot.activeFinancialYear} • Profit Margin % & Monthly Comparison",
                trailing = {
                    ExportActionButtons(
                        onExportCsv = { onExportCsv(BackupAndExportManager.monthlyPnlReport(snapshot)) },
                        onExportPdf = { onExportPdf(BackupAndExportManager.monthlyPnlReport(snapshot)) }
                    )
                }
            )
        }
        item {
            LedgerCard {
                KeyValueLine("Total Net Sales", IndianFormatters.formatInr(totalNetSales))
                KeyValueLine("Total Gross Profit", IndianFormatters.formatInr(totalGrossProfit), if (totalGrossProfit >= 0) ext.profit else ext.loss)
                KeyValueLine("Total Net Profit / Loss", IndianFormatters.formatInr(totalNetProfit), if (totalNetProfit >= 0) ext.profit else ext.loss, bold = true)
            }
        }
        item {
            SignedPnlBarChart(
                title = "Monthly Net Profit / Loss Comparison",
                points = rows.map { ChartPoint(it.monthLabel.take(3), it.netProfit) }
            )
        }
        if (rows.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.StackedBarChart,
                    title = "No monthly P&L data",
                    subtitle = "Record sales, purchases, and expenses to see monthly profitability."
                )
            }
        } else {
            items(rows.reversed(), key = { it.monthKey }) { row ->
                LedgerCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(row.monthLabel, style = MaterialTheme.typography.titleMedium)
                        StatusPill(
                            text = "Margin ${row.profitMarginPercent}%",
                            textColor = if (row.netProfit >= 0) ext.profit else ext.loss,
                            bgColor = if (row.netProfit >= 0) ext.profitContainer else ext.lossContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    KeyValueLine("Total Sales", IndianFormatters.formatInr(row.totalSales))
                    KeyValueLine("Sales Returns", IndianFormatters.formatInr(row.salesReturns))
                    KeyValueLine("Net Sales", IndianFormatters.formatInr(row.netSales), bold = true)
                    KeyValueLine("Purchases (Net)", IndianFormatters.formatInr(row.purchases))
                    KeyValueLine("Closing Stock Value", IndianFormatters.formatInr(row.closingStockValue))
                    KeyValueLine("Cost of Goods Sold (COGS)", IndianFormatters.formatInr(row.cogs))
                    KeyValueLine("Gross Profit", IndianFormatters.formatInr(row.grossProfit), if (row.grossProfit >= 0) ext.profit else ext.loss, bold = true)
                    KeyValueLine("Fixed Expenses", IndianFormatters.formatInr(row.fixedExpenses))
                    KeyValueLine("Variable Expenses", IndianFormatters.formatInr(row.variableExpenses))
                    DividerLine()
                    KeyValueLine("Net Profit / Loss", IndianFormatters.formatInr(row.netProfit), if (row.netProfit >= 0) ext.profit else ext.loss, bold = true)
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

// ==================== MODULE 15: PARTY LEDGER ====================
@Composable
fun PartyLedgerScreen(
    snapshot: AccountingSnapshot,
    onExportCsv: (ExportReportSpec) -> Unit,
    onExportPdf: (ExportReportSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAccountingColors.current
    var selectedPartyId by remember(snapshot.parties) { mutableStateOf(snapshot.parties.firstOrNull()?.id ?: -1L) }
    var fromDisplay by remember { mutableStateOf("") }
    var toDisplay by remember { mutableStateOf("") }

    val selectedParty = snapshot.parties.firstOrNull { it.id == selectedPartyId } ?: snapshot.parties.firstOrNull()
    val ledger = selectedParty?.let { snapshot.partyLedgers[it.id] }

    val filteredEntries = remember(ledger, fromDisplay, toDisplay) {
        val fromIso = IndianFormatters.displayToIso(fromDisplay)
        val toIso = IndianFormatters.displayToIso(toDisplay)
        ledger?.entries.orEmpty().filter { e ->
            (fromIso == null || e.dateIso >= fromIso) && (toIso == null || e.dateIso <= toIso)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("party_ledger_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "Party Ledger",
                subtitle = "Running Debit / Credit account statement per customer or supplier",
                trailing = {
                    if (ledger != null) {
                        ExportActionButtons(
                            onExportCsv = { onExportCsv(BackupAndExportManager.partyLedgerReport(ledger, snapshot.activeFinancialYear)) },
                            onExportPdf = { onExportPdf(BackupAndExportManager.partyLedgerReport(ledger, snapshot.activeFinancialYear)) }
                        )
                    }
                }
            )
        }

        if (snapshot.parties.isEmpty() || ledger == null) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.MenuBook,
                    title = "No parties available",
                    subtitle = "Add a customer or supplier in Party Master to inspect their ledger."
                )
            }
        } else {
            item {
                DropdownSelectorField(
                    label = "Select Party",
                    selectedText = "${ledger.party.name} (${ledger.party.partyCode} • ${ledger.party.partyType})",
                    options = snapshot.parties,
                    optionLabel = { "${it.name} (${it.partyCode} • ${it.partyType})" },
                    onSelect = { selectedPartyId = it.id }
                )
                Spacer(modifier = Modifier.height(8.dp))
                DateRangeFilterBar(fromDisplay, { fromDisplay = it }, toDisplay, { toDisplay = it }, { fromDisplay = ""; toDisplay = "" })
            }

            item {
                val closeLabel = "${IndianFormatters.formatInr(abs(ledger.closingBalanceSigned))} ${if (ledger.closingBalanceSigned >= 0) "Dr (Receivable)" else "Cr (Payable)"}"
                val openLabel = "${IndianFormatters.formatInr(abs(ledger.openingBalanceSigned))} ${if (ledger.openingBalanceSigned >= 0) "Dr" else "Cr"}"
                LedgerCard {
                    KeyValueLine("Opening Balance", openLabel)
                    KeyValueLine("Sales / Sales Returns", "${IndianFormatters.formatInr(ledger.totalSales)} / ${IndianFormatters.formatInr(ledger.totalSalesReturn)}")
                    KeyValueLine("Purchases / Pur. Returns", "${IndianFormatters.formatInr(ledger.totalPurchase)} / ${IndianFormatters.formatInr(ledger.totalPurchaseReturn)}")
                    KeyValueLine("Receipts / Payments", "${IndianFormatters.formatInr(ledger.totalReceipts)} / ${IndianFormatters.formatInr(ledger.totalPayments)}")
                    DividerLine()
                    KeyValueLine("Total Debit / Credit", "${IndianFormatters.formatInr(ledger.totalDebit)} / ${IndianFormatters.formatInr(ledger.totalCredit)}")
                    KeyValueLine(
                        "Closing Balance",
                        closeLabel,
                        valueColor = if (ledger.closingBalanceSigned > 0) ext.warning else if (ledger.closingBalanceSigned < 0) ext.loss else ext.profit,
                        bold = true
                    )
                }
            }

            if (filteredEntries.isEmpty()) {
                item {
                    LedgerCard {
                        Text(
                            "No transactions for this party in the selected date range.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filteredEntries) { entry ->
                    LedgerCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(entry.voucherNumber, style = MaterialTheme.typography.titleSmall)
                                StatusPill(entry.voucherTypeLabel, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
                                if (entry.isSample) SampleTagBadge()
                            }
                            Text(IndianFormatters.isoToDisplay(entry.dateIso), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(entry.particulars, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Dr: ${if (entry.debit > 0) IndianFormatters.formatInr(entry.debit) else "—"}", style = MonoNumberStyle, color = ext.warning)
                            Text("Cr: ${if (entry.credit > 0) IndianFormatters.formatInr(entry.credit) else "—"}", style = MonoNumberStyle, color = ext.profit)
                            Text(
                                "Bal: ${IndianFormatters.formatInr(abs(entry.runningBalanceSigned))} ${if (entry.runningBalanceSigned >= 0) "Dr" else "Cr"}",
                                style = MonoNumberStyle,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

// ==================== MODULE 16: ITEM-WISE SALES REPORT ====================
@Composable
fun ItemSalesReportScreen(
    snapshot: AccountingSnapshot,
    onExportCsv: (ExportReportSpec) -> Unit,
    onExportPdf: (ExportReportSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAccountingColors.current
    var search by remember { mutableStateOf("") }
    val filtered = remember(snapshot.itemSalesReport, search) {
        val q = search.trim()
        snapshot.itemSalesReport.filter {
            q.isBlank() || it.itemName.contains(q, true) || it.itemCode.contains(q, true) || it.category.contains(q, true)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("item_sales_report_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "Item-wise Sales Report",
                subtitle = "Net quantity sold, revenue, COGS & profit margin per item",
                trailing = {
                    ExportActionButtons(
                        onExportCsv = { onExportCsv(BackupAndExportManager.itemSalesReport(snapshot)) },
                        onExportPdf = { onExportPdf(BackupAndExportManager.itemSalesReport(snapshot)) }
                    )
                }
            )
        }
        item { SearchBarField(search, { search = it }, "Filter items by name, code, or category…") }
        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(Icons.Filled.Analytics, "No item sales yet", "Create sales invoices to see item-wise margins.")
            }
        } else {
            items(filtered, key = { it.itemId }) { row ->
                LedgerCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(row.itemName, style = MaterialTheme.typography.titleMedium)
                            Text("${row.itemCode} • ${row.category}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(
                            text = "${row.marginPercent}% GP",
                            textColor = if (row.grossProfit >= 0) ext.profit else ext.loss,
                            bgColor = if (row.grossProfit >= 0) ext.profitContainer else ext.lossContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    KeyValueLine("Sold / Returned / Net Qty", "${IndianFormatters.formatQty(row.soldQty)} / ${IndianFormatters.formatQty(row.returnedQty)} / ${IndianFormatters.formatQty(row.netQty)} ${row.unit}")
                    KeyValueLine("Taxable Sales + GST", "${IndianFormatters.formatInr(row.taxableSales)} + ${IndianFormatters.formatInr(row.gstTotal)}")
                    KeyValueLine("COGS (Weighted Avg)", IndianFormatters.formatInr(row.cogs))
                    KeyValueLine("Gross Profit", IndianFormatters.formatInr(row.grossProfit), if (row.grossProfit >= 0) ext.profit else ext.loss, bold = true)
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

// ==================== MODULE 17: PARTY-WISE SALES REPORT ====================
@Composable
fun PartySalesReportScreen(
    snapshot: AccountingSnapshot,
    onExportCsv: (ExportReportSpec) -> Unit,
    onExportPdf: (ExportReportSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAccountingColors.current
    var search by remember { mutableStateOf("") }
    val filtered = remember(snapshot.partySalesReport, search) {
        val q = search.trim()
        snapshot.partySalesReport.filter {
            q.isBlank() || it.partyName.contains(q, true) || it.partyCode.contains(q, true) || it.state.contains(q, true)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("party_sales_report_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "Party-wise Sales Report",
                subtitle = "Customer billing, returns, collections & credit limit exposure",
                trailing = {
                    ExportActionButtons(
                        onExportCsv = { onExportCsv(BackupAndExportManager.partySalesReport(snapshot)) },
                        onExportPdf = { onExportPdf(BackupAndExportManager.partySalesReport(snapshot)) }
                    )
                }
            )
        }
        item { SearchBarField(search, { search = it }, "Filter customers by name, code, or state…") }
        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(Icons.Filled.Assessment, "No customer sales data", "Create customers and sales invoices to populate this report.")
            }
        } else {
            items(filtered, key = { it.partyId }) { row ->
                val overLimit = row.creditLimit > 0 && row.outstandingBalance > row.creditLimit
                LedgerCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(row.partyName, style = MaterialTheme.typography.titleMedium)
                            Text("${row.partyCode} • ${row.state} • ${row.invoiceCount} invoices", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (overLimit) {
                            StatusPill("OVER LIMIT", ext.loss, ext.lossContainer)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    KeyValueLine("Gross Sales / Returns", "${IndianFormatters.formatInr(row.totalSales)} / ${IndianFormatters.formatInr(row.salesReturns)}")
                    KeyValueLine("Net Sales", IndianFormatters.formatInr(row.netSales), ext.profit, bold = true)
                    KeyValueLine("Total Receipts", IndianFormatters.formatInr(row.totalReceipts))
                    KeyValueLine(
                        "Outstanding / Limit",
                        "${IndianFormatters.formatInr(row.outstandingBalance)} / ${IndianFormatters.formatInr(row.creditLimit)}",
                        if (overLimit) ext.loss else ext.warning
                    )
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}
