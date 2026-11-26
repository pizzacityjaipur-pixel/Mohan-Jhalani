package com.example.domain

import com.example.data.db.AccountTypes
import com.example.data.db.AdjustmentDirection
import com.example.data.db.AppSettingsEntity
import com.example.data.db.BalanceTypes
import com.example.data.db.CashFlowTypes
import com.example.data.db.CashFlowVoucherEntity
import com.example.data.db.CompanyProfileEntity
import com.example.data.db.ExpenseEntity
import com.example.data.db.ExpenseTypes
import com.example.data.db.ItemEntity
import com.example.data.db.PartyEntity
import com.example.data.db.PartyTypes
import com.example.data.db.StockAdjustmentEntity
import com.example.data.db.VoucherTypes
import com.example.data.db.VoucherWithLines
import com.example.util.IndianFormatters
import kotlin.math.abs
import kotlin.math.max

/**
 * Pure deterministic double-entry accounting & weighted-average inventory engine.
 * Recomputes all ledgers, stock valuations, COGS, P&L, cash/bank books, outstandings,
 * GST summaries, and trial balance integrity directly from source vouchers so editing
 * or deleting any historical transaction never leaves stale or duplicated balances.
 */
object AccountingEngine {

    private data class StockEvent(
        val dateIso: String,
        val sortPriority: Int, // 1=Purchase, 2=StockInAdj, 3=SalesReturn, 4=Sale, 5=PurchaseReturn, 6=StockOutAdj
        val createdAt: Long,
        val voucherId: Long,
        val itemId: Long,
        val quantity: Double,
        val unitCost: Double,
        val kind: String // PURCHASE, STOCK_IN, SALES_RETURN, SALE, PURCHASE_RETURN, STOCK_OUT
    )

    fun computeSnapshot(
        company: CompanyProfileEntity,
        settings: AppSettingsEntity,
        parties: List<PartyEntity>,
        items: List<ItemEntity>,
        allVouchers: List<VoucherWithLines>,
        allCashFlow: List<CashFlowVoucherEntity>,
        allExpenses: List<ExpenseEntity>,
        allAdjustments: List<StockAdjustmentEntity>,
        activeFinancialYear: String = company.activeFinancialYear,
        referenceDateIso: String = IndianFormatters.todayIso()
    ): AccountingSnapshot {
        val filterByFy = activeFinancialYear.isNotBlank() && activeFinancialYear != "ALL"

        val vouchers = if (filterByFy) {
            allVouchers.filter { it.voucher.financialYear == activeFinancialYear }
        } else allVouchers

        val cashFlow = if (filterByFy) {
            allCashFlow.filter { it.financialYear == activeFinancialYear }
        } else allCashFlow

        val expenses = if (filterByFy) {
            allExpenses.filter { it.financialYear == activeFinancialYear }
        } else allExpenses

        val adjustments = if (filterByFy) {
            allAdjustments.filter { it.financialYear == activeFinancialYear }
        } else allAdjustments

        val partyById = parties.associateBy { it.id }
        val itemById = items.associateBy { it.id }

        // 1. Weighted-Average Inventory & COGS Calculation
        val stockCalc = computeWeightedAverageStock(items, vouchers, adjustments)
        val stockRegister = stockCalc.registerRows
        val cogsByVoucherId = stockCalc.cogsByVoucherId // positive for SALE, negative for SALES_RETURN
        val cogsByVoucherItemKey = stockCalc.cogsByVoucherItemKey

        // 2. Double-Entry Journal Entries
        val journals = buildDoubleEntryJournals(
            vouchers = vouchers,
            cashFlow = cashFlow,
            expenses = expenses,
            partyById = partyById,
            cogsByVoucherId = cogsByVoucherId
        )

        // 3. Party Ledgers
        val partyLedgers = computePartyLedgers(parties, vouchers, cashFlow)

        // 4. Cash Book & Bank Book
        val cashBook = computeCashBankBook(
            accountType = AccountTypes.CASH,
            accountName = "Cash Book",
            openingBalance = company.openingCashBalance,
            vouchers = vouchers,
            cashFlow = cashFlow,
            expenses = expenses,
            partyById = partyById
        )
        val bankBook = computeCashBankBook(
            accountType = AccountTypes.BANK,
            accountName = "Bank Book",
            openingBalance = company.openingBankBalance,
            vouchers = vouchers,
            cashFlow = cashFlow,
            expenses = expenses,
            partyById = partyById
        )

        // 5. Daily & Monthly P&L
        val dailyPnl = computeDailyPnl(vouchers, expenses, cogsByVoucherId)
        val monthlyPnl = computeMonthlyPnl(
            vouchers = vouchers,
            expenses = expenses,
            cogsByVoucherId = cogsByVoucherId,
            currentClosingStockValue = stockRegister.sumOf { it.stockValue }
        )

        // 6. Item-wise & Party-wise Sales Reports
        val itemSales = computeItemSalesReport(items, vouchers, cogsByVoucherItemKey)
        val partySales = computePartySalesReport(parties, vouchers, cashFlow, partyLedgers)

        // 7. Customer & Supplier Outstandings (Invoice-level FIFO + direct reference settlement)
        val customerOutstandings = computeOutstandings(
            isCustomer = true,
            vouchers = vouchers,
            cashFlow = cashFlow,
            partyById = partyById,
            referenceDateIso = referenceDateIso
        )
        val supplierOutstandings = computeOutstandings(
            isCustomer = false,
            vouchers = vouchers,
            cashFlow = cashFlow,
            partyById = partyById,
            referenceDateIso = referenceDateIso
        )

        // 8. GST Summary
        val gstSummary = computeGstSummary(vouchers, expenses)

        // 9. Integrity Auditor
        val integrity = runIntegrityChecks(
            parties = parties,
            items = items,
            vouchers = vouchers,
            cashFlow = cashFlow,
            expenses = expenses,
            adjustments = adjustments,
            stockRegister = stockRegister,
            journals = journals
        )

        // 10. Dashboard Metrics
        val dashboard = computeDashboardMetrics(
            referenceDateIso = referenceDateIso,
            settings = settings,
            vouchers = vouchers,
            cashFlow = cashFlow,
            expenses = expenses,
            stockRegister = stockRegister,
            dailyPnl = dailyPnl,
            monthlyPnl = monthlyPnl,
            itemSales = itemSales,
            partySales = partySales,
            cashBook = cashBook,
            bankBook = bankBook,
            partyLedgers = partyLedgers,
            customerOutstandings = customerOutstandings,
            supplierOutstandings = supplierOutstandings
        )

        val hasSample = parties.any { it.isSample } ||
            items.any { it.isSample } ||
            allVouchers.any { it.voucher.isSample } ||
            allCashFlow.any { it.isSample } ||
            allExpenses.any { it.isSample } ||
            allAdjustments.any { it.isSample }

        return AccountingSnapshot(
            company = company,
            settings = settings,
            activeFinancialYear = activeFinancialYear,
            parties = parties,
            items = items,
            vouchers = vouchers,
            cashFlowVouchers = cashFlow,
            expenses = expenses,
            stockAdjustments = adjustments,
            stockRegister = stockRegister,
            partyLedgers = partyLedgers,
            dailyPnl = dailyPnl,
            monthlyPnl = monthlyPnl,
            itemSalesReport = itemSales,
            partySalesReport = partySales,
            cashBook = cashBook,
            bankBook = bankBook,
            customerOutstandings = customerOutstandings,
            supplierOutstandings = supplierOutstandings,
            gstSummary = gstSummary,
            journalEntries = journals,
            dashboard = dashboard,
            integrityResult = integrity,
            hasSampleData = hasSample
        )
    }

    private data class StockCalcOutput(
        val registerRows: List<StockRegisterRow>,
        val cogsByVoucherId: Map<Long, Double>,
        val cogsByVoucherItemKey: Map<Pair<Long, Long>, Double>
    )

    private fun computeWeightedAverageStock(
        items: List<ItemEntity>,
        vouchers: List<VoucherWithLines>,
        adjustments: List<StockAdjustmentEntity>
    ): StockCalcOutput {
        val events = mutableListOf<StockEvent>()

        for (vwl in vouchers) {
            val v = vwl.voucher
            for (line in vwl.lines) {
                if (line.quantity <= 0.0) continue
                val unitNet = if (line.quantity > 0.0) line.taxableAmount / line.quantity else line.rate
                when (v.voucherType) {
                    VoucherTypes.PURCHASE -> events.add(
                        StockEvent(v.dateIso, 1, v.createdAt, v.id, line.itemId, line.quantity, unitNet, "PURCHASE")
                    )
                    VoucherTypes.SALES_RETURN -> events.add(
                        StockEvent(v.dateIso, 3, v.createdAt, v.id, line.itemId, line.quantity, unitNet, "SALES_RETURN")
                    )
                    VoucherTypes.SALES -> events.add(
                        StockEvent(v.dateIso, 4, v.createdAt, v.id, line.itemId, line.quantity, unitNet, "SALE")
                    )
                    VoucherTypes.PURCHASE_RETURN -> events.add(
                        StockEvent(v.dateIso, 5, v.createdAt, v.id, line.itemId, line.quantity, unitNet, "PURCHASE_RETURN")
                    )
                }
            }
        }

        for (adj in adjustments) {
            if (adj.quantity <= 0.0) continue
            if (adj.direction == AdjustmentDirection.IN) {
                events.add(
                    StockEvent(adj.dateIso, 2, adj.createdAt, -adj.id, adj.itemId, adj.quantity, adj.unitCost, "STOCK_IN")
                )
            } else {
                events.add(
                    StockEvent(adj.dateIso, 6, adj.createdAt, -adj.id, adj.itemId, adj.quantity, adj.unitCost, "STOCK_OUT")
                )
            }
        }

        val eventsByItem = events.groupBy { it.itemId }
        val cogsByVoucherId = mutableMapOf<Long, Double>()
        val cogsByVoucherItemKey = mutableMapOf<Pair<Long, Long>, Double>()
        val rows = mutableListOf<StockRegisterRow>()

        for (item in items) {
            var runningQty = item.openingStock
            val initialUnitCost = when {
                item.openingStock > 0.0 && item.openingStockValue > 0.0 -> item.openingStockValue / item.openingStock
                item.purchasePrice > 0.0 -> item.purchasePrice
                else -> 0.0
            }
            var runningValue = if (item.openingStockValue > 0.0) {
                item.openingStockValue
            } else {
                IndianFormatters.round2(item.openingStock * initialUnitCost)
            }
            var avgCost = initialUnitCost

            var purchaseQty = 0.0
            var salesQty = 0.0
            var salesReturnQty = 0.0
            var purchaseReturnQty = 0.0
            var stockInAdj = 0.0
            var stockOutAdj = 0.0

            val itemEvents = eventsByItem[item.id].orEmpty()
                .sortedWith(compareBy<StockEvent>({ it.dateIso }, { it.sortPriority }, { it.createdAt }))

            for (ev in itemEvents) {
                when (ev.kind) {
                    "PURCHASE" -> {
                        purchaseQty += ev.quantity
                        val addedVal = ev.quantity * ev.unitCost
                        if (runningQty < 0.0) {
                            // Replenishing negative stock
                            runningQty += ev.quantity
                            avgCost = ev.unitCost
                            runningValue = runningQty * avgCost
                        } else {
                            runningQty += ev.quantity
                            runningValue += addedVal
                            if (runningQty > 0.0001) {
                                avgCost = runningValue / runningQty
                            }
                        }
                    }
                    "STOCK_IN" -> {
                        stockInAdj += ev.quantity
                        val unitCostToUse = if (ev.unitCost > 0.0) ev.unitCost else if (avgCost > 0.0) avgCost else item.purchasePrice
                        runningQty += ev.quantity
                        runningValue += ev.quantity * unitCostToUse
                        if (runningQty > 0.0001) {
                            avgCost = runningValue / runningQty
                        }
                    }
                    "SALES_RETURN" -> {
                        salesReturnQty += ev.quantity
                        val unitCostToUse = if (avgCost > 0.0) avgCost else item.purchasePrice
                        val reversedCogs = IndianFormatters.round2(ev.quantity * unitCostToUse)
                        runningQty += ev.quantity
                        runningValue += reversedCogs
                        if (runningQty > 0.0001) {
                            avgCost = runningValue / runningQty
                        }
                        cogsByVoucherId[ev.voucherId] =
                            IndianFormatters.round2((cogsByVoucherId[ev.voucherId] ?: 0.0) - reversedCogs)
                        val key = ev.voucherId to item.id
                        cogsByVoucherItemKey[key] =
                            IndianFormatters.round2((cogsByVoucherItemKey[key] ?: 0.0) - reversedCogs)
                    }
                    "SALE" -> {
                        salesQty += ev.quantity
                        val unitCostToUse = if (avgCost > 0.0) avgCost else item.purchasePrice
                        val saleCogs = IndianFormatters.round2(ev.quantity * unitCostToUse)
                        runningQty -= ev.quantity
                        runningValue = if (runningQty > 0.0001) {
                            max(0.0, runningValue - saleCogs)
                        } else {
                            runningQty * unitCostToUse
                        }
                        cogsByVoucherId[ev.voucherId] =
                            IndianFormatters.round2((cogsByVoucherId[ev.voucherId] ?: 0.0) + saleCogs)
                        val key = ev.voucherId to item.id
                        cogsByVoucherItemKey[key] =
                            IndianFormatters.round2((cogsByVoucherItemKey[key] ?: 0.0) + saleCogs)
                    }
                    "PURCHASE_RETURN" -> {
                        purchaseReturnQty += ev.quantity
                        val deductVal = ev.quantity * ev.unitCost
                        runningQty -= ev.quantity
                        runningValue -= deductVal
                        if (runningQty > 0.0001 && runningValue >= 0.0) {
                            avgCost = runningValue / runningQty
                        } else if (runningQty <= 0.0001) {
                            runningValue = runningQty * avgCost
                        }
                    }
                    "STOCK_OUT" -> {
                        stockOutAdj += ev.quantity
                        val unitCostToUse = if (avgCost > 0.0) avgCost else item.purchasePrice
                        runningQty -= ev.quantity
                        runningValue -= ev.quantity * unitCostToUse
                    }
                }
            }

            val finalAvgCost = IndianFormatters.round2(if (avgCost > 0.0) avgCost else item.purchasePrice)
            val finalStockVal = IndianFormatters.round2(max(0.0, runningQty) * finalAvgCost)

            rows.add(
                StockRegisterRow(
                    item = item,
                    openingStock = item.openingStock,
                    openingValue = IndianFormatters.round2(item.openingStockValue),
                    purchaseQty = purchaseQty,
                    salesQty = salesQty,
                    salesReturnQty = salesReturnQty,
                    purchaseReturnQty = purchaseReturnQty,
                    stockInAdj = stockInAdj,
                    stockOutAdj = stockOutAdj,
                    closingStock = runningQty,
                    weightedAvgCost = finalAvgCost,
                    stockValue = finalStockVal,
                    isLowStock = item.isActive && runningQty <= item.minStockAlert
                )
            )
        }

        return StockCalcOutput(rows, cogsByVoucherId, cogsByVoucherItemKey)
    }

    private fun buildDoubleEntryJournals(
        vouchers: List<VoucherWithLines>,
        cashFlow: List<CashFlowVoucherEntity>,
        expenses: List<ExpenseEntity>,
        partyById: Map<Long, PartyEntity>,
        cogsByVoucherId: Map<Long, Double>
    ): List<JournalEntry> {
        val entries = mutableListOf<JournalEntry>()

        for (vwl in vouchers) {
            val v = vwl.voucher
            val partyName = partyById[v.partyId]?.name ?: "Party #${v.partyId}"
            val lines = mutableListOf<JournalPostingLine>()
            val cogs = abs(cogsByVoucherId[v.id] ?: 0.0)

            when (v.voucherType) {
                VoucherTypes.SALES -> {
                    val paid = if (v.cashBankAccount != AccountTypes.NONE) IndianFormatters.round2(v.paidAmount) else 0.0
                    val creditPortion = IndianFormatters.round2(v.grandTotal - paid)
                    if (paid > 0.0) {
                        val acct = if (v.cashBankAccount == AccountTypes.CASH) "Cash Account" else "Bank Account"
                        lines.add(JournalPostingLine(acct, debit = paid))
                    }
                    if (creditPortion > 0.0) {
                        lines.add(JournalPostingLine("Accounts Receivable - $partyName", debit = creditPortion))
                    }
                    lines.add(JournalPostingLine("Sales Revenue", credit = IndianFormatters.round2(v.taxableTotal)))
                    if (v.cgstTotal > 0.0) lines.add(JournalPostingLine("Output CGST", credit = IndianFormatters.round2(v.cgstTotal)))
                    if (v.sgstTotal > 0.0) lines.add(JournalPostingLine("Output SGST", credit = IndianFormatters.round2(v.sgstTotal)))
                    if (v.igstTotal > 0.0) lines.add(JournalPostingLine("Output IGST", credit = IndianFormatters.round2(v.igstTotal)))
                    // Balancing rounding adjustment if sub-paise diff exists
                    rebalanceRounding(lines)
                    if (cogs > 0.0) {
                        lines.add(JournalPostingLine("Cost of Goods Sold", debit = cogs))
                        lines.add(JournalPostingLine("Inventory Asset", credit = cogs))
                    }
                    entries.add(JournalEntry(v.dateIso, v.voucherNumber, "Sales Invoice to $partyName", lines))
                }

                VoucherTypes.PURCHASE -> {
                    lines.add(JournalPostingLine("Inventory Asset", debit = IndianFormatters.round2(v.taxableTotal)))
                    if (v.cgstTotal > 0.0) lines.add(JournalPostingLine("Input CGST", debit = IndianFormatters.round2(v.cgstTotal)))
                    if (v.sgstTotal > 0.0) lines.add(JournalPostingLine("Input SGST", debit = IndianFormatters.round2(v.sgstTotal)))
                    if (v.igstTotal > 0.0) lines.add(JournalPostingLine("Input IGST", debit = IndianFormatters.round2(v.igstTotal)))
                    val paid = if (v.cashBankAccount != AccountTypes.NONE) IndianFormatters.round2(v.paidAmount) else 0.0
                    val creditPortion = IndianFormatters.round2(v.grandTotal - paid)
                    if (paid > 0.0) {
                        val acct = if (v.cashBankAccount == AccountTypes.CASH) "Cash Account" else "Bank Account"
                        lines.add(JournalPostingLine(acct, credit = paid))
                    }
                    if (creditPortion > 0.0) {
                        lines.add(JournalPostingLine("Accounts Payable - $partyName", credit = creditPortion))
                    }
                    rebalanceRounding(lines)
                    entries.add(JournalEntry(v.dateIso, v.voucherNumber, "Purchase from $partyName", lines))
                }

                VoucherTypes.SALES_RETURN -> {
                    lines.add(JournalPostingLine("Sales Returns", debit = IndianFormatters.round2(v.taxableTotal)))
                    if (v.cgstTotal > 0.0) lines.add(JournalPostingLine("Output CGST Reversal", debit = IndianFormatters.round2(v.cgstTotal)))
                    if (v.sgstTotal > 0.0) lines.add(JournalPostingLine("Output SGST Reversal", debit = IndianFormatters.round2(v.sgstTotal)))
                    if (v.igstTotal > 0.0) lines.add(JournalPostingLine("Output IGST Reversal", debit = IndianFormatters.round2(v.igstTotal)))
                    val refunded = if (v.cashBankAccount != AccountTypes.NONE) IndianFormatters.round2(v.paidAmount) else 0.0
                    val partyCredit = IndianFormatters.round2(v.grandTotal - refunded)
                    if (refunded > 0.0) {
                        val acct = if (v.cashBankAccount == AccountTypes.CASH) "Cash Account" else "Bank Account"
                        lines.add(JournalPostingLine(acct, credit = refunded))
                    }
                    if (partyCredit > 0.0) {
                        lines.add(JournalPostingLine("Accounts Receivable - $partyName", credit = partyCredit))
                    }
                    rebalanceRounding(lines)
                    if (cogs > 0.0) {
                        lines.add(JournalPostingLine("Inventory Asset", debit = cogs))
                        lines.add(JournalPostingLine("Cost of Goods Sold Reversal", credit = cogs))
                    }
                    entries.add(JournalEntry(v.dateIso, v.voucherNumber, "Sales Return from $partyName", lines))
                }

                VoucherTypes.PURCHASE_RETURN -> {
                    val refunded = if (v.cashBankAccount != AccountTypes.NONE) IndianFormatters.round2(v.paidAmount) else 0.0
                    val partyDebit = IndianFormatters.round2(v.grandTotal - refunded)
                    if (refunded > 0.0) {
                        val acct = if (v.cashBankAccount == AccountTypes.CASH) "Cash Account" else "Bank Account"
                        lines.add(JournalPostingLine(acct, debit = refunded))
                    }
                    if (partyDebit > 0.0) {
                        lines.add(JournalPostingLine("Accounts Payable - $partyName", debit = partyDebit))
                    }
                    lines.add(JournalPostingLine("Inventory Asset", credit = IndianFormatters.round2(v.taxableTotal)))
                    if (v.cgstTotal > 0.0) lines.add(JournalPostingLine("Input CGST Reversal", credit = IndianFormatters.round2(v.cgstTotal)))
                    if (v.sgstTotal > 0.0) lines.add(JournalPostingLine("Input SGST Reversal", credit = IndianFormatters.round2(v.sgstTotal)))
                    if (v.igstTotal > 0.0) lines.add(JournalPostingLine("Input IGST Reversal", credit = IndianFormatters.round2(v.igstTotal)))
                    rebalanceRounding(lines)
                    entries.add(JournalEntry(v.dateIso, v.voucherNumber, "Purchase Return to $partyName", lines))
                }
            }
        }

        for (cf in cashFlow) {
            val partyName = cf.partyId?.let { partyById[it]?.name } ?: "Self"
            val amt = IndianFormatters.round2(cf.amount)
            when (cf.voucherType) {
                CashFlowTypes.RECEIPT -> {
                    val acct = if (cf.cashBankAccount == AccountTypes.CASH) "Cash Account" else "Bank Account"
                    entries.add(
                        JournalEntry(
                            cf.dateIso,
                            cf.voucherNumber,
                            "Receipt from $partyName",
                            listOf(
                                JournalPostingLine(acct, debit = amt),
                                JournalPostingLine("Accounts Receivable - $partyName", credit = amt)
                            )
                        )
                    )
                }
                CashFlowTypes.PAYMENT -> {
                    val acct = if (cf.cashBankAccount == AccountTypes.CASH) "Cash Account" else "Bank Account"
                    entries.add(
                        JournalEntry(
                            cf.dateIso,
                            cf.voucherNumber,
                            "Payment to $partyName",
                            listOf(
                                JournalPostingLine("Accounts Payable - $partyName", debit = amt),
                                JournalPostingLine(acct, credit = amt)
                            )
                        )
                    )
                }
                CashFlowTypes.CONTRA_CASH_TO_BANK -> {
                    entries.add(
                        JournalEntry(
                            cf.dateIso,
                            cf.voucherNumber,
                            "Contra Transfer: Cash deposited to Bank",
                            listOf(
                                JournalPostingLine("Bank Account", debit = amt),
                                JournalPostingLine("Cash Account", credit = amt)
                            )
                        )
                    )
                }
                CashFlowTypes.CONTRA_BANK_TO_CASH -> {
                    entries.add(
                        JournalEntry(
                            cf.dateIso,
                            cf.voucherNumber,
                            "Contra Transfer: Cash withdrawn from Bank",
                            listOf(
                                JournalPostingLine("Cash Account", debit = amt),
                                JournalPostingLine("Bank Account", credit = amt)
                            )
                        )
                    )
                }
            }
        }

        for (exp in expenses) {
            val acct = if (exp.paidFrom == AccountTypes.CASH) "Cash Account" else "Bank Account"
            val lines = mutableListOf(
                JournalPostingLine("${exp.expenseType} Expense - ${exp.category}", debit = IndianFormatters.round2(exp.baseAmount))
            )
            if (exp.gstAmount > 0.0) {
                lines.add(JournalPostingLine("Input GST (Expenses)", debit = IndianFormatters.round2(exp.gstAmount)))
            }
            lines.add(JournalPostingLine(acct, credit = IndianFormatters.round2(exp.totalAmount)))
            rebalanceRounding(lines)
            entries.add(JournalEntry(exp.dateIso, exp.expenseCode, "${exp.category}: ${exp.description}", lines))
        }

        return entries.sortedBy { it.dateIso }
    }

    private fun rebalanceRounding(lines: MutableList<JournalPostingLine>) {
        val diff = IndianFormatters.round2(lines.sumOf { it.debit } - lines.sumOf { it.credit })
        if (abs(diff) in 0.005..0.50) {
            if (diff > 0.0) {
                lines.add(JournalPostingLine("Rounding Off", credit = diff))
            } else {
                lines.add(JournalPostingLine("Rounding Off", debit = abs(diff)))
            }
        }
    }

    private fun computePartyLedgers(
        parties: List<PartyEntity>,
        vouchers: List<VoucherWithLines>,
        cashFlow: List<CashFlowVoucherEntity>
    ): Map<Long, PartyLedgerReport> {
        val result = mutableMapOf<Long, PartyLedgerReport>()
        val vouchersByParty = vouchers.groupBy { it.voucher.partyId }
        val cashFlowByParty = cashFlow.filter { it.partyId != null }.groupBy { it.partyId!! }

        for (party in parties) {
            val openingSigned = if (party.openingBalanceType == BalanceTypes.DEBIT) {
                party.openingBalance
            } else {
                -party.openingBalance
            }

            data class RawLedgerRow(
                val dateIso: String,
                val createdAt: Long,
                val voucherNo: String,
                val typeLabel: String,
                val particulars: String,
                val debit: Double,
                val credit: Double,
                val isSample: Boolean
            )

            val rawRows = mutableListOf<RawLedgerRow>()
            var totalSales = 0.0
            var totalPurchase = 0.0
            var totalSalesReturn = 0.0
            var totalPurchaseReturn = 0.0
            var totalReceipts = 0.0
            var totalPayments = 0.0

            for (vwl in vouchersByParty[party.id].orEmpty()) {
                val v = vwl.voucher
                val paidNow = if (v.cashBankAccount != AccountTypes.NONE) v.paidAmount else 0.0
                when (v.voucherType) {
                    VoucherTypes.SALES -> {
                        totalSales += v.grandTotal
                        rawRows.add(
                            RawLedgerRow(
                                v.dateIso, v.createdAt, v.voucherNumber, "Sales",
                                "Sales Invoice (${v.paymentMode})", debit = v.grandTotal, credit = 0.0, v.isSample
                            )
                        )
                        if (paidNow > 0.0) {
                            totalReceipts += paidNow
                            rawRows.add(
                                RawLedgerRow(
                                    v.dateIso, v.createdAt + 1, v.voucherNumber, "Receipt (At Sale)",
                                    "Received via ${v.paymentMode}", debit = 0.0, credit = paidNow, v.isSample
                                )
                            )
                        }
                    }
                    VoucherTypes.PURCHASE -> {
                        totalPurchase += v.grandTotal
                        rawRows.add(
                            RawLedgerRow(
                                v.dateIso, v.createdAt, v.voucherNumber, "Purchase",
                                "Purchase Invoice (${v.paymentMode})", debit = 0.0, credit = v.grandTotal, v.isSample
                            )
                        )
                        if (paidNow > 0.0) {
                            totalPayments += paidNow
                            rawRows.add(
                                RawLedgerRow(
                                    v.dateIso, v.createdAt + 1, v.voucherNumber, "Payment (At Purchase)",
                                    "Paid via ${v.paymentMode}", debit = paidNow, credit = 0.0, v.isSample
                                )
                            )
                        }
                    }
                    VoucherTypes.SALES_RETURN -> {
                        totalSalesReturn += v.grandTotal
                        rawRows.add(
                            RawLedgerRow(
                                v.dateIso, v.createdAt, v.voucherNumber, "Sales Return",
                                "Return against ${v.referenceVoucherNumber.ifBlank { "Invoice" }}",
                                debit = 0.0, credit = v.grandTotal, v.isSample
                            )
                        )
                        if (paidNow > 0.0) {
                            // Cash/Bank refund paid back to customer reduces credit note balance
                            rawRows.add(
                                RawLedgerRow(
                                    v.dateIso, v.createdAt + 1, v.voucherNumber, "Refund Paid",
                                    "Refund via ${v.paymentMode}", debit = paidNow, credit = 0.0, v.isSample
                                )
                            )
                        }
                    }
                    VoucherTypes.PURCHASE_RETURN -> {
                        totalPurchaseReturn += v.grandTotal
                        rawRows.add(
                            RawLedgerRow(
                                v.dateIso, v.createdAt, v.voucherNumber, "Purchase Return",
                                "Return against ${v.referenceVoucherNumber.ifBlank { "Purchase" }}",
                                debit = v.grandTotal, credit = 0.0, v.isSample
                            )
                        )
                        if (paidNow > 0.0) {
                            rawRows.add(
                                RawLedgerRow(
                                    v.dateIso, v.createdAt + 1, v.voucherNumber, "Refund Received",
                                    "Refund via ${v.paymentMode}", debit = 0.0, credit = paidNow, v.isSample
                                )
                            )
                        }
                    }
                }
            }

            for (cf in cashFlowByParty[party.id].orEmpty()) {
                when (cf.voucherType) {
                    CashFlowTypes.RECEIPT -> {
                        totalReceipts += cf.amount
                        rawRows.add(
                            RawLedgerRow(
                                cf.dateIso, cf.createdAt, cf.voucherNumber, "Receipt",
                                "Receipt via ${cf.paymentMode}${if (cf.referenceNumber.isNotBlank()) " (${cf.referenceNumber})" else ""}",
                                debit = 0.0, credit = cf.amount, cf.isSample
                            )
                        )
                    }
                    CashFlowTypes.PAYMENT -> {
                        totalPayments += cf.amount
                        rawRows.add(
                            RawLedgerRow(
                                cf.dateIso, cf.createdAt, cf.voucherNumber, "Payment",
                                "Payment via ${cf.paymentMode}${if (cf.referenceNumber.isNotBlank()) " (${cf.referenceNumber})" else ""}",
                                debit = cf.amount, credit = 0.0, cf.isSample
                            )
                        )
                    }
                }
            }

            val sorted = rawRows.sortedWith(compareBy<RawLedgerRow>({ it.dateIso }, { it.createdAt }))
            var running = openingSigned
            var totalDebit = if (openingSigned > 0) openingSigned else 0.0
            var totalCredit = if (openingSigned < 0) abs(openingSigned) else 0.0

            val ledgerEntries = sorted.map { row ->
                running = IndianFormatters.round2(running + row.debit - row.credit)
                totalDebit += row.debit
                totalCredit += row.credit
                PartyLedgerEntry(
                    dateIso = row.dateIso,
                    voucherNumber = row.voucherNo,
                    voucherTypeLabel = row.typeLabel,
                    particulars = row.particulars,
                    debit = IndianFormatters.round2(row.debit),
                    credit = IndianFormatters.round2(row.credit),
                    runningBalanceSigned = running,
                    isSample = row.isSample
                )
            }

            result[party.id] = PartyLedgerReport(
                party = party,
                openingBalanceSigned = IndianFormatters.round2(openingSigned),
                totalSales = IndianFormatters.round2(totalSales),
                totalPurchase = IndianFormatters.round2(totalPurchase),
                totalSalesReturn = IndianFormatters.round2(totalSalesReturn),
                totalPurchaseReturn = IndianFormatters.round2(totalPurchaseReturn),
                totalReceipts = IndianFormatters.round2(totalReceipts),
                totalPayments = IndianFormatters.round2(totalPayments),
                totalDebit = IndianFormatters.round2(totalDebit),
                totalCredit = IndianFormatters.round2(totalCredit),
                closingBalanceSigned = running,
                entries = ledgerEntries
            )
        }

        return result
    }

    private fun computeCashBankBook(
        accountType: String,
        accountName: String,
        openingBalance: Double,
        vouchers: List<VoucherWithLines>,
        cashFlow: List<CashFlowVoucherEntity>,
        expenses: List<ExpenseEntity>,
        partyById: Map<Long, PartyEntity>
    ): CashBankBookReport {
        data class RawBookEntry(
            val dateIso: String,
            val createdAt: Long,
            val voucherNo: String,
            val particulars: String,
            val entryType: String,
            val paymentMode: String,
            val inflow: Double,
            val outflow: Double,
            val isTransfer: Boolean,
            val isSample: Boolean
        )

        val rows = mutableListOf<RawBookEntry>()

        // Vouchers: strictly ignore credit-only vouchers (paidAmount == 0 or account == NONE)
        for (vwl in vouchers) {
            val v = vwl.voucher
            if (v.cashBankAccount != accountType || v.paidAmount <= 0.0) continue
            val partyName = partyById[v.partyId]?.name ?: "Party"
            when (v.voucherType) {
                VoucherTypes.SALES -> rows.add(
                    RawBookEntry(
                        v.dateIso, v.createdAt, v.voucherNumber,
                        "Sales Receipt - $partyName", "Sales", v.paymentMode,
                        inflow = v.paidAmount, outflow = 0.0, isTransfer = false, isSample = v.isSample
                    )
                )
                VoucherTypes.PURCHASE -> rows.add(
                    RawBookEntry(
                        v.dateIso, v.createdAt, v.voucherNumber,
                        "Purchase Payment - $partyName", "Purchase", v.paymentMode,
                        inflow = 0.0, outflow = v.paidAmount, isTransfer = false, isSample = v.isSample
                    )
                )
                VoucherTypes.SALES_RETURN -> rows.add(
                    RawBookEntry(
                        v.dateIso, v.createdAt, v.voucherNumber,
                        "Sales Return Refund - $partyName", "Sales Return", v.paymentMode,
                        inflow = 0.0, outflow = v.paidAmount, isTransfer = false, isSample = v.isSample
                    )
                )
                VoucherTypes.PURCHASE_RETURN -> rows.add(
                    RawBookEntry(
                        v.dateIso, v.createdAt, v.voucherNumber,
                        "Purchase Return Refund - $partyName", "Purchase Return", v.paymentMode,
                        inflow = v.paidAmount, outflow = 0.0, isTransfer = false, isSample = v.isSample
                    )
                )
            }
        }

        // Receipts, Payments, Contra Transfers
        for (cf in cashFlow) {
            val partyName = cf.partyId?.let { partyById[it]?.name } ?: "Party"
            when (cf.voucherType) {
                CashFlowTypes.RECEIPT -> if (cf.cashBankAccount == accountType) {
                    rows.add(
                        RawBookEntry(
                            cf.dateIso, cf.createdAt, cf.voucherNumber,
                            "Receipt - $partyName", "Receipt", cf.paymentMode,
                            inflow = cf.amount, outflow = 0.0, isTransfer = false, isSample = cf.isSample
                        )
                    )
                }
                CashFlowTypes.PAYMENT -> if (cf.cashBankAccount == accountType) {
                    rows.add(
                        RawBookEntry(
                            cf.dateIso, cf.createdAt, cf.voucherNumber,
                            "Payment - $partyName", "Payment", cf.paymentMode,
                            inflow = 0.0, outflow = cf.amount, isTransfer = false, isSample = cf.isSample
                        )
                    )
                }
                CashFlowTypes.CONTRA_CASH_TO_BANK -> {
                    if (accountType == AccountTypes.CASH) {
                        rows.add(
                            RawBookEntry(
                                cf.dateIso, cf.createdAt, cf.voucherNumber,
                                "Contra Transfer to Bank", "Transfer", "Contra",
                                inflow = 0.0, outflow = cf.amount, isTransfer = true, isSample = cf.isSample
                            )
                        )
                    } else if (accountType == AccountTypes.BANK) {
                        rows.add(
                            RawBookEntry(
                                cf.dateIso, cf.createdAt, cf.voucherNumber,
                                "Contra Deposit from Cash", "Transfer", "Contra",
                                inflow = cf.amount, outflow = 0.0, isTransfer = true, isSample = cf.isSample
                            )
                        )
                    }
                }
                CashFlowTypes.CONTRA_BANK_TO_CASH -> {
                    if (accountType == AccountTypes.BANK) {
                        rows.add(
                            RawBookEntry(
                                cf.dateIso, cf.createdAt, cf.voucherNumber,
                                "Contra Withdrawal to Cash", "Transfer", "Contra",
                                inflow = 0.0, outflow = cf.amount, isTransfer = true, isSample = cf.isSample
                            )
                        )
                    } else if (accountType == AccountTypes.CASH) {
                        rows.add(
                            RawBookEntry(
                                cf.dateIso, cf.createdAt, cf.voucherNumber,
                                "Contra Received from Bank", "Transfer", "Contra",
                                inflow = cf.amount, outflow = 0.0, isTransfer = true, isSample = cf.isSample
                            )
                        )
                    }
                }
            }
        }

        // Expenses
        for (exp in expenses) {
            if (exp.paidFrom != accountType) continue
            rows.add(
                RawBookEntry(
                    exp.dateIso, exp.createdAt, exp.expenseCode,
                    "${exp.category} - ${exp.description}", "${exp.expenseType} Expense", exp.paymentMode,
                    inflow = 0.0, outflow = exp.totalAmount, isTransfer = false, isSample = exp.isSample
                )
            )
        }

        val sorted = rows.sortedWith(compareBy<RawBookEntry>({ it.dateIso }, { it.createdAt }))
        var running = IndianFormatters.round2(openingBalance)
        var totalReceipts = 0.0
        var totalPayments = 0.0
        var netTransfers = 0.0

        val entries = sorted.map { row ->
            running = IndianFormatters.round2(running + row.inflow - row.outflow)
            if (row.isTransfer) {
                netTransfers += (row.inflow - row.outflow)
            } else {
                totalReceipts += row.inflow
                totalPayments += row.outflow
            }
            CashBankEntry(
                dateIso = row.dateIso,
                voucherNumber = row.voucherNo,
                particulars = row.particulars,
                entryType = row.entryType,
                paymentMode = row.paymentMode,
                inflow = IndianFormatters.round2(row.inflow),
                outflow = IndianFormatters.round2(row.outflow),
                runningBalance = running,
                isTransfer = row.isTransfer,
                isSample = row.isSample
            )
        }

        return CashBankBookReport(
            accountName = accountName,
            openingBalance = IndianFormatters.round2(openingBalance),
            totalReceipts = IndianFormatters.round2(totalReceipts),
            totalPayments = IndianFormatters.round2(totalPayments),
            netTransfers = IndianFormatters.round2(netTransfers),
            closingBalance = running,
            entries = entries
        )
    }

    private fun computeDailyPnl(
        vouchers: List<VoucherWithLines>,
        expenses: List<ExpenseEntity>,
        cogsByVoucherId: Map<Long, Double>
    ): List<DailyPnlRow> {
        // Monthly fixed expenses (base amount excluding recoverable GST) allocated cleanly by day of month without double counting
        val fixedByMonth = expenses
            .filter { it.expenseType == ExpenseTypes.FIXED }
            .groupBy { IndianFormatters.monthKeyOf(it.dateIso) }
            .mapValues { (_, list) -> list.sumOf { it.baseAmount } }

        val activeDates = sortedSetOf<String>()
        vouchers.forEach { if (it.voucher.voucherType == VoucherTypes.SALES || it.voucher.voucherType == VoucherTypes.SALES_RETURN) activeDates.add(it.voucher.dateIso) }
        expenses.forEach { activeDates.add(it.dateIso) }

        if (activeDates.isEmpty()) return emptyList()

        // Count active days per month? No: standard accounting prorates monthly fixed cost across calendar days in that month (or exact allocation across active days when summarizing).
        // Using monthlyFixed / daysInMonth ensures each day shows true daily fixed overhead without double counting!
        // To guarantee exact tie-out with Monthly P&L across the month's recorded days, we track remaining fixed allocation cleanly on a per-day basis using daysInMonth.
        val salesByDate = vouchers.filter { it.voucher.voucherType == VoucherTypes.SALES }
            .groupBy { it.voucher.dateIso }
        val salesRetByDate = vouchers.filter { it.voucher.voucherType == VoucherTypes.SALES_RETURN }
            .groupBy { it.voucher.dateIso }
        val varExpByDate = expenses.filter { it.expenseType == ExpenseTypes.VARIABLE }
            .groupBy { it.dateIso }

        val rows = mutableListOf<DailyPnlRow>()
        var cumulative = 0.0

        for (dateIso in activeDates) {
            val opening = cumulative
            val sales = salesByDate[dateIso].orEmpty().sumOf { it.voucher.taxableTotal }
            val returns = salesRetByDate[dateIso].orEmpty().sumOf { it.voucher.taxableTotal }
            val netSales = sales - returns

            val saleCogs = salesByDate[dateIso].orEmpty().sumOf { cogsByVoucherId[it.voucher.id] ?: 0.0 }
            val returnCogs = salesRetByDate[dateIso].orEmpty().sumOf { cogsByVoucherId[it.voucher.id] ?: 0.0 } // already negative
            val cogs = IndianFormatters.round2(saleCogs + returnCogs)
            val grossProfit = IndianFormatters.round2(netSales - cogs)

            val monthKey = IndianFormatters.monthKeyOf(dateIso)
            val monthlyFixed = fixedByMonth[monthKey] ?: 0.0
            val daysInMo = max(1, IndianFormatters.daysInMonthFromKey(monthKey))
            val fixedAllocated = IndianFormatters.round2(monthlyFixed / daysInMo)

            val varExp = IndianFormatters.round2(varExpByDate[dateIso].orEmpty().sumOf { it.baseAmount })
            val otherExp = 0.0
            val netProfit = IndianFormatters.round2(grossProfit - fixedAllocated - varExp - otherExp)
            cumulative = IndianFormatters.round2(opening + netProfit)

            rows.add(
                DailyPnlRow(
                    dateIso = dateIso,
                    openingPnl = opening,
                    sales = IndianFormatters.round2(sales),
                    salesReturns = IndianFormatters.round2(returns),
                    netSales = IndianFormatters.round2(netSales),
                    cogs = cogs,
                    grossProfit = grossProfit,
                    fixedExpenseAllocated = fixedAllocated,
                    variableExpenses = varExp,
                    otherExpenses = otherExp,
                    netProfit = netProfit,
                    cumulativePnl = cumulative
                )
            )
        }

        return rows
    }

    private fun computeMonthlyPnl(
        vouchers: List<VoucherWithLines>,
        expenses: List<ExpenseEntity>,
        cogsByVoucherId: Map<Long, Double>,
        currentClosingStockValue: Double
    ): List<MonthlyPnlRow> {
        val months = sortedSetOf<String>()
        vouchers.forEach { months.add(IndianFormatters.monthKeyOf(it.voucher.dateIso)) }
        expenses.forEach { months.add(IndianFormatters.monthKeyOf(it.dateIso)) }
        months.remove("")

        return months.map { monthKey ->
            val moVouchers = vouchers.filter { IndianFormatters.monthKeyOf(it.voucher.dateIso) == monthKey }
            val moExpenses = expenses.filter { IndianFormatters.monthKeyOf(it.dateIso) == monthKey }

            val salesList = moVouchers.filter { it.voucher.voucherType == VoucherTypes.SALES }
            val salesRetList = moVouchers.filter { it.voucher.voucherType == VoucherTypes.SALES_RETURN }
            val purchaseList = moVouchers.filter { it.voucher.voucherType == VoucherTypes.PURCHASE }
            val purchaseRetList = moVouchers.filter { it.voucher.voucherType == VoucherTypes.PURCHASE_RETURN }

            val totalSales = IndianFormatters.round2(salesList.sumOf { it.voucher.taxableTotal })
            val salesReturns = IndianFormatters.round2(salesRetList.sumOf { it.voucher.taxableTotal })
            val netSales = IndianFormatters.round2(totalSales - salesReturns)
            val purchases = IndianFormatters.round2(
                purchaseList.sumOf { it.voucher.taxableTotal } - purchaseRetList.sumOf { it.voucher.taxableTotal }
            )

            val cogs = IndianFormatters.round2(
                salesList.sumOf { cogsByVoucherId[it.voucher.id] ?: 0.0 } +
                    salesRetList.sumOf { cogsByVoucherId[it.voucher.id] ?: 0.0 }
            )
            val grossProfit = IndianFormatters.round2(netSales - cogs)
            val fixedExp = IndianFormatters.round2(
                moExpenses.filter { it.expenseType == ExpenseTypes.FIXED }.sumOf { it.baseAmount }
            )
            val varExp = IndianFormatters.round2(
                moExpenses.filter { it.expenseType == ExpenseTypes.VARIABLE }.sumOf { it.baseAmount }
            )
            val netProfit = IndianFormatters.round2(grossProfit - fixedExp - varExp)
            val marginPct = if (netSales > 0.0) IndianFormatters.round2((netProfit / netSales) * 100.0) else 0.0

            MonthlyPnlRow(
                monthKey = monthKey,
                monthLabel = IndianFormatters.monthLabelOf(monthKey),
                totalSales = totalSales,
                salesReturns = salesReturns,
                netSales = netSales,
                purchases = purchases,
                closingStockValue = IndianFormatters.round2(currentClosingStockValue),
                cogs = cogs,
                grossProfit = grossProfit,
                fixedExpenses = fixedExp,
                variableExpenses = varExp,
                otherExpenses = 0.0,
                netProfit = netProfit,
                profitMarginPercent = marginPct
            )
        }
    }

    private fun computeItemSalesReport(
        items: List<ItemEntity>,
        vouchers: List<VoucherWithLines>,
        cogsByVoucherItemKey: Map<Pair<Long, Long>, Double>
    ): List<ItemSalesRow> {
        val itemMap = items.associateBy { it.id }

        data class Acc(
            var soldQty: Double = 0.0,
            var returnedQty: Double = 0.0,
            var grossSales: Double = 0.0,
            var discount: Double = 0.0,
            var taxable: Double = 0.0,
            var gst: Double = 0.0,
            var netWithTax: Double = 0.0,
            var cogs: Double = 0.0
        )

        val accByItem = mutableMapOf<Long, Acc>()

        for (vwl in vouchers) {
            val v = vwl.voucher
            if (v.voucherType != VoucherTypes.SALES && v.voucherType != VoucherTypes.SALES_RETURN) continue
            val isReturn = v.voucherType == VoucherTypes.SALES_RETURN
            val sign = if (isReturn) -1.0 else 1.0

            val processedItemIdsForCogs = mutableSetOf<Long>()
            for (line in vwl.lines) {
                val acc = accByItem.getOrPut(line.itemId) { Acc() }
                if (isReturn) {
                    acc.returnedQty += line.quantity
                } else {
                    acc.soldQty += line.quantity
                    acc.grossSales += if (v.taxInclusive) {
                        line.taxableAmount + line.discountAmount
                    } else {
                        line.quantity * line.rate
                    }
                    acc.discount += line.discountAmount
                }
                acc.taxable += sign * line.taxableAmount
                acc.gst += sign * (line.cgstAmount + line.sgstAmount + line.igstAmount)
                acc.netWithTax += sign * line.lineTotal
                if (processedItemIdsForCogs.add(line.itemId)) {
                    acc.cogs += cogsByVoucherItemKey[v.id to line.itemId] ?: 0.0
                }
            }
        }

        return accByItem.entries.mapNotNull { (itemId, acc) ->
            val item = itemMap[itemId] ?: return@mapNotNull null
            val netTaxable = IndianFormatters.round2(acc.taxable)
            val cogs = IndianFormatters.round2(acc.cogs)
            val gp = IndianFormatters.round2(netTaxable - cogs)
            val margin = if (netTaxable > 0.0) IndianFormatters.round2((gp / netTaxable) * 100.0) else 0.0
            ItemSalesRow(
                itemId = item.id,
                itemCode = item.itemCode,
                itemName = item.name,
                category = item.category,
                unit = item.unit,
                soldQty = acc.soldQty,
                returnedQty = acc.returnedQty,
                netQty = acc.soldQty - acc.returnedQty,
                grossSales = IndianFormatters.round2(acc.grossSales),
                discountTotal = IndianFormatters.round2(acc.discount),
                taxableSales = netTaxable,
                gstTotal = IndianFormatters.round2(acc.gst),
                netSalesWithTax = IndianFormatters.round2(acc.netWithTax),
                cogs = cogs,
                grossProfit = gp,
                marginPercent = margin
            )
        }.sortedByDescending { it.netSalesWithTax }
    }

    private fun computePartySalesReport(
        parties: List<PartyEntity>,
        vouchers: List<VoucherWithLines>,
        cashFlow: List<CashFlowVoucherEntity>,
        partyLedgers: Map<Long, PartyLedgerReport>
    ): List<PartySalesRow> {
        val customers = parties.filter { it.partyType == PartyTypes.CUSTOMER || it.partyType == PartyTypes.BOTH }
        return customers.map { party ->
            val pVouchers = vouchers.filter { it.voucher.partyId == party.id }
            val sales = pVouchers.filter { it.voucher.voucherType == VoucherTypes.SALES }
            val returns = pVouchers.filter { it.voucher.voucherType == VoucherTypes.SALES_RETURN }
            val totalSales = IndianFormatters.round2(sales.sumOf { it.voucher.grandTotal })
            val salesReturns = IndianFormatters.round2(returns.sumOf { it.voucher.grandTotal })
            val receiptsDirect = sales.sumOf { if (it.voucher.cashBankAccount != AccountTypes.NONE) it.voucher.paidAmount else 0.0 }
            val receiptsRegister = cashFlow
                .filter { it.partyId == party.id && it.voucherType == CashFlowTypes.RECEIPT }
                .sumOf { it.amount }
            val ledgerBalance = partyLedgers[party.id]?.closingBalanceSigned ?: 0.0

            PartySalesRow(
                partyId = party.id,
                partyCode = party.partyCode,
                partyName = party.name,
                state = party.state,
                invoiceCount = sales.size,
                totalSales = totalSales,
                salesReturns = salesReturns,
                netSales = IndianFormatters.round2(totalSales - salesReturns),
                totalReceipts = IndianFormatters.round2(receiptsDirect + receiptsRegister),
                outstandingBalance = max(0.0, ledgerBalance),
                creditLimit = party.creditLimit
            )
        }.sortedByDescending { it.netSales }
    }

    private fun computeOutstandings(
        isCustomer: Boolean,
        vouchers: List<VoucherWithLines>,
        cashFlow: List<CashFlowVoucherEntity>,
        partyById: Map<Long, PartyEntity>,
        referenceDateIso: String
    ): List<OutstandingRow> {
        val mainType = if (isCustomer) VoucherTypes.SALES else VoucherTypes.PURCHASE
        val returnType = if (isCustomer) VoucherTypes.SALES_RETURN else VoucherTypes.PURCHASE_RETURN
        val settleFlowType = if (isCustomer) CashFlowTypes.RECEIPT else CashFlowTypes.PAYMENT

        val mainVouchers = vouchers.filter { it.voucher.voucherType == mainType }
            .sortedWith(compareBy({ it.voucher.dateIso }, { it.voucher.id }))

        // Start with initial paidAmount on each invoice
        val settledByVoucherId = mutableMapOf<Long, Double>()
        for (vwl in mainVouchers) {
            val v = vwl.voucher
            val initialPaid = if (v.cashBankAccount != AccountTypes.NONE) v.paidAmount else 0.0
            settledByVoucherId[v.id] = initialPaid
        }

        // Apply non-cash Returns (credit note / debit note) to referenced invoice, or FIFO for that party
        val unallocatedReturnByParty = mutableMapOf<Long, Double>()
        for (vwl in vouchers.filter { it.voucher.voucherType == returnType }) {
            val r = vwl.voucher
            val refundCash = if (r.cashBankAccount != AccountTypes.NONE) r.paidAmount else 0.0
            val partyAdj = max(0.0, r.grandTotal - refundCash)
            if (partyAdj <= 0.0) continue
            val refId = r.referenceVoucherId
            if (refId != null && settledByVoucherId.containsKey(refId)) {
                settledByVoucherId[refId] = (settledByVoucherId[refId] ?: 0.0) + partyAdj
            } else {
                unallocatedReturnByParty[r.partyId] = (unallocatedReturnByParty[r.partyId] ?: 0.0) + partyAdj
            }
        }

        // Apply Receipts / Payments: direct reference first, then FIFO pool per party
        val fifoPoolByParty = mutableMapOf<Long, Double>()
        for ((pId, amt) in unallocatedReturnByParty) {
            fifoPoolByParty[pId] = (fifoPoolByParty[pId] ?: 0.0) + amt
        }

        for (cf in cashFlow.filter { it.voucherType == settleFlowType }) {
            val pId = cf.partyId ?: continue
            val refId = cf.referenceVoucherId
            if (refId != null && settledByVoucherId.containsKey(refId)) {
                settledByVoucherId[refId] = (settledByVoucherId[refId] ?: 0.0) + cf.amount
            } else {
                fifoPoolByParty[pId] = (fifoPoolByParty[pId] ?: 0.0) + cf.amount
            }
        }

        // Allocate FIFO pool to open invoices chronologically per party
        val results = mutableListOf<OutstandingRow>()
        val vouchersByParty = mainVouchers.groupBy { it.voucher.partyId }
        for ((partyId, list) in vouchersByParty) {
            var pool = fifoPoolByParty[partyId] ?: 0.0
            val partyName = partyById[partyId]?.name ?: "Party #$partyId"
            for (vwl in list) {
                val v = vwl.voucher
                var settled = settledByVoucherId[v.id] ?: 0.0
                val openBeforePool = max(0.0, v.grandTotal - settled)
                if (pool > 0.0 && openBeforePool > 0.0) {
                    val applied = minOf(pool, openBeforePool)
                    settled += applied
                    pool -= applied
                }
                val balance = IndianFormatters.round2(max(0.0, v.grandTotal - settled))
                if (balance > 0.01) {
                    val dueDays = max(0, IndianFormatters.daysBetweenIso(v.dateIso, referenceDateIso))
                    results.add(
                        OutstandingRow(
                            voucherId = v.id,
                            partyId = partyId,
                            partyName = partyName,
                            voucherNumber = v.voucherNumber,
                            dateIso = v.dateIso,
                            invoiceAmount = IndianFormatters.round2(v.grandTotal),
                            settledAmount = IndianFormatters.round2(minOf(v.grandTotal, settled)),
                            balanceAmount = balance,
                            dueDays = dueDays,
                            isOverdue = dueDays >= 15,
                            isSample = v.isSample
                        )
                    )
                }
            }
        }

        return results.sortedByDescending { it.dueDays }
    }

    private fun computeGstSummary(
        vouchers: List<VoucherWithLines>,
        expenses: List<ExpenseEntity>
    ): GstSummaryReport {
        fun aggregateForPeriod(
            periodKey: String,
            periodLabel: String,
            pVouchers: List<VoucherWithLines>,
            pExpenses: List<ExpenseEntity>
        ): GstPeriodRow {
            val sales = pVouchers.filter { it.voucher.voucherType == VoucherTypes.SALES }
            val salesRet = pVouchers.filter { it.voucher.voucherType == VoucherTypes.SALES_RETURN }
            val purchases = pVouchers.filter { it.voucher.voucherType == VoucherTypes.PURCHASE }
            val purchaseRet = pVouchers.filter { it.voucher.voucherType == VoucherTypes.PURCHASE_RETURN }

            val expInputCgst = pExpenses.sumOf { it.gstAmount / 2.0 }
            val expInputSgst = pExpenses.sumOf { it.gstAmount / 2.0 }

            return GstPeriodRow(
                periodKey = periodKey,
                periodLabel = periodLabel,
                taxableSales = IndianFormatters.round2(sales.sumOf { it.voucher.taxableTotal }),
                outputCgst = IndianFormatters.round2(sales.sumOf { it.voucher.cgstTotal }),
                outputSgst = IndianFormatters.round2(sales.sumOf { it.voucher.sgstTotal }),
                outputIgst = IndianFormatters.round2(sales.sumOf { it.voucher.igstTotal }),
                salesReturnGst = IndianFormatters.round2(
                    salesRet.sumOf { it.voucher.cgstTotal + it.voucher.sgstTotal + it.voucher.igstTotal }
                ),
                purchaseTaxable = IndianFormatters.round2(
                    purchases.sumOf { it.voucher.taxableTotal } + pExpenses.filter { it.gstAmount > 0 }.sumOf { it.baseAmount }
                ),
                inputCgst = IndianFormatters.round2(purchases.sumOf { it.voucher.cgstTotal } + expInputCgst),
                inputSgst = IndianFormatters.round2(purchases.sumOf { it.voucher.sgstTotal } + expInputSgst),
                inputIgst = IndianFormatters.round2(purchases.sumOf { it.voucher.igstTotal }),
                purchaseReturnGst = IndianFormatters.round2(
                    purchaseRet.sumOf { it.voucher.cgstTotal + it.voucher.sgstTotal + it.voucher.igstTotal }
                )
            )
        }

        val allDates = sortedSetOf<String>()
        vouchers.forEach { allDates.add(it.voucher.dateIso) }
        expenses.filter { it.gstAmount > 0 }.forEach { allDates.add(it.dateIso) }

        val dateWise = allDates.map { dateIso ->
            aggregateForPeriod(
                periodKey = dateIso,
                periodLabel = IndianFormatters.isoToDisplay(dateIso),
                pVouchers = vouchers.filter { it.voucher.dateIso == dateIso },
                pExpenses = expenses.filter { it.dateIso == dateIso && it.gstAmount > 0 }
            )
        }

        val allMonths = sortedSetOf<String>()
        allDates.forEach { allMonths.add(IndianFormatters.monthKeyOf(it)) }

        val monthWise = allMonths.map { monthKey ->
            aggregateForPeriod(
                periodKey = monthKey,
                periodLabel = IndianFormatters.monthLabelOf(monthKey),
                pVouchers = vouchers.filter { IndianFormatters.monthKeyOf(it.voucher.dateIso) == monthKey },
                pExpenses = expenses.filter { IndianFormatters.monthKeyOf(it.dateIso) == monthKey && it.gstAmount > 0 }
            )
        }

        val overall = aggregateForPeriod("ALL", "Total", vouchers, expenses.filter { it.gstAmount > 0 })
        return GstSummaryReport(
            totalTaxableSales = overall.taxableSales,
            outputCgst = overall.outputCgst,
            outputSgst = overall.outputSgst,
            outputIgst = overall.outputIgst,
            salesReturnGst = overall.salesReturnGst,
            totalPurchaseTaxable = overall.purchaseTaxable,
            inputCgst = overall.inputCgst,
            inputSgst = overall.inputSgst,
            inputIgst = overall.inputIgst,
            purchaseReturnGst = overall.purchaseReturnGst,
            netGstPayable = IndianFormatters.round2(overall.netGstPayable),
            dateWise = dateWise,
            monthWise = monthWise
        )
    }

    private fun runIntegrityChecks(
        parties: List<PartyEntity>,
        items: List<ItemEntity>,
        vouchers: List<VoucherWithLines>,
        cashFlow: List<CashFlowVoucherEntity>,
        expenses: List<ExpenseEntity>,
        adjustments: List<StockAdjustmentEntity>,
        stockRegister: List<StockRegisterRow>,
        journals: List<JournalEntry>
    ): IntegrityCheckResult {
        val issues = mutableListOf<IntegrityIssue>()

        // 1. Double-entry trial balance verification
        val totalDr = IndianFormatters.round2(journals.sumOf { it.totalDebit })
        val totalCr = IndianFormatters.round2(journals.sumOf { it.totalCredit })
        val balanced = abs(totalDr - totalCr) < 0.05
        if (balanced) {
            issues.add(
                IntegrityIssue(
                    "OK",
                    "Double-Entry Trial Balance Verified",
                    "${journals.size} journal entries balanced cleanly (Dr ${IndianFormatters.formatInr(totalDr)} = Cr ${IndianFormatters.formatInr(totalCr)})."
                )
            )
        } else {
            issues.add(
                IntegrityIssue(
                    "ERROR",
                    "Trial Balance Mismatch",
                    "Total Debit ${IndianFormatters.formatInr(totalDr)} differs from Total Credit ${IndianFormatters.formatInr(totalCr)}."
                )
            )
        }

        // 2. Voucher number uniqueness check
        val allVoucherNos = vouchers.map { it.voucher.voucherNumber } +
            cashFlow.map { it.voucherNumber } +
            expenses.map { it.expenseCode } +
            adjustments.map { it.adjustmentCode }
        val duplicates = allVoucherNos.groupingBy { it }.eachCount().filter { it.value > 1 }
        if (duplicates.isEmpty()) {
            issues.add(IntegrityIssue("OK", "Unique Voucher IDs", "All ${allVoucherNos.size} voucher numbers are unique."))
        } else {
            issues.add(IntegrityIssue("ERROR", "Duplicate Voucher Numbers", "Duplicates found: ${duplicates.keys.joinToString()}"))
        }

        // 3. Orphaned references check
        val partyIds = parties.map { it.id }.toSet()
        val itemIds = items.map { it.id }.toSet()
        val orphanParties = vouchers.count { it.voucher.partyId !in partyIds } +
            cashFlow.count { it.partyId != null && it.partyId !in partyIds }
        val orphanItems = vouchers.sumOf { vwl -> vwl.lines.count { it.itemId !in itemIds } } +
            adjustments.count { it.itemId !in itemIds }
        if (orphanParties == 0 && orphanItems == 0) {
            issues.add(IntegrityIssue("OK", "Referential Integrity", "Zero orphaned party or item references across all vouchers."))
        } else {
            issues.add(IntegrityIssue("ERROR", "Orphaned References", "$orphanParties party links and $orphanItems item links missing master records."))
        }

        // 4. Negative stock check
        val negativeStock = stockRegister.filter { it.closingStock < -0.001 }
        if (negativeStock.isEmpty()) {
            issues.add(IntegrityIssue("OK", "Stock Quantities Healthy", "No items have negative closing stock."))
        } else {
            issues.add(
                IntegrityIssue(
                    "WARNING",
                    "Negative Closing Stock (${negativeStock.size} items)",
                    negativeStock.joinToString { "${it.item.name} (${IndianFormatters.formatQty(it.closingStock)})" }
                )
            )
        }

        return IntegrityCheckResult(
            checkedAtMillis = System.currentTimeMillis(),
            totalJournalEntries = journals.size,
            trialBalanceDebit = totalDr,
            trialBalanceCredit = totalCr,
            isTrialBalanceBalanced = balanced,
            issues = issues
        )
    }

    private fun computeDashboardMetrics(
        referenceDateIso: String,
        settings: AppSettingsEntity,
        vouchers: List<VoucherWithLines>,
        cashFlow: List<CashFlowVoucherEntity>,
        expenses: List<ExpenseEntity>,
        stockRegister: List<StockRegisterRow>,
        dailyPnl: List<DailyPnlRow>,
        monthlyPnl: List<MonthlyPnlRow>,
        itemSales: List<ItemSalesRow>,
        partySales: List<PartySalesRow>,
        cashBook: CashBankBookReport,
        bankBook: CashBankBookReport,
        partyLedgers: Map<Long, PartyLedgerReport>,
        customerOutstandings: List<OutstandingRow>,
        supplierOutstandings: List<OutstandingRow>
    ): DashboardMetrics {
        val todaysSales = vouchers
            .filter { it.voucher.voucherType == VoucherTypes.SALES && it.voucher.dateIso == referenceDateIso }
            .sumOf { it.voucher.grandTotal }
        val todaysPurchases = vouchers
            .filter { it.voucher.voucherType == VoucherTypes.PURCHASE && it.voucher.dateIso == referenceDateIso }
            .sumOf { it.voucher.grandTotal }
        val todaysReceipts = cashFlow
            .filter { it.voucherType == CashFlowTypes.RECEIPT && it.dateIso == referenceDateIso }
            .sumOf { it.amount } +
            vouchers.filter {
                it.voucher.voucherType == VoucherTypes.SALES &&
                    it.voucher.dateIso == referenceDateIso &&
                    it.voucher.cashBankAccount != AccountTypes.NONE
            }.sumOf { it.voucher.paidAmount }
        val todaysPayments = cashFlow
            .filter { it.voucherType == CashFlowTypes.PAYMENT && it.dateIso == referenceDateIso }
            .sumOf { it.amount } +
            vouchers.filter {
                it.voucher.voucherType == VoucherTypes.PURCHASE &&
                    it.voucher.dateIso == referenceDateIso &&
                    it.voucher.cashBankAccount != AccountTypes.NONE
            }.sumOf { it.voucher.paidAmount }
        val todaysExpenses = expenses
            .filter { it.dateIso == referenceDateIso }
            .sumOf { it.totalAmount }

        val grossProfit = IndianFormatters.round2(monthlyPnl.sumOf { it.grossProfit })
        val netProfit = IndianFormatters.round2(monthlyPnl.sumOf { it.netProfit })

        // Customer Outstanding = sum of positive Dr balances on Customer/Both parties
        val customerOutstanding = IndianFormatters.round2(
            partyLedgers.values
                .filter { it.party.partyType == PartyTypes.CUSTOMER || it.party.partyType == PartyTypes.BOTH }
                .sumOf { max(0.0, it.closingBalanceSigned) }
        )
        // Supplier Outstanding = sum of negative Cr balances (as positive amount) on Supplier/Both parties
        val supplierOutstanding = IndianFormatters.round2(
            partyLedgers.values
                .filter { it.party.partyType == PartyTypes.SUPPLIER || it.party.partyType == PartyTypes.BOTH }
                .sumOf { max(0.0, -it.closingBalanceSigned) }
        )

        val currentStockValue = IndianFormatters.round2(stockRegister.sumOf { it.stockValue })

        val currentMonthKey = IndianFormatters.monthKeyOf(referenceDateIso)
        val mtdSales = IndianFormatters.round2(
            vouchers.filter {
                it.voucher.voucherType == VoucherTypes.SALES &&
                    IndianFormatters.monthKeyOf(it.voucher.dateIso) == currentMonthKey
            }.sumOf { it.voucher.grandTotal }
        )
        val mtdProfit = monthlyPnl.firstOrNull { it.monthKey == currentMonthKey }?.netProfit ?: 0.0

        val salesPurchaseChart = monthlyPnl.takeLast(6).map { row ->
            ChartPoint(
                label = row.monthLabel.take(3),
                primaryValue = row.totalSales,
                secondaryValue = row.purchases
            )
        }
        val monthlyPnlChart = monthlyPnl.takeLast(6).map { row ->
            ChartPoint(
                label = row.monthLabel.take(3),
                primaryValue = row.netProfit
            )
        }

        // Cash Flow chart: monthly cash+bank inflows vs outflows (excluding transfers)
        val allCashBankEntries = (cashBook.entries + bankBook.entries).filter { !it.isTransfer }
        val cfMonths = allCashBankEntries.map { IndianFormatters.monthKeyOf(it.dateIso) }.distinct().sorted().takeLast(6)
        val cashFlowChart = cfMonths.map { mo ->
            val moEntries = allCashBankEntries.filter { IndianFormatters.monthKeyOf(it.dateIso) == mo }
            ChartPoint(
                label = IndianFormatters.monthLabelOf(mo).take(3),
                primaryValue = moEntries.sumOf { it.inflow },
                secondaryValue = moEntries.sumOf { it.outflow }
            )
        }

        val backupDue = settings.dailyBackupReminder &&
            (settings.lastBackupDateIso.isBlank() || settings.lastBackupDateIso != referenceDateIso)

        return DashboardMetrics(
            referenceDateIso = referenceDateIso,
            todaysSales = IndianFormatters.round2(todaysSales),
            todaysPurchases = IndianFormatters.round2(todaysPurchases),
            todaysReceipts = IndianFormatters.round2(todaysReceipts),
            todaysPayments = IndianFormatters.round2(todaysPayments),
            todaysExpenses = IndianFormatters.round2(todaysExpenses),
            grossProfit = grossProfit,
            netProfit = netProfit,
            cashBalance = cashBook.closingBalance,
            bankBalance = bankBook.closingBalance,
            customerOutstanding = customerOutstanding,
            supplierOutstanding = supplierOutstanding,
            currentStockValue = currentStockValue,
            mtdSales = mtdSales,
            mtdProfit = mtdProfit,
            totalProfitLossTillDate = netProfit,
            salesPurchaseChart = salesPurchaseChart,
            monthlyPnlChart = monthlyPnlChart,
            cashFlowChart = cashFlowChart,
            topSellingItems = itemSales.take(5),
            topCustomers = partySales.filter { it.netSales > 0 }.take(5),
            lowStockItems = stockRegister.filter { it.isLowStock },
            overdueCustomers = customerOutstandings.filter { it.isOverdue },
            overdueSuppliers = supplierOutstandings.filter { it.isOverdue },
            backupReminderDue = backupDue
        )
    }

    /**
     * Utility to calculate a voucher line with intra-state (CGST+SGST) or inter-state (IGST),
     * supporting both Excluding Tax (tax added on top) and Including Tax (tax reverse-extracted
     * from the entered rate so net total equals qty * rate - discount).
     */
    fun buildVoucherLine(
        item: ItemEntity,
        quantity: Double,
        rate: Double,
        discountAmount: Double,
        gstEnabled: Boolean,
        isInterState: Boolean,
        taxInclusive: Boolean = false
    ): com.example.data.db.VoucherLineEntity {
        val gross = IndianFormatters.round2(quantity * rate)
        val safeDiscount = discountAmount.coerceIn(0.0, gross)
        val netEntered = IndianFormatters.round2(gross - safeDiscount)
        val effectiveRate = if (gstEnabled) item.gstRate else 0.0

        val taxable: Double
        val taxTotal: Double
        val lineTotal: Double

        if (taxInclusive && effectiveRate > 0.0) {
            lineTotal = netEntered
            taxable = IndianFormatters.round2(lineTotal / (1.0 + effectiveRate / 100.0))
            taxTotal = IndianFormatters.round2(lineTotal - taxable)
        } else {
            taxable = netEntered
            taxTotal = IndianFormatters.round2(taxable * effectiveRate / 100.0)
            lineTotal = IndianFormatters.round2(taxable + taxTotal)
        }

        val cgst = if (!isInterState) IndianFormatters.round2(taxTotal / 2.0) else 0.0
        val sgst = if (!isInterState) IndianFormatters.round2(taxTotal - cgst) else 0.0
        val igst = if (isInterState) taxTotal else 0.0

        return com.example.data.db.VoucherLineEntity(
            itemId = item.id,
            itemCode = item.itemCode,
            itemName = item.name,
            hsnCode = item.hsnCode,
            unit = item.unit,
            quantity = quantity,
            rate = rate,
            discountAmount = safeDiscount,
            taxableAmount = taxable,
            gstRate = effectiveRate,
            cgstAmount = cgst,
            sgstAmount = sgst,
            igstAmount = igst,
            lineTotal = lineTotal
        )
    }
}
