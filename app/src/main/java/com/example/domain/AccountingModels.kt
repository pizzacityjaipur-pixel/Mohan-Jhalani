package com.example.domain

import com.example.data.db.AppSettingsEntity
import com.example.data.db.CashFlowVoucherEntity
import com.example.data.db.CompanyProfileEntity
import com.example.data.db.ExpenseEntity
import com.example.data.db.ItemEntity
import com.example.data.db.PartyEntity
import com.example.data.db.StockAdjustmentEntity
import com.example.data.db.VoucherWithLines

data class ChartPoint(
    val label: String,
    val primaryValue: Double,
    val secondaryValue: Double = 0.0
)

data class StockRegisterRow(
    val item: ItemEntity,
    val openingStock: Double,
    val openingValue: Double,
    val purchaseQty: Double,
    val salesQty: Double,
    val salesReturnQty: Double,
    val purchaseReturnQty: Double,
    val stockInAdj: Double,
    val stockOutAdj: Double,
    val closingStock: Double,
    val weightedAvgCost: Double,
    val stockValue: Double,
    val isLowStock: Boolean
) {
    val netAdjustment: Double get() = stockInAdj - stockOutAdj
    val netReturnQty: Double get() = salesReturnQty - purchaseReturnQty
}

data class PartyLedgerEntry(
    val dateIso: String,
    val voucherNumber: String,
    val voucherTypeLabel: String,
    val particulars: String,
    val debit: Double,
    val credit: Double,
    val runningBalanceSigned: Double, // Positive = Debit (Receivable), Negative = Credit (Payable)
    val isSample: Boolean
)

data class PartyLedgerReport(
    val party: PartyEntity,
    val openingBalanceSigned: Double,
    val totalSales: Double,
    val totalPurchase: Double,
    val totalSalesReturn: Double,
    val totalPurchaseReturn: Double,
    val totalReceipts: Double,
    val totalPayments: Double,
    val totalDebit: Double,
    val totalCredit: Double,
    val closingBalanceSigned: Double,
    val entries: List<PartyLedgerEntry>
)

data class DailyPnlRow(
    val dateIso: String,
    val openingPnl: Double,
    val sales: Double,
    val salesReturns: Double,
    val netSales: Double,
    val cogs: Double,
    val grossProfit: Double,
    val fixedExpenseAllocated: Double,
    val variableExpenses: Double,
    val otherExpenses: Double,
    val netProfit: Double,
    val cumulativePnl: Double
)

data class MonthlyPnlRow(
    val monthKey: String,
    val monthLabel: String,
    val totalSales: Double,
    val salesReturns: Double,
    val netSales: Double,
    val purchases: Double,
    val closingStockValue: Double,
    val cogs: Double,
    val grossProfit: Double,
    val fixedExpenses: Double,
    val variableExpenses: Double,
    val otherExpenses: Double,
    val netProfit: Double,
    val profitMarginPercent: Double
)

data class ItemSalesRow(
    val itemId: Long,
    val itemCode: String,
    val itemName: String,
    val category: String,
    val unit: String,
    val soldQty: Double,
    val returnedQty: Double,
    val netQty: Double,
    val grossSales: Double,
    val discountTotal: Double,
    val taxableSales: Double,
    val gstTotal: Double,
    val netSalesWithTax: Double,
    val cogs: Double,
    val grossProfit: Double,
    val marginPercent: Double
)

data class PartySalesRow(
    val partyId: Long,
    val partyCode: String,
    val partyName: String,
    val state: String,
    val invoiceCount: Int,
    val totalSales: Double,
    val salesReturns: Double,
    val netSales: Double,
    val totalReceipts: Double,
    val outstandingBalance: Double,
    val creditLimit: Double
)

data class CashBankEntry(
    val dateIso: String,
    val voucherNumber: String,
    val particulars: String,
    val entryType: String,
    val paymentMode: String,
    val inflow: Double,
    val outflow: Double,
    val runningBalance: Double,
    val isTransfer: Boolean,
    val isSample: Boolean
)

data class CashBankBookReport(
    val accountName: String,
    val openingBalance: Double,
    val totalReceipts: Double,
    val totalPayments: Double,
    val netTransfers: Double,
    val closingBalance: Double,
    val entries: List<CashBankEntry>
)

data class OutstandingRow(
    val voucherId: Long,
    val partyId: Long,
    val partyName: String,
    val voucherNumber: String,
    val dateIso: String,
    val invoiceAmount: Double,
    val settledAmount: Double,
    val balanceAmount: Double,
    val dueDays: Int,
    val isOverdue: Boolean,
    val isSample: Boolean
)

data class GstPeriodRow(
    val periodKey: String,
    val periodLabel: String,
    val taxableSales: Double,
    val outputCgst: Double,
    val outputSgst: Double,
    val outputIgst: Double,
    val salesReturnGst: Double,
    val purchaseTaxable: Double,
    val inputCgst: Double,
    val inputSgst: Double,
    val inputIgst: Double,
    val purchaseReturnGst: Double
) {
    val netOutputGst: Double get() = outputCgst + outputSgst + outputIgst - salesReturnGst
    val netInputGst: Double get() = inputCgst + inputSgst + inputIgst - purchaseReturnGst
    val netGstPayable: Double get() = netOutputGst - netInputGst // Positive = Payable, Negative = ITC Credit
}

data class GstSummaryReport(
    val totalTaxableSales: Double,
    val outputCgst: Double,
    val outputSgst: Double,
    val outputIgst: Double,
    val salesReturnGst: Double,
    val totalPurchaseTaxable: Double,
    val inputCgst: Double,
    val inputSgst: Double,
    val inputIgst: Double,
    val purchaseReturnGst: Double,
    val netGstPayable: Double,
    val dateWise: List<GstPeriodRow>,
    val monthWise: List<GstPeriodRow>
)

data class JournalPostingLine(
    val account: String,
    val debit: Double = 0.0,
    val credit: Double = 0.0
)

data class JournalEntry(
    val dateIso: String,
    val voucherNumber: String,
    val narration: String,
    val lines: List<JournalPostingLine>
) {
    val totalDebit: Double get() = lines.sumOf { it.debit }
    val totalCredit: Double get() = lines.sumOf { it.credit }
}

data class IntegrityIssue(
    val severity: String, // OK, WARNING, ERROR
    val title: String,
    val detail: String
)

data class IntegrityCheckResult(
    val checkedAtMillis: Long,
    val totalJournalEntries: Int,
    val trialBalanceDebit: Double,
    val trialBalanceCredit: Double,
    val isTrialBalanceBalanced: Boolean,
    val issues: List<IntegrityIssue>
)

data class DashboardMetrics(
    val referenceDateIso: String,
    val todaysSales: Double,
    val todaysPurchases: Double,
    val todaysReceipts: Double,
    val todaysPayments: Double,
    val todaysExpenses: Double,
    val grossProfit: Double,
    val netProfit: Double,
    val cashBalance: Double,
    val bankBalance: Double,
    val customerOutstanding: Double,
    val supplierOutstanding: Double,
    val currentStockValue: Double,
    val mtdSales: Double,
    val mtdProfit: Double,
    val totalProfitLossTillDate: Double,
    val salesPurchaseChart: List<ChartPoint>,
    val monthlyPnlChart: List<ChartPoint>,
    val cashFlowChart: List<ChartPoint>,
    val topSellingItems: List<ItemSalesRow>,
    val topCustomers: List<PartySalesRow>,
    val lowStockItems: List<StockRegisterRow>,
    val overdueCustomers: List<OutstandingRow>,
    val overdueSuppliers: List<OutstandingRow>,
    val backupReminderDue: Boolean
)

data class AccountingSnapshot(
    val company: CompanyProfileEntity,
    val settings: AppSettingsEntity,
    val activeFinancialYear: String,
    val parties: List<PartyEntity>,
    val items: List<ItemEntity>,
    val vouchers: List<VoucherWithLines>,
    val cashFlowVouchers: List<CashFlowVoucherEntity>,
    val expenses: List<ExpenseEntity>,
    val stockAdjustments: List<StockAdjustmentEntity>,
    val stockRegister: List<StockRegisterRow>,
    val partyLedgers: Map<Long, PartyLedgerReport>,
    val dailyPnl: List<DailyPnlRow>,
    val monthlyPnl: List<MonthlyPnlRow>,
    val itemSalesReport: List<ItemSalesRow>,
    val partySalesReport: List<PartySalesRow>,
    val cashBook: CashBankBookReport,
    val bankBook: CashBankBookReport,
    val customerOutstandings: List<OutstandingRow>,
    val supplierOutstandings: List<OutstandingRow>,
    val gstSummary: GstSummaryReport,
    val journalEntries: List<JournalEntry>,
    val dashboard: DashboardMetrics,
    val integrityResult: IntegrityCheckResult,
    val hasSampleData: Boolean
)
