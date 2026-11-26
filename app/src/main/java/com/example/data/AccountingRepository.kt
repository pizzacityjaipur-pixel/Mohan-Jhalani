package com.example.data

import com.example.data.db.AccountingDao
import com.example.data.db.AppSettingsEntity
import com.example.data.db.CashFlowVoucherEntity
import com.example.data.db.CompanyProfileEntity
import com.example.data.db.ExpenseEntity
import com.example.data.db.ItemEntity
import com.example.data.db.PartyEntity
import com.example.data.db.StockAdjustmentEntity
import com.example.data.db.VoucherEntity
import com.example.data.db.VoucherLineEntity
import com.example.data.db.VoucherWithLines
import com.example.domain.BackupAndExportManager
import com.example.domain.BackupPayload
import com.example.domain.SampleDataSeeder
import com.example.util.IndianFormatters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.Locale

data class RawAccountingBundle(
    val company: CompanyProfileEntity,
    val settings: AppSettingsEntity,
    val parties: List<PartyEntity>,
    val items: List<ItemEntity>,
    val vouchers: List<VoucherWithLines>,
    val cashFlowVouchers: List<CashFlowVoucherEntity>,
    val expenses: List<ExpenseEntity>,
    val stockAdjustments: List<StockAdjustmentEntity>
)

class AccountingRepository(private val dao: AccountingDao) {

    fun observeAllData(): Flow<RawAccountingBundle> {
        val coreFlow = combine(
            dao.observeCompany(),
            dao.observeSettings(),
            dao.observeParties(),
            dao.observeItems()
        ) { company, settings, parties, items ->
            Quad(
                company ?: CompanyProfileEntity(),
                settings ?: AppSettingsEntity(),
                parties,
                items
            )
        }

        val txFlow = combine(
            dao.observeVouchersWithLines(),
            dao.observeCashFlowVouchers(),
            dao.observeExpenses(),
            dao.observeStockAdjustments()
        ) { vouchers, cashFlow, expenses, adjustments ->
            Quad(vouchers, cashFlow, expenses, adjustments)
        }

        return combine(coreFlow, txFlow) { core, tx ->
            RawAccountingBundle(
                company = core.a,
                settings = core.b,
                parties = core.c,
                items = core.d,
                vouchers = tx.a,
                cashFlowVouchers = tx.b,
                expenses = tx.c,
                stockAdjustments = tx.d
            )
        }
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    suspend fun initializeDatabase() {
        SampleDataSeeder.seedIfNeeded(dao, force = false)
    }

    // ---- Company & Settings ----
    suspend fun saveCompany(company: CompanyProfileEntity) {
        dao.upsertCompany(company.copy(id = 1, updatedAt = System.currentTimeMillis()))
    }

    suspend fun saveSettings(settings: AppSettingsEntity) {
        dao.upsertSettings(settings.copy(id = 1))
    }

    suspend fun markBackupCompleted() {
        val current = dao.getSettings() ?: AppSettingsEntity()
        dao.upsertSettings(current.copy(lastBackupDateIso = IndianFormatters.todayIso()))
    }

    // ---- Party Master ----
    suspend fun nextPartyCode(): String {
        val existing = dao.getAllParties().map { it.partyCode }
        return nextSequenceCode("PTY", existing, 3)
    }

    suspend fun saveParty(party: PartyEntity): Result<Long> {
        val trimmedName = party.name.trim()
        if (trimmedName.isBlank()) return Result.failure(IllegalArgumentException("Party name is required."))

        val existing = dao.getAllParties().filter { it.id != party.id }
        val dupName = existing.firstOrNull { it.name.equals(trimmedName, ignoreCase = true) }
        if (dupName != null) {
            return Result.failure(IllegalArgumentException("Duplicate party name: '${dupName.name}' already exists."))
        }
        val cleanMobile = party.mobile.trim()
        if (cleanMobile.isNotEmpty()) {
            val dupMob = existing.firstOrNull { it.mobile.trim() == cleanMobile }
            if (dupMob != null) {
                return Result.failure(IllegalArgumentException("Mobile number already assigned to '${dupMob.name}'."))
            }
        }
        val cleanGstin = party.gstin.trim().uppercase(Locale.US)
        if (cleanGstin.isNotEmpty()) {
            val dupGst = existing.firstOrNull { it.gstin.trim().equals(cleanGstin, ignoreCase = true) }
            if (dupGst != null) {
                return Result.failure(IllegalArgumentException("GSTIN already assigned to '${dupGst.name}'."))
            }
        }

        val code = party.partyCode.ifBlank { nextPartyCode() }
        val toSave = party.copy(
            partyCode = code,
            name = trimmedName,
            mobile = cleanMobile,
            gstin = cleanGstin
        )
        return runCatching {
            if (toSave.id == 0L) {
                dao.insertParty(toSave)
            } else {
                dao.updateParty(toSave)
                toSave.id
            }
        }
    }

    suspend fun deleteParty(partyId: Long): Result<Unit> {
        val voucherCount = dao.countVouchersForParty(partyId) + dao.countCashFlowForParty(partyId)
        if (voucherCount > 0) {
            return Result.failure(
                IllegalStateException("Cannot delete party with $voucherCount linked transactions. Delete those vouchers first.")
            )
        }
        dao.deletePartyById(partyId)
        return Result.success(Unit)
    }

    // ---- Item Master ----
    suspend fun nextItemCode(): String {
        val existing = dao.getAllItems().map { it.itemCode }
        return nextSequenceCode("ITM", existing, 3)
    }

    suspend fun saveItem(item: ItemEntity): Result<Long> {
        val trimmedName = item.name.trim()
        if (trimmedName.isBlank()) return Result.failure(IllegalArgumentException("Item name is required."))
        val existing = dao.getAllItems().filter { it.id != item.id }
        val dup = existing.firstOrNull { it.name.equals(trimmedName, ignoreCase = true) }
        if (dup != null) {
            return Result.failure(IllegalArgumentException("Duplicate item name: '${dup.name}' already exists."))
        }
        val code = item.itemCode.ifBlank { nextItemCode() }
        val openingVal = if (item.openingStockValue > 0.0) {
            item.openingStockValue
        } else {
            IndianFormatters.round2(item.openingStock * item.purchasePrice)
        }
        val toSave = item.copy(itemCode = code, name = trimmedName, openingStockValue = openingVal)
        return runCatching {
            if (toSave.id == 0L) {
                dao.insertItem(toSave)
            } else {
                dao.updateItem(toSave)
                toSave.id
            }
        }
    }

    suspend fun deleteItem(itemId: Long): Result<Unit> {
        val refs = dao.countVoucherLinesForItem(itemId) + dao.countAdjustmentsForItem(itemId)
        if (refs > 0) {
            return Result.failure(
                IllegalStateException("Cannot delete item referenced in $refs transactions. Mark it Inactive instead.")
            )
        }
        dao.deleteItemById(itemId)
        return Result.success(Unit)
    }

    // ---- Trade Vouchers ----
    suspend fun nextVoucherNumber(prefix: String): String {
        val existing = dao.getAllVouchers().map { it.voucherNumber }
        return nextSequenceCode(prefix, existing, 4)
    }

    suspend fun saveTradeVoucher(voucher: VoucherEntity, lines: List<VoucherLineEntity>): Result<Long> {
        if (lines.isEmpty()) return Result.failure(IllegalArgumentException("Add at least one item line."))
        if (voucher.partyId <= 0L) return Result.failure(IllegalArgumentException("Select a valid party."))
        return runCatching {
            dao.saveVoucherWithLines(voucher, lines)
        }
    }

    suspend fun deleteTradeVoucher(voucherId: Long) {
        dao.deleteVoucherById(voucherId)
    }

    // ---- Cash Flow Vouchers (Receipts, Payments, Contra) ----
    suspend fun nextCashFlowNumber(prefix: String): String {
        val existing = dao.getAllCashFlowVouchers().map { it.voucherNumber }
        return nextSequenceCode(prefix, existing, 4)
    }

    suspend fun saveCashFlowVoucher(voucher: CashFlowVoucherEntity): Result<Long> {
        if (voucher.amount <= 0.0) return Result.failure(IllegalArgumentException("Amount must be greater than zero."))
        return runCatching {
            if (voucher.id == 0L) {
                dao.insertCashFlowVoucher(voucher)
            } else {
                dao.updateCashFlowVoucher(voucher)
                voucher.id
            }
        }
    }

    suspend fun deleteCashFlowVoucher(id: Long) {
        dao.deleteCashFlowVoucherById(id)
    }

    // ---- Expenses ----
    suspend fun nextExpenseCode(prefix: String): String {
        val existing = dao.getAllExpenses().map { it.expenseCode }
        return nextSequenceCode(prefix, existing, 4)
    }

    suspend fun saveExpense(expense: ExpenseEntity): Result<Long> {
        if (expense.baseAmount <= 0.0) return Result.failure(IllegalArgumentException("Expense amount must be greater than zero."))
        return runCatching {
            if (expense.id == 0L) {
                dao.insertExpense(expense)
            } else {
                dao.updateExpense(expense)
                expense.id
            }
        }
    }

    suspend fun deleteExpense(id: Long) {
        dao.deleteExpenseById(id)
    }

    // ---- Stock Adjustments ----
    suspend fun nextAdjustmentCode(prefix: String): String {
        val existing = dao.getAllStockAdjustments().map { it.adjustmentCode }
        return nextSequenceCode(prefix, existing, 4)
    }

    suspend fun saveStockAdjustment(adjustment: StockAdjustmentEntity): Result<Long> {
        if (adjustment.quantity <= 0.0) return Result.failure(IllegalArgumentException("Adjustment quantity must be > 0."))
        if (adjustment.reason.isBlank()) return Result.failure(IllegalArgumentException("Adjustment reason is required."))
        return runCatching {
            if (adjustment.id == 0L) {
                dao.insertStockAdjustment(adjustment)
            } else {
                dao.updateStockAdjustment(adjustment)
                adjustment.id
            }
        }
    }

    suspend fun deleteStockAdjustment(id: Long) {
        dao.deleteStockAdjustmentById(id)
    }

    // ---- Sample Data, Backup & Restore ----
    suspend fun removeSampleDataOnly() {
        dao.removeSampleDataOnly()
    }

    suspend fun reseedSampleData() {
        SampleDataSeeder.seedIfNeeded(dao, force = true)
    }

    suspend fun factoryResetAllData() {
        dao.clearAllTransactionalAndMasterData()
        val settings = dao.getSettings() ?: AppSettingsEntity()
        dao.upsertSettings(settings.copy(hasSeededSampleData = true))
    }

    suspend fun buildBackupJson(): String {
        val payload = BackupPayload(
            company = dao.getCompany() ?: CompanyProfileEntity(),
            settings = dao.getSettings() ?: AppSettingsEntity(),
            parties = dao.getAllParties(),
            items = dao.getAllItems(),
            vouchers = dao.getAllVouchers(),
            voucherLines = dao.getAllVoucherLines(),
            cashFlowVouchers = dao.getAllCashFlowVouchers(),
            expenses = dao.getAllExpenses(),
            stockAdjustments = dao.getAllStockAdjustments()
        )
        markBackupCompleted()
        return BackupAndExportManager.serializeBackup(payload)
    }

    suspend fun restoreFromBackupJson(json: String): Result<BackupPayload> {
        return runCatching {
            val payload = BackupAndExportManager.deserializeBackup(json)
            dao.restoreFullSnapshot(
                company = payload.company,
                settings = payload.settings,
                parties = payload.parties,
                items = payload.items,
                vouchers = payload.vouchers,
                voucherLines = payload.voucherLines,
                cashFlowVouchers = payload.cashFlowVouchers,
                expenses = payload.expenses,
                stockAdjustments = payload.stockAdjustments
            )
            payload
        }
    }

    companion object {
        fun nextSequenceCode(prefix: String, existingCodes: List<String>, digits: Int): String {
            val cleanPrefix = prefix.trim().uppercase(Locale.US).ifBlank { "DOC" }
            val regex = Regex("^${Regex.escape(cleanPrefix)}-(\\d+)$")
            val maxNum = existingCodes.mapNotNull { code ->
                regex.matchEntire(code.trim().uppercase(Locale.US))?.groupValues?.get(1)?.toIntOrNull()
            }.maxOrNull() ?: 0
            return "$cleanPrefix-${String.format(Locale.US, "%0${digits}d", maxNum + 1)}"
        }
    }
}
