package com.example.domain

import com.example.data.db.AccountTypes
import com.example.data.db.AccountingDao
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
import com.example.util.IndianFormatters

/**
 * Seeds the exact sample dataset specified for testing and onboarding:
 * - 5 Customers, 3 Suppliers
 * - 10 Items
 * - 5 Sales Invoices, 3 Purchase Invoices
 * - 2 Sales Returns, 1 Purchase Return
 * - 5 Receipts, 5 Payments
 * - 10 Expenses (5 Fixed, 5 Variable)
 * Every record is clearly marked isSample = true so it can be removed cleanly
 * without touching real user business entries.
 */
object SampleDataSeeder {

    suspend fun seedIfNeeded(dao: AccountingDao, force: Boolean = false) {
        val existingCompany = dao.getCompany()
        val existingSettings = dao.getSettings()
        val today = IndianFormatters.todayIso()
        val fy = IndianFormatters.financialYearForIso(today)

        val company = existingCompany ?: CompanyProfileEntity(
            id = 1,
            companyName = "Shree Ganesh Traders",
            businessName = "FMCG & Hardware Wholesale",
            address = "Plot 42, MI Road, Jaipur, Rajasthan - 302001",
            mobile = "9829012345",
            gstin = "08AABCS1429B1Z5",
            fssaiNumber = "12224026000451",
            state = "Rajasthan",
            stateCode = "08",
            activeFinancialYear = fy,
            openingCashBalance = 45000.0,
            openingBankBalance = 320000.0
        )
        if (existingCompany == null) dao.upsertCompany(company)

        val settings = existingSettings ?: AppSettingsEntity(
            id = 1,
            financialYearsCsv = "2024-25,2025-26,$fy"
        )
        if (existingSettings == null) dao.upsertSettings(settings)

        if (!force && settings.hasSeededSampleData) return
        if (!force && dao.getAllParties().isNotEmpty()) {
            dao.upsertSettings(settings.copy(hasSeededSampleData = true))
            return
        }

        // Remove any previous sample records before re-seeding
        dao.removeSampleDataOnly()

        val baseTime = System.currentTimeMillis() - 60_000L

        // ---- 5 Customers + 3 Suppliers ----
        val c1 = dao.insertParty(
            PartyEntity(
                partyCode = "PTY-001", name = "Mehta General Store", partyType = PartyTypes.CUSTOMER,
                mobile = "9829100001", gstin = "08AADFM1234K1Z2", address = "Bapu Bazaar, Jaipur",
                state = "Rajasthan", openingBalance = 12500.0, openingBalanceType = BalanceTypes.DEBIT,
                creditLimit = 100000.0, notes = "Regular retail customer", isSample = true, createdAt = baseTime + 1
            )
        )
        val c2 = dao.insertParty(
            PartyEntity(
                partyCode = "PTY-002", name = "Patel Supermart", partyType = PartyTypes.CUSTOMER,
                mobile = "9825100002", gstin = "24AAECP5678M1Z9", address = "CG Road, Ahmedabad",
                state = "Gujarat", openingBalance = 18000.0, openingBalanceType = BalanceTypes.DEBIT,
                creditLimit = 150000.0, notes = "Inter-state IGST customer", isSample = true, createdAt = baseTime + 2
            )
        )
        val c3 = dao.insertParty(
            PartyEntity(
                partyCode = "PTY-003", name = "Khandelwal Provision", partyType = PartyTypes.CUSTOMER,
                mobile = "9829100003", gstin = "08ABCFK9012N1Z4", address = "Vaishali Nagar, Jaipur",
                state = "Rajasthan", openingBalance = 0.0, openingBalanceType = BalanceTypes.DEBIT,
                creditLimit = 75000.0, notes = "Prompt UPI payer", isSample = true, createdAt = baseTime + 3
            )
        )
        val c4 = dao.insertParty(
            PartyEntity(
                partyCode = "PTY-004", name = "Sharma Enterprises", partyType = PartyTypes.CUSTOMER,
                mobile = "9811100004", gstin = "07AAECS3456P1Z1", address = "Karol Bagh, New Delhi",
                state = "Delhi", openingBalance = 9500.0, openingBalanceType = BalanceTypes.DEBIT,
                creditLimit = 120000.0, notes = "Inter-state bulk buyer", isSample = true, createdAt = baseTime + 4
            )
        )
        val c5 = dao.insertParty(
            PartyEntity(
                partyCode = "PTY-005", name = "Rathi Mart & Agencies", partyType = PartyTypes.CUSTOMER,
                mobile = "9829100005", gstin = "08AAHCR7890Q1Z6", address = "Malviya Nagar, Jaipur",
                state = "Rajasthan", openingBalance = 5000.0, openingBalanceType = BalanceTypes.DEBIT,
                creditLimit = 80000.0, notes = "Walk-in & credit account", isSample = true, createdAt = baseTime + 5
            )
        )

        val s1 = dao.insertParty(
            PartyEntity(
                partyCode = "PTY-006", name = "Bharat Agro Mills", partyType = PartyTypes.SUPPLIER,
                mobile = "9414100006", gstin = "08AABCB4567R1Z3", address = "VKI Industrial Area, Jaipur",
                state = "Rajasthan", openingBalance = 22000.0, openingBalanceType = BalanceTypes.CREDIT,
                creditLimit = 300000.0, notes = "Primary grains & oil supplier", isSample = true, createdAt = baseTime + 6
            )
        )
        val s2 = dao.insertParty(
            PartyEntity(
                partyCode = "PTY-007", name = "Gujarat Packaging Corp", partyType = PartyTypes.SUPPLIER,
                mobile = "9825100007", gstin = "24AABCG8901S1Z8", address = "Naroda GIDC, Ahmedabad",
                state = "Gujarat", openingBalance = 14000.0, openingBalanceType = BalanceTypes.CREDIT,
                creditLimit = 200000.0, notes = "Inter-state packaging & boxes", isSample = true, createdAt = baseTime + 7
            )
        )
        val s3 = dao.insertParty(
            PartyEntity(
                partyCode = "PTY-008", name = "Apex Consumer Products", partyType = PartyTypes.SUPPLIER,
                mobile = "9820100008", gstin = "27AABCA2345T1Z5", address = "Andheri East, Mumbai",
                state = "Maharashtra", openingBalance = 16500.0, openingBalanceType = BalanceTypes.CREDIT,
                creditLimit = 250000.0, notes = "FMCG & personal care distributor", isSample = true, createdAt = baseTime + 8
            )
        )

        // ---- 10 Items ----
        val sampleItems = listOf(
            ItemEntity(itemCode = "ITM-001", name = "Basmati Rice Premium 25kg", category = "Grains", unit = "KG", hsnCode = "1006", gstRate = 5.0, openingStock = 120.0, openingStockValue = 10800.0, purchasePrice = 90.0, sellingPrice = 115.0, minStockAlert = 30.0, isSample = true),
            ItemEntity(itemCode = "ITM-002", name = "Mustard Oil Cold Pressed", category = "Oils", unit = "LTR", hsnCode = "1514", gstRate = 5.0, openingStock = 80.0, openingStockValue = 11200.0, purchasePrice = 140.0, sellingPrice = 175.0, minStockAlert = 20.0, isSample = true),
            ItemEntity(itemCode = "ITM-003", name = "Refined Wheat Flour", category = "Grains", unit = "KG", hsnCode = "1101", gstRate = 5.0, openingStock = 150.0, openingStockValue = 5400.0, purchasePrice = 36.0, sellingPrice = 48.0, minStockAlert = 40.0, isSample = true),
            ItemEntity(itemCode = "ITM-004", name = "Assam CTC Tea Gold", category = "Beverages", unit = "PACKET", hsnCode = "0902", gstRate = 5.0, openingStock = 60.0, openingStockValue = 12600.0, purchasePrice = 210.0, sellingPrice = 275.0, minStockAlert = 15.0, isSample = true),
            ItemEntity(itemCode = "ITM-005", name = "Pure Cow Ghee 1L Jar", category = "Dairy", unit = "LTR", hsnCode = "0405", gstRate = 12.0, openingStock = 25.0, openingStockValue = 13500.0, purchasePrice = 540.0, sellingPrice = 680.0, minStockAlert = 10.0, isSample = true),
            ItemEntity(itemCode = "ITM-006", name = "Corrugated Shipping Box", category = "Packaging", unit = "BOX", hsnCode = "4819", gstRate = 18.0, openingStock = 40.0, openingStockValue = 3600.0, purchasePrice = 90.0, sellingPrice = 130.0, minStockAlert = 15.0, isSample = true),
            ItemEntity(itemCode = "ITM-007", name = "Detergent Bar Family Pack", category = "Home Care", unit = "PACKET", hsnCode = "3401", gstRate = 18.0, openingStock = 50.0, openingStockValue = 5500.0, purchasePrice = 110.0, sellingPrice = 150.0, minStockAlert = 12.0, isSample = true),
            ItemEntity(itemCode = "ITM-008", name = "LED Bulb 12W Cool White", category = "Electrical", unit = "PCS", hsnCode = "8539", gstRate = 12.0, openingStock = 35.0, openingStockValue = 2800.0, purchasePrice = 80.0, sellingPrice = 120.0, minStockAlert = 15.0, isSample = true),
            ItemEntity(itemCode = "ITM-009", name = "Stainless Steel Flask 1L", category = "Kitchenware", unit = "PCS", hsnCode = "9617", gstRate = 18.0, openingStock = 14.0, openingStockValue = 4900.0, purchasePrice = 350.0, sellingPrice = 495.0, minStockAlert = 8.0, isSample = true),
            ItemEntity(itemCode = "ITM-010", name = "Almond Dry Fruit Pack 500g", category = "Dry Fruits", unit = "PACKET", hsnCode = "0802", gstRate = 12.0, openingStock = 12.0, openingStockValue = 4800.0, purchasePrice = 400.0, sellingPrice = 540.0, minStockAlert = 10.0, isSample = true)
        )
        val itemIds = sampleItems.map { dao.insertItem(it) }
        val persistedItems = sampleItems.mapIndexed { idx, item -> item.copy(id = itemIds[idx]) }

        fun d(daysAgo: Int) = IndianFormatters.addDaysToIso(today, -daysAgo)

        suspend fun saveTrade(
            voucherNo: String,
            type: String,
            dateIso: String,
            partyId: Long,
            isInterState: Boolean,
            lineSpecs: List<Triple<ItemEntity, Double, Double>>, // item, qty, rate
            discountPerLine: Double = 0.0,
            paidAmount: Double,
            paymentMode: String,
            account: String,
            refVoucherId: Long? = null,
            refVoucherNo: String = "",
            notes: String = "",
            seq: Long
        ): Long {
            val lines = lineSpecs.map { (item, qty, rate) ->
                AccountingEngine.buildVoucherLine(item, qty, rate, discountPerLine, true, isInterState)
            }
            val taxable = IndianFormatters.round2(lines.sumOf { it.taxableAmount })
            val cgst = IndianFormatters.round2(lines.sumOf { it.cgstAmount })
            val sgst = IndianFormatters.round2(lines.sumOf { it.sgstAmount })
            val igst = IndianFormatters.round2(lines.sumOf { it.igstAmount })
            val disc = IndianFormatters.round2(lines.sumOf { it.discountAmount })
            val grand = IndianFormatters.round2(lines.sumOf { it.lineTotal })
            val effectivePaid = if (account == AccountTypes.NONE) 0.0 else IndianFormatters.round2(minOf(paidAmount, grand))
            val balance = IndianFormatters.round2(grand - effectivePaid)

            return dao.saveVoucherWithLines(
                VoucherEntity(
                    voucherNumber = voucherNo,
                    voucherType = type,
                    dateIso = dateIso,
                    financialYear = IndianFormatters.financialYearForIso(dateIso),
                    partyId = partyId,
                    referenceVoucherId = refVoucherId,
                    referenceVoucherNumber = refVoucherNo,
                    isInterState = isInterState,
                    discountTotal = disc,
                    taxableTotal = taxable,
                    cgstTotal = cgst,
                    sgstTotal = sgst,
                    igstTotal = igst,
                    grandTotal = grand,
                    paidAmount = effectivePaid,
                    balanceAmount = balance,
                    paymentMode = paymentMode,
                    cashBankAccount = account,
                    notes = notes,
                    isSample = true,
                    createdAt = baseTime + 100 + seq
                ),
                lines
            )
        }

        // ---- 3 Purchase Invoices ----
        val pur1Id = saveTrade(
            "PUR-0001", VoucherTypes.PURCHASE, d(42), s1, false,
            listOf(
                Triple(persistedItems[0], 100.0, 92.0),
                Triple(persistedItems[1], 60.0, 142.0),
                Triple(persistedItems[2], 120.0, 37.0)
            ),
            paidAmount = 12000.0, paymentMode = "Bank", account = AccountTypes.BANK,
            notes = "Monthly grain & oil restock", seq = 1
        )
        saveTrade(
            "PUR-0002", VoucherTypes.PURCHASE, d(28), s2, true,
            listOf(
                Triple(persistedItems[5], 50.0, 88.0),
                Triple(persistedItems[7], 40.0, 78.0)
            ),
            paidAmount = 0.0, paymentMode = "Credit", account = AccountTypes.NONE,
            notes = "Inter-state credit purchase (30 days)", seq = 2
        )
        saveTrade(
            "PUR-0003", VoucherTypes.PURCHASE, d(10), s3, true,
            listOf(
                Triple(persistedItems[4], 20.0, 545.0),
                Triple(persistedItems[6], 45.0, 108.0),
                Triple(persistedItems[8], 15.0, 345.0)
            ),
            paidAmount = 10000.0, paymentMode = "Bank", account = AccountTypes.BANK,
            notes = "FMCG & kitchenware stock", seq = 3
        )

        // ---- 5 Sales Invoices ----
        val inv1Id = saveTrade(
            "INV-0001", VoucherTypes.SALES, d(35), c1, false,
            listOf(
                Triple(persistedItems[0], 40.0, 115.0),
                Triple(persistedItems[1], 25.0, 175.0),
                Triple(persistedItems[3], 15.0, 275.0)
            ),
            discountPerLine = 50.0, paidAmount = 5000.0, paymentMode = "Cash", account = AccountTypes.CASH,
            notes = "Part cash, balance on credit", seq = 4
        )
        val inv2Id = saveTrade(
            "INV-0002", VoucherTypes.SALES, d(24), c2, true,
            listOf(
                Triple(persistedItems[4], 15.0, 680.0),
                Triple(persistedItems[6], 25.0, 150.0),
                Triple(persistedItems[9], 8.0, 540.0)
            ),
            paidAmount = 0.0, paymentMode = "Credit", account = AccountTypes.NONE,
            notes = "Inter-state IGST credit invoice", seq = 5
        )
        saveTrade(
            "INV-0003", VoucherTypes.SALES, d(16), c3, false,
            listOf(
                Triple(persistedItems[2], 60.0, 48.0),
                Triple(persistedItems[5], 20.0, 130.0),
                Triple(persistedItems[7], 30.0, 120.0)
            ),
            paidAmount = 9944.0, paymentMode = "UPI", account = AccountTypes.BANK,
            notes = "Full UPI payment received", seq = 6
        )
        saveTrade(
            "INV-0004", VoucherTypes.SALES, d(5), c4, true,
            listOf(
                Triple(persistedItems[8], 12.0, 495.0),
                Triple(persistedItems[0], 50.0, 116.0),
                Triple(persistedItems[4], 10.0, 685.0)
            ),
            paidAmount = 8000.0, paymentMode = "Bank", account = AccountTypes.BANK,
            notes = "Delhi dispatch via transport", seq = 7
        )
        saveTrade(
            "INV-0005", VoucherTypes.SALES, today, c5, false,
            listOf(
                Triple(persistedItems[1], 15.0, 175.0),
                Triple(persistedItems[3], 12.0, 275.0),
                Triple(persistedItems[7], 15.0, 120.0)
            ),
            paidAmount = 4500.0, paymentMode = "Cash", account = AccountTypes.CASH,
            notes = "Today's counter sale", seq = 8
        )

        // ---- 2 Sales Returns ----
        saveTrade(
            "SR-0001", VoucherTypes.SALES_RETURN, d(30), c1, false,
            listOf(Triple(persistedItems[3], 2.0, 275.0)),
            paidAmount = 0.0, paymentMode = "Credit", account = AccountTypes.NONE,
            refVoucherId = inv1Id, refVoucherNo = "INV-0001",
            notes = "2 damaged tea packets credited to party", seq = 9
        )
        saveTrade(
            "SR-0002", VoucherTypes.SALES_RETURN, d(20), c2, true,
            listOf(Triple(persistedItems[9], 2.0, 540.0)),
            paidAmount = 0.0, paymentMode = "Credit", account = AccountTypes.NONE,
            refVoucherId = inv2Id, refVoucherNo = "INV-0002",
            notes = "2 almond packs returned", seq = 10
        )

        // ---- 1 Purchase Return ----
        saveTrade(
            "PR-0001", VoucherTypes.PURCHASE_RETURN, d(38), s1, false,
            listOf(Triple(persistedItems[0], 10.0, 92.0)),
            paidAmount = 0.0, paymentMode = "Credit", account = AccountTypes.NONE,
            refVoucherId = pur1Id, refVoucherNo = "PUR-0001",
            notes = "10kg torn rice bag returned to supplier", seq = 11
        )

        // ---- 5 Receipts ----
        val receipts = listOf(
            CashFlowVoucherEntity(voucherNumber = "RCP-0001", voucherType = CashFlowTypes.RECEIPT, dateIso = d(32), financialYear = IndianFormatters.financialYearForIso(d(32)), partyId = c1, amount = 6000.0, paymentMode = "Cash", cashBankAccount = AccountTypes.CASH, referenceNumber = "CASH-101", remarks = "Part collection", isSample = true, createdAt = baseTime + 201),
            CashFlowVoucherEntity(voucherNumber = "RCP-0002", voucherType = CashFlowTypes.RECEIPT, dateIso = d(18), financialYear = IndianFormatters.financialYearForIso(d(18)), partyId = c2, amount = 10000.0, paymentMode = "Bank", cashBankAccount = AccountTypes.BANK, referenceNumber = "NEFT88421", remarks = "Against INV-0002", isSample = true, createdAt = baseTime + 202),
            CashFlowVoucherEntity(voucherNumber = "RCP-0003", voucherType = CashFlowTypes.RECEIPT, dateIso = d(12), financialYear = IndianFormatters.financialYearForIso(d(12)), partyId = c4, amount = 7500.0, paymentMode = "UPI", cashBankAccount = AccountTypes.BANK, referenceNumber = "UPI445120", remarks = "Opening balance recovery", isSample = true, createdAt = baseTime + 203),
            CashFlowVoucherEntity(voucherNumber = "RCP-0004", voucherType = CashFlowTypes.RECEIPT, dateIso = d(4), financialYear = IndianFormatters.financialYearForIso(d(4)), partyId = c5, amount = 3500.0, paymentMode = "Cash", cashBankAccount = AccountTypes.CASH, referenceNumber = "CASH-104", remarks = "Old dues received", isSample = true, createdAt = baseTime + 204),
            CashFlowVoucherEntity(voucherNumber = "RCP-0005", voucherType = CashFlowTypes.RECEIPT, dateIso = today, financialYear = IndianFormatters.financialYearForIso(today), partyId = c1, amount = 4000.0, paymentMode = "UPI", cashBankAccount = AccountTypes.BANK, referenceNumber = "UPI990112", remarks = "Today's collection", isSample = true, createdAt = baseTime + 205)
        )
        dao.insertCashFlowVouchers(receipts)

        // ---- 5 Payments ----
        val payments = listOf(
            CashFlowVoucherEntity(voucherNumber = "PAY-0001", voucherType = CashFlowTypes.PAYMENT, dateIso = d(36), financialYear = IndianFormatters.financialYearForIso(d(36)), partyId = s1, amount = 15000.0, paymentMode = "Bank", cashBankAccount = AccountTypes.BANK, referenceNumber = "IMPS22109", remarks = "Supplier settlement", isSample = true, createdAt = baseTime + 301),
            CashFlowVoucherEntity(voucherNumber = "PAY-0002", voucherType = CashFlowTypes.PAYMENT, dateIso = d(22), financialYear = IndianFormatters.financialYearForIso(d(22)), partyId = s2, amount = 8000.0, paymentMode = "Bank", cashBankAccount = AccountTypes.BANK, referenceNumber = "NEFT33104", remarks = "Part payment PUR-0002", isSample = true, createdAt = baseTime + 302),
            CashFlowVoucherEntity(voucherNumber = "PAY-0003", voucherType = CashFlowTypes.PAYMENT, dateIso = d(14), financialYear = IndianFormatters.financialYearForIso(d(14)), partyId = s3, amount = 12000.0, paymentMode = "Bank", cashBankAccount = AccountTypes.BANK, referenceNumber = "RTGS77123", remarks = "Old supplier balance", isSample = true, createdAt = baseTime + 303),
            CashFlowVoucherEntity(voucherNumber = "PAY-0004", voucherType = CashFlowTypes.PAYMENT, dateIso = d(6), financialYear = IndianFormatters.financialYearForIso(d(6)), partyId = s1, amount = 5000.0, paymentMode = "Cash", cashBankAccount = AccountTypes.CASH, referenceNumber = "CASH-204", remarks = "Cash advance to mill", isSample = true, createdAt = baseTime + 304),
            CashFlowVoucherEntity(voucherNumber = "PAY-0005", voucherType = CashFlowTypes.PAYMENT, dateIso = today, financialYear = IndianFormatters.financialYearForIso(today), partyId = s3, amount = 6000.0, paymentMode = "UPI", cashBankAccount = AccountTypes.BANK, referenceNumber = "UPI550291", remarks = "Today's supplier payment", isSample = true, createdAt = baseTime + 305)
        )
        dao.insertCashFlowVouchers(payments)

        // ---- 10 Expenses (5 Fixed + 5 Variable) ----
        val sampleExpenses = listOf(
            ExpenseEntity(expenseCode = "FEX-0001", expenseType = ExpenseTypes.FIXED, dateIso = d(25), financialYear = IndianFormatters.financialYearForIso(d(25)), category = "Rent", description = "Shop & Godown Monthly Rent", baseAmount = 12000.0, gstRate = 0.0, gstAmount = 0.0, totalAmount = 12000.0, paymentMode = "Bank", paidFrom = AccountTypes.BANK, remarks = "Monthly lease", isSample = true, createdAt = baseTime + 401),
            ExpenseEntity(expenseCode = "FEX-0002", expenseType = ExpenseTypes.FIXED, dateIso = d(24), financialYear = IndianFormatters.financialYearForIso(d(24)), category = "Salary", description = "Billing Staff & Helper Salary", baseAmount = 14000.0, gstRate = 0.0, gstAmount = 0.0, totalAmount = 14000.0, paymentMode = "Bank", paidFrom = AccountTypes.BANK, remarks = "Staff payroll", isSample = true, createdAt = baseTime + 402),
            ExpenseEntity(expenseCode = "FEX-0003", expenseType = ExpenseTypes.FIXED, dateIso = d(19), financialYear = IndianFormatters.financialYearForIso(d(19)), category = "Electricity Minimum Charges", description = "JVVNL Commercial Power Bill", baseAmount = 2400.0, gstRate = 0.0, gstAmount = 0.0, totalAmount = 2400.0, paymentMode = "UPI", paidFrom = AccountTypes.BANK, remarks = "Shop meter", isSample = true, createdAt = baseTime + 403),
            ExpenseEntity(expenseCode = "FEX-0004", expenseType = ExpenseTypes.FIXED, dateIso = d(15), financialYear = IndianFormatters.financialYearForIso(d(15)), category = "Internet", description = "Fiber Broadband & Landline", baseAmount = 850.0, gstRate = 18.0, gstAmount = 153.0, totalAmount = 1003.0, paymentMode = "UPI", paidFrom = AccountTypes.BANK, remarks = "Office utility", isSample = true, createdAt = baseTime + 404),
            ExpenseEntity(expenseCode = "FEX-0005", expenseType = ExpenseTypes.FIXED, dateIso = d(8), financialYear = IndianFormatters.financialYearForIso(d(8)), category = "Insurance", description = "Stock Fire & Burglary Policy", baseAmount = 1500.0, gstRate = 18.0, gstAmount = 270.0, totalAmount = 1770.0, paymentMode = "Bank", paidFrom = AccountTypes.BANK, remarks = "Monthly installment", isSample = true, createdAt = baseTime + 405),
            ExpenseEntity(expenseCode = "VEX-0001", expenseType = ExpenseTypes.VARIABLE, dateIso = d(34), financialYear = IndianFormatters.financialYearForIso(d(34)), category = "Transport", description = "Local Tempo Freight Delivery", baseAmount = 1100.0, gstRate = 0.0, gstAmount = 0.0, totalAmount = 1100.0, paymentMode = "Cash", paidFrom = AccountTypes.CASH, remarks = "INV-0001 delivery", isSample = true, createdAt = baseTime + 406),
            ExpenseEntity(expenseCode = "VEX-0002", expenseType = ExpenseTypes.VARIABLE, dateIso = d(23), financialYear = IndianFormatters.financialYearForIso(d(23)), category = "Packaging", description = "BOPP Tape & Stretch Wrap", baseAmount = 650.0, gstRate = 18.0, gstAmount = 117.0, totalAmount = 767.0, paymentMode = "Cash", paidFrom = AccountTypes.CASH, remarks = "Dispatch supplies", isSample = true, createdAt = baseTime + 407),
            ExpenseEntity(expenseCode = "VEX-0003", expenseType = ExpenseTypes.VARIABLE, dateIso = d(13), financialYear = IndianFormatters.financialYearForIso(d(13)), category = "Loading / Unloading", description = "Hamali Charges for Truck Unload", baseAmount = 800.0, gstRate = 0.0, gstAmount = 0.0, totalAmount = 800.0, paymentMode = "Cash", paidFrom = AccountTypes.CASH, remarks = "PUR-0003 unload", isSample = true, createdAt = baseTime + 408),
            ExpenseEntity(expenseCode = "VEX-0004", expenseType = ExpenseTypes.VARIABLE, dateIso = d(5), financialYear = IndianFormatters.financialYearForIso(d(5)), category = "Commission", description = "Sales Agent Commission", baseAmount = 950.0, gstRate = 0.0, gstAmount = 0.0, totalAmount = 950.0, paymentMode = "UPI", paidFrom = AccountTypes.BANK, remarks = "Delhi order booking", isSample = true, createdAt = baseTime + 409),
            ExpenseEntity(expenseCode = "VEX-0005", expenseType = ExpenseTypes.VARIABLE, dateIso = today, financialYear = IndianFormatters.financialYearForIso(today), category = "Repair", description = "Weighing Scale Calibration", baseAmount = 450.0, gstRate = 0.0, gstAmount = 0.0, totalAmount = 450.0, paymentMode = "Cash", paidFrom = AccountTypes.CASH, remarks = "Counter maintenance", isSample = true, createdAt = baseTime + 410)
        )
        dao.insertExpenses(sampleExpenses)

        dao.upsertSettings(settings.copy(hasSeededSampleData = true))
    }
}
