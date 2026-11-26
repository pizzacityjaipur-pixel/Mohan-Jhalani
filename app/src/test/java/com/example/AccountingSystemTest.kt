package com.example

import com.example.data.db.AccountTypes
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
import com.example.data.db.VoucherEntity
import com.example.data.db.VoucherTypes
import com.example.data.db.VoucherWithLines
import com.example.domain.AccountingEngine
import com.example.domain.BackupAndExportManager
import com.example.domain.BackupPayload
import com.example.util.IndianFormatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM verification suite testing all core accounting, inventory, GST, P&L,
 * double-entry integrity, edit/delete recalculation, and JSON/CSV backup requirements.
 */
class AccountingSystemTest {

    @Test
    fun fullEndToEndAccountingCycleAndBackupRoundTrip() {
        val company = CompanyProfileEntity(
            companyName = "Test Trading Co",
            state = "Rajasthan",
            stateCode = "08",
            activeFinancialYear = "2026-27",
            openingCashBalance = 10000.0,
            openingBankBalance = 50000.0
        )
        val settings = AppSettingsEntity(hasSeededSampleData = true)

        // 1. Customer (Intra-state Rajasthan) & 2. Supplier (Inter-state Gujarat)
        val customer = PartyEntity(
            id = 1L, partyCode = "PTY-001", name = "Alpha Retail", partyType = PartyTypes.CUSTOMER,
            mobile = "9999000001", state = "Rajasthan",
            openingBalance = 0.0, openingBalanceType = BalanceTypes.DEBIT
        )
        val supplier = PartyEntity(
            id = 2L, partyCode = "PTY-002", name = "Beta Wholesale", partyType = PartyTypes.SUPPLIER,
            mobile = "9999000002", state = "Gujarat",
            openingBalance = 0.0, openingBalanceType = BalanceTypes.CREDIT
        )
        val parties = listOf(customer, supplier)

        // 3. Item with Opening Stock = 10 @ ₹100 = ₹1,000 (18% GST)
        val item = ItemEntity(
            id = 1L, itemCode = "ITM-001", name = "Steel Container", unit = "PCS", hsnCode = "7323",
            gstRate = 18.0, openingStock = 10.0, openingStockValue = 1000.0,
            purchasePrice = 100.0, sellingPrice = 200.0, minStockAlert = 5.0
        )
        val items = listOf(item)

        val vouchers = mutableListOf<VoucherWithLines>()
        val cashFlows = mutableListOf<CashFlowVoucherEntity>()
        val expenses = mutableListOf<ExpenseEntity>()

        fun compute() = AccountingEngine.computeSnapshot(
            company = company,
            settings = settings,
            parties = parties,
            items = items,
            allVouchers = vouchers.toList(),
            allCashFlow = cashFlows.toList(),
            allExpenses = expenses.toList(),
            allAdjustments = emptyList(),
            activeFinancialYear = "2026-27",
            referenceDateIso = "2026-11-26"
        )

        // 4. Purchase (10 PCS @ ₹120, inter-state IGST 18% = 216, Grand = 1416, Credit)
        val purLine = AccountingEngine.buildVoucherLine(item, 10.0, 120.0, 0.0, gstEnabled = true, isInterState = true)
            .copy(id = 1L, voucherId = 1L)
        vouchers.add(
            VoucherWithLines(
                VoucherEntity(
                    id = 1L, voucherNumber = "PUR-0001", voucherType = VoucherTypes.PURCHASE,
                    dateIso = "2026-11-10", financialYear = "2026-27", partyId = supplier.id,
                    isInterState = true, taxableTotal = purLine.taxableAmount,
                    igstTotal = purLine.igstAmount, grandTotal = purLine.lineTotal,
                    paidAmount = 0.0, balanceAmount = purLine.lineTotal,
                    paymentMode = "Credit", cashBankAccount = AccountTypes.NONE, createdAt = 1L
                ),
                listOf(purLine)
            )
        )

        var snap = compute()
        val stockAfterPur = snap.stockRegister.first { it.item.id == item.id }
        assertEquals(20.0, stockAfterPur.closingStock, 0.001)
        // Weighted average = (10*100 + 10*120) / 20 = ₹110.00
        assertEquals(110.0, stockAfterPur.weightedAvgCost, 0.01)
        // Credit purchase must NOT decrease cash/bank
        assertEquals(10000.0, snap.cashBook.closingBalance, 0.01)
        assertEquals(50000.0, snap.bankBook.closingBalance, 0.01)

        // 5. Credit Sale (5 PCS @ ₹200 = ₹1000 taxable, intra-state CGST 90 + SGST 90 = ₹1,180)
        val saleLine = AccountingEngine.buildVoucherLine(item, 5.0, 200.0, 0.0, gstEnabled = true, isInterState = false)
            .copy(id = 2L, voucherId = 2L)
        vouchers.add(
            VoucherWithLines(
                VoucherEntity(
                    id = 2L, voucherNumber = "INV-0001", voucherType = VoucherTypes.SALES,
                    dateIso = "2026-11-12", financialYear = "2026-27", partyId = customer.id,
                    isInterState = false, taxableTotal = saleLine.taxableAmount,
                    cgstTotal = saleLine.cgstAmount, sgstTotal = saleLine.sgstAmount,
                    grandTotal = saleLine.lineTotal, paidAmount = 0.0, balanceAmount = saleLine.lineTotal,
                    paymentMode = "Credit", cashBankAccount = AccountTypes.NONE, createdAt = 2L
                ),
                listOf(saleLine)
            )
        )

        snap = compute()
        assertEquals(15.0, snap.stockRegister.first { it.item.id == item.id }.closingStock, 0.001)
        assertEquals(10000.0, snap.cashBook.closingBalance, 0.01) // Credit sale does NOT raise cash
        assertEquals(1180.0, snap.dashboard.customerOutstanding, 0.01)
        assertEquals(450.0, snap.dashboard.grossProfit, 0.01) // 1000 - (5 * 110)

        // 6. Customer Receipt (₹500 Cash) -> Outstanding drops to 680, Cash rises to 10,500
        cashFlows.add(
            CashFlowVoucherEntity(
                id = 1L, voucherNumber = "RCP-0001", voucherType = CashFlowTypes.RECEIPT,
                dateIso = "2026-11-14", financialYear = "2026-27", partyId = customer.id,
                amount = 500.0, paymentMode = "Cash", cashBankAccount = AccountTypes.CASH, createdAt = 3L
            )
        )
        snap = compute()
        assertEquals(680.0, snap.dashboard.customerOutstanding, 0.01)
        assertEquals(10500.0, snap.cashBook.closingBalance, 0.01)

        // 7. Supplier Payment (₹1,000 Bank) -> Supplier outstanding drops to 416, Bank drops to 49,000
        cashFlows.add(
            CashFlowVoucherEntity(
                id = 2L, voucherNumber = "PAY-0001", voucherType = CashFlowTypes.PAYMENT,
                dateIso = "2026-11-15", financialYear = "2026-27", partyId = supplier.id,
                amount = 1000.0, paymentMode = "Bank", cashBankAccount = AccountTypes.BANK, createdAt = 4L
            )
        )
        snap = compute()
        assertEquals(416.0, snap.dashboard.supplierOutstanding, 0.01)
        assertEquals(49000.0, snap.bankBook.closingBalance, 0.01)

        // 8. Sales Return (1 PCS @ ₹200 -> ₹236) & Purchase Return (2 PCS @ ₹120 -> ₹283.20)
        val srLine = AccountingEngine.buildVoucherLine(item, 1.0, 200.0, 0.0, gstEnabled = true, isInterState = false)
            .copy(id = 3L, voucherId = 3L)
        vouchers.add(
            VoucherWithLines(
                VoucherEntity(
                    id = 3L, voucherNumber = "SR-0001", voucherType = VoucherTypes.SALES_RETURN,
                    dateIso = "2026-11-16", financialYear = "2026-27", partyId = customer.id,
                    referenceVoucherId = 2L, referenceVoucherNumber = "INV-0001",
                    isInterState = false, taxableTotal = srLine.taxableAmount,
                    cgstTotal = srLine.cgstAmount, sgstTotal = srLine.sgstAmount,
                    grandTotal = srLine.lineTotal, paidAmount = 0.0, balanceAmount = srLine.lineTotal,
                    paymentMode = "Credit", cashBankAccount = AccountTypes.NONE, createdAt = 5L
                ),
                listOf(srLine)
            )
        )

        val prLine = AccountingEngine.buildVoucherLine(item, 2.0, 120.0, 0.0, gstEnabled = true, isInterState = true)
            .copy(id = 4L, voucherId = 4L)
        vouchers.add(
            VoucherWithLines(
                VoucherEntity(
                    id = 4L, voucherNumber = "PR-0001", voucherType = VoucherTypes.PURCHASE_RETURN,
                    dateIso = "2026-11-17", financialYear = "2026-27", partyId = supplier.id,
                    referenceVoucherId = 1L, referenceVoucherNumber = "PUR-0001",
                    isInterState = true, taxableTotal = prLine.taxableAmount,
                    igstTotal = prLine.igstAmount, grandTotal = prLine.lineTotal,
                    paidAmount = 0.0, balanceAmount = prLine.lineTotal,
                    paymentMode = "Credit", cashBankAccount = AccountTypes.NONE, createdAt = 6L
                ),
                listOf(prLine)
            )
        )

        snap = compute()
        assertEquals(14.0, snap.stockRegister.first { it.item.id == item.id }.closingStock, 0.001)
        assertEquals(444.0, snap.dashboard.customerOutstanding, 0.01)
        assertEquals(132.80, snap.dashboard.supplierOutstanding, 0.01)

        // 9. Fixed Expense (₹3,000 Bank in 30-day Nov -> ₹100/day daily allocation) & Variable Expense (₹200 Cash)
        expenses.add(
            ExpenseEntity(
                id = 1L, expenseCode = "FEX-0001", expenseType = ExpenseTypes.FIXED,
                dateIso = "2026-11-18", financialYear = "2026-27",
                category = "Rent", description = "Nov Shop Rent",
                baseAmount = 3000.0, gstRate = 0.0, gstAmount = 0.0, totalAmount = 3000.0,
                paymentMode = "Bank", paidFrom = AccountTypes.BANK, createdAt = 7L
            )
        )
        expenses.add(
            ExpenseEntity(
                id = 2L, expenseCode = "VEX-0001", expenseType = ExpenseTypes.VARIABLE,
                dateIso = "2026-11-18", financialYear = "2026-27",
                category = "Transport", description = "Tempo freight",
                baseAmount = 200.0, gstRate = 0.0, gstAmount = 0.0, totalAmount = 200.0,
                paymentMode = "Cash", paidFrom = AccountTypes.CASH, createdAt = 8L
            )
        )

        // 10. Contra Transfer ₹2,000 Cash -> Bank (zero P&L impact!)
        cashFlows.add(
            CashFlowVoucherEntity(
                id = 3L, voucherNumber = "CTR-0001", voucherType = CashFlowTypes.CONTRA_CASH_TO_BANK,
                dateIso = "2026-11-19", financialYear = "2026-27",
                amount = 2000.0, paymentMode = "Contra", cashBankAccount = AccountTypes.CASH, createdAt = 9L
            )
        )

        snap = compute()
        // Cash: 10500 - 200 - 2000 = 8300; Bank: 49000 - 3000 + 2000 = 48000
        assertEquals(8300.0, snap.cashBook.closingBalance, 0.01)
        assertEquals(48000.0, snap.bankBook.closingBalance, 0.01)

        // Monthly P&L: Net Sales 800, COGS 440, GP 360, Fixed 3000, Var 200, Net -2840
        val novPnl = snap.monthlyPnl.first { it.monthKey == "2026-11" }
        assertEquals(800.0, novPnl.netSales, 0.01)
        assertEquals(440.0, novPnl.cogs, 0.01)
        assertEquals(360.0, novPnl.grossProfit, 0.01)
        assertEquals(-2840.0, novPnl.netProfit, 0.01)

        // Daily P&L fixed expense allocation without double counting: 3000 / 30 = ₹100.00
        val nov18Daily = snap.dailyPnl.first { it.dateIso == "2026-11-18" }
        assertEquals(100.0, nov18Daily.fixedExpenseAllocated, 0.01)
        assertEquals(200.0, nov18Daily.variableExpenses, 0.01)

        // 11. GST Summary: Output 180 - SR 36 = 144; Input 216 - PR 43.20 = 172.80; Net Payable = -28.80 (ITC)
        assertEquals(180.0, snap.gstSummary.outputCgst + snap.gstSummary.outputSgst, 0.01)
        assertEquals(36.0, snap.gstSummary.salesReturnGst, 0.01)
        assertEquals(216.0, snap.gstSummary.inputIgst, 0.01)
        assertEquals(43.20, snap.gstSummary.purchaseReturnGst, 0.01)
        assertEquals(-28.80, snap.gstSummary.netGstPayable, 0.01)

        // Trial Balance balanced (Dr == Cr)
        assertTrue(snap.integrityResult.isTrialBalanceBalanced)

        // 12. Edit Sales Invoice Qty 5 -> 6 and verify stock recalculates from 14 -> 13 cleanly
        val editedLine = AccountingEngine.buildVoucherLine(item, 6.0, 200.0, 0.0, gstEnabled = true, isInterState = false)
            .copy(id = 2L, voucherId = 2L)
        vouchers[1] = VoucherWithLines(
            vouchers[1].voucher.copy(
                taxableTotal = editedLine.taxableAmount,
                cgstTotal = editedLine.cgstAmount,
                sgstTotal = editedLine.sgstAmount,
                grandTotal = editedLine.lineTotal,
                balanceAmount = editedLine.lineTotal
            ),
            listOf(editedLine)
        )
        snap = compute()
        assertEquals(13.0, snap.stockRegister.first { it.item.id == item.id }.closingStock, 0.001)
        assertTrue(snap.integrityResult.isTrialBalanceBalanced)

        // 13. Full JSON Backup Serialize & Deserialize Round-Trip + CSV Export
        val payload = BackupPayload(
            company = company,
            settings = settings,
            parties = parties,
            items = items,
            vouchers = vouchers.map { it.voucher },
            voucherLines = vouchers.flatMap { it.lines },
            cashFlowVouchers = cashFlows,
            expenses = expenses,
            stockAdjustments = emptyList()
        )
        val json = BackupAndExportManager.serializeBackup(payload)
        val restored = BackupAndExportManager.deserializeBackup(json)
        assertEquals(payload.company.companyName, restored.company.companyName)
        assertEquals(payload.parties.size, restored.parties.size)
        assertEquals(payload.vouchers.size, restored.vouchers.size)
        assertEquals(payload.voucherLines.size, restored.voucherLines.size)
        assertEquals(payload.expenses.size, restored.expenses.size)

        val csv = BackupAndExportManager.generateCsv(BackupAndExportManager.monthlyPnlReport(snap))
        assertTrue(csv.contains("Monthly Profit & Loss"))
        assertTrue(csv.contains("Nov 2026"))
    }

    @Test
    fun indianFormattersFormatRupeesAndDatesAccurately() {
        assertEquals("₹12,34,567.89", IndianFormatters.formatInr(1234567.89))
        assertEquals("-₹45,200.50", IndianFormatters.formatInr(-45200.5))
        assertEquals("26-11-2026", IndianFormatters.isoToDisplay("2026-11-26"))
        assertEquals("2026-11-26", IndianFormatters.displayToIso("26-11-2026"))
        assertEquals("2026-27", IndianFormatters.financialYearForIso("2026-11-26"))
        assertEquals("2025-26", IndianFormatters.financialYearForIso("2026-03-31"))
    }

    @Test
    fun salesIncludingTaxAndExcludingTaxCalculations() {
        val item18 = ItemEntity(
            id = 10L, itemCode = "ITM-010", name = "MRP Product", unit = "PCS",
            gstRate = 18.0, purchasePrice = 70.0, sellingPrice = 118.0
        )

        // Intra-state Including Tax: 2 PCS @ ₹118.00 incl. 18% GST = ₹236 total -> ₹200 taxable + ₹18 CGST + ₹18 SGST
        val inclIntra = AccountingEngine.buildVoucherLine(
            item = item18, quantity = 2.0, rate = 118.0, discountAmount = 0.0,
            gstEnabled = true, isInterState = false, taxInclusive = true
        )
        assertEquals(200.0, inclIntra.taxableAmount, 0.01)
        assertEquals(18.0, inclIntra.cgstAmount, 0.01)
        assertEquals(18.0, inclIntra.sgstAmount, 0.01)
        assertEquals(0.0, inclIntra.igstAmount, 0.01)
        assertEquals(236.0, inclIntra.lineTotal, 0.01)

        // Inter-state Including Tax with discount: 1 PCS @ ₹236 - ₹118 discount = ₹118 total -> ₹100 taxable + ₹18 IGST
        val inclInter = AccountingEngine.buildVoucherLine(
            item = item18, quantity = 1.0, rate = 236.0, discountAmount = 118.0,
            gstEnabled = true, isInterState = true, taxInclusive = true
        )
        assertEquals(100.0, inclInter.taxableAmount, 0.01)
        assertEquals(18.0, inclInter.igstAmount, 0.01)
        assertEquals(118.0, inclInter.lineTotal, 0.01)

        // Intra-state Excluding Tax: 2 PCS @ ₹100.00 excl. 18% GST -> ₹200 taxable + ₹18 CGST + ₹18 SGST = ₹236 total
        val exclIntra = AccountingEngine.buildVoucherLine(
            item = item18, quantity = 2.0, rate = 100.0, discountAmount = 0.0,
            gstEnabled = true, isInterState = false, taxInclusive = false
        )
        assertEquals(200.0, exclIntra.taxableAmount, 0.01)
        assertEquals(18.0, exclIntra.cgstAmount, 0.01)
        assertEquals(18.0, exclIntra.sgstAmount, 0.01)
        assertEquals(236.0, exclIntra.lineTotal, 0.01)
    }
}
