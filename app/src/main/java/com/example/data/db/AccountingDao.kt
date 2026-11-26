package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountingDao {

    // ---- Company & Settings ----
    @Query("SELECT * FROM company_profile WHERE id = 1")
    fun observeCompany(): Flow<CompanyProfileEntity?>

    @Query("SELECT * FROM company_profile WHERE id = 1")
    suspend fun getCompany(): CompanyProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCompany(company: CompanyProfileEntity)

    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun getSettings(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: AppSettingsEntity)

    // ---- Parties ----
    @Query("SELECT * FROM parties ORDER BY name COLLATE NOCASE ASC")
    fun observeParties(): Flow<List<PartyEntity>>

    @Query("SELECT * FROM parties ORDER BY id ASC")
    suspend fun getAllParties(): List<PartyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertParty(party: PartyEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertParties(parties: List<PartyEntity>)

    @Update
    suspend fun updateParty(party: PartyEntity)

    @Query("DELETE FROM parties WHERE id = :id")
    suspend fun deletePartyById(id: Long)

    @Query("SELECT COUNT(*) FROM vouchers WHERE partyId = :partyId")
    suspend fun countVouchersForParty(partyId: Long): Int

    @Query("SELECT COUNT(*) FROM cash_flow_vouchers WHERE partyId = :partyId")
    suspend fun countCashFlowForParty(partyId: Long): Int

    // ---- Items ----
    @Query("SELECT * FROM items ORDER BY name COLLATE NOCASE ASC")
    fun observeItems(): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items ORDER BY id ASC")
    suspend fun getAllItems(): List<ItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: ItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<ItemEntity>)

    @Update
    suspend fun updateItem(item: ItemEntity)

    @Query("DELETE FROM items WHERE id = :id")
    suspend fun deleteItemById(id: Long)

    @Query("SELECT COUNT(*) FROM voucher_lines WHERE itemId = :itemId")
    suspend fun countVoucherLinesForItem(itemId: Long): Int

    @Query("SELECT COUNT(*) FROM stock_adjustments WHERE itemId = :itemId")
    suspend fun countAdjustmentsForItem(itemId: Long): Int

    // ---- Trade Vouchers (Sales, Purchase, Sales Return, Purchase Return) ----
    @Transaction
    @Query("SELECT * FROM vouchers ORDER BY dateIso DESC, id DESC")
    fun observeVouchersWithLines(): Flow<List<VoucherWithLines>>

    @Query("SELECT * FROM vouchers ORDER BY id ASC")
    suspend fun getAllVouchers(): List<VoucherEntity>

    @Query("SELECT * FROM voucher_lines ORDER BY id ASC")
    suspend fun getAllVoucherLines(): List<VoucherLineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVoucher(voucher: VoucherEntity): Long

    @Update
    suspend fun updateVoucher(voucher: VoucherEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVoucherLines(lines: List<VoucherLineEntity>)

    @Query("DELETE FROM voucher_lines WHERE voucherId = :voucherId")
    suspend fun deleteLinesForVoucher(voucherId: Long)

    @Query("DELETE FROM vouchers WHERE id = :id")
    suspend fun deleteVoucherById(id: Long)

    @Transaction
    suspend fun saveVoucherWithLines(
        voucher: VoucherEntity,
        lines: List<VoucherLineEntity>
    ): Long {
        val voucherId = if (voucher.id == 0L) {
            insertVoucher(voucher)
        } else {
            updateVoucher(voucher)
            deleteLinesForVoucher(voucher.id)
            voucher.id
        }
        val linkedLines = lines.map { it.copy(id = 0L, voucherId = voucherId) }
        insertVoucherLines(linkedLines)
        return voucherId
    }

    // ---- Cash Flow Vouchers (Receipts, Payments, Contra Transfers) ----
    @Query("SELECT * FROM cash_flow_vouchers ORDER BY dateIso DESC, id DESC")
    fun observeCashFlowVouchers(): Flow<List<CashFlowVoucherEntity>>

    @Query("SELECT * FROM cash_flow_vouchers ORDER BY id ASC")
    suspend fun getAllCashFlowVouchers(): List<CashFlowVoucherEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCashFlowVoucher(voucher: CashFlowVoucherEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCashFlowVouchers(vouchers: List<CashFlowVoucherEntity>)

    @Update
    suspend fun updateCashFlowVoucher(voucher: CashFlowVoucherEntity)

    @Query("DELETE FROM cash_flow_vouchers WHERE id = :id")
    suspend fun deleteCashFlowVoucherById(id: Long)

    // ---- Expenses ----
    @Query("SELECT * FROM expenses ORDER BY dateIso DESC, id DESC")
    fun observeExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY id ASC")
    suspend fun getAllExpenses(): List<ExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenses(expenses: List<ExpenseEntity>)

    @Update
    suspend fun updateExpense(expense: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteExpenseById(id: Long)

    // ---- Stock Adjustments ----
    @Query("SELECT * FROM stock_adjustments ORDER BY dateIso DESC, id DESC")
    fun observeStockAdjustments(): Flow<List<StockAdjustmentEntity>>

    @Query("SELECT * FROM stock_adjustments ORDER BY id ASC")
    suspend fun getAllStockAdjustments(): List<StockAdjustmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockAdjustment(adjustment: StockAdjustmentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockAdjustments(adjustments: List<StockAdjustmentEntity>)

    @Update
    suspend fun updateStockAdjustment(adjustment: StockAdjustmentEntity)

    @Query("DELETE FROM stock_adjustments WHERE id = :id")
    suspend fun deleteStockAdjustmentById(id: Long)

    // ---- Sample Data Removal (preserves real user entries!) ----
    @Query("DELETE FROM stock_adjustments WHERE isSample = 1")
    suspend fun deleteSampleAdjustments()

    @Query("DELETE FROM expenses WHERE isSample = 1")
    suspend fun deleteSampleExpenses()

    @Query("DELETE FROM cash_flow_vouchers WHERE isSample = 1")
    suspend fun deleteSampleCashFlowVouchers()

    @Query("DELETE FROM vouchers WHERE isSample = 1")
    suspend fun deleteSampleVouchers()

    @Query("DELETE FROM items WHERE isSample = 1 AND id NOT IN (SELECT DISTINCT itemId FROM voucher_lines) AND id NOT IN (SELECT DISTINCT itemId FROM stock_adjustments)")
    suspend fun deleteUnreferencedSampleItems()

    @Query("DELETE FROM parties WHERE isSample = 1 AND id NOT IN (SELECT DISTINCT partyId FROM vouchers) AND id NOT IN (SELECT DISTINCT partyId FROM cash_flow_vouchers WHERE partyId IS NOT NULL)")
    suspend fun deleteUnreferencedSampleParties()

    @Transaction
    suspend fun removeSampleDataOnly() {
        deleteSampleAdjustments()
        deleteSampleExpenses()
        deleteSampleCashFlowVouchers()
        deleteSampleVouchers()
        deleteUnreferencedSampleItems()
        deleteUnreferencedSampleParties()
    }

    // ---- Full Wipe (for Restore / Factory Reset after explicit confirmation) ----
    @Query("DELETE FROM stock_adjustments")
    suspend fun clearAllAdjustments()

    @Query("DELETE FROM expenses")
    suspend fun clearAllExpenses()

    @Query("DELETE FROM cash_flow_vouchers")
    suspend fun clearAllCashFlowVouchers()

    @Query("DELETE FROM voucher_lines")
    suspend fun clearAllVoucherLines()

    @Query("DELETE FROM vouchers")
    suspend fun clearAllVouchers()

    @Query("DELETE FROM items")
    suspend fun clearAllItems()

    @Query("DELETE FROM parties")
    suspend fun clearAllParties()

    @Transaction
    suspend fun clearAllTransactionalAndMasterData() {
        clearAllAdjustments()
        clearAllExpenses()
        clearAllCashFlowVouchers()
        clearAllVoucherLines()
        clearAllVouchers()
        clearAllItems()
        clearAllParties()
    }

    @Transaction
    suspend fun restoreFullSnapshot(
        company: CompanyProfileEntity,
        settings: AppSettingsEntity,
        parties: List<PartyEntity>,
        items: List<ItemEntity>,
        vouchers: List<VoucherEntity>,
        voucherLines: List<VoucherLineEntity>,
        cashFlowVouchers: List<CashFlowVoucherEntity>,
        expenses: List<ExpenseEntity>,
        stockAdjustments: List<StockAdjustmentEntity>
    ) {
        clearAllTransactionalAndMasterData()
        upsertCompany(company)
        upsertSettings(settings)
        if (parties.isNotEmpty()) insertParties(parties)
        if (items.isNotEmpty()) insertItems(items)
        vouchers.forEach { insertVoucher(it) }
        if (voucherLines.isNotEmpty()) insertVoucherLines(voucherLines)
        if (cashFlowVouchers.isNotEmpty()) insertCashFlowVouchers(cashFlowVouchers)
        if (expenses.isNotEmpty()) insertExpenses(expenses)
        if (stockAdjustments.isNotEmpty()) insertStockAdjustments(stockAdjustments)
    }
}
