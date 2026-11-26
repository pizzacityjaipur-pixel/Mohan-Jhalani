package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AccountingRepository
import com.example.data.db.AccountTypes
import com.example.data.db.AppSettingsEntity
import com.example.data.db.CashFlowTypes
import com.example.data.db.CashFlowVoucherEntity
import com.example.data.db.CompanyProfileEntity
import com.example.data.db.ExpenseEntity
import com.example.data.db.ExpenseTypes
import com.example.data.db.ItemEntity
import com.example.data.db.PartyEntity
import com.example.data.db.StockAdjustmentEntity
import com.example.data.db.VoucherEntity
import com.example.data.db.VoucherLineEntity
import com.example.data.db.VoucherTypes
import com.example.domain.AccountingEngine
import com.example.domain.AccountingSnapshot
import com.example.domain.ExportReportSpec
import com.example.ui.navigation.AppModule
import com.example.util.IndianFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AccountingUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val currentModule: AppModule = AppModule.DASHBOARD,
    val selectedFyFilter: String = "", // empty means use company.activeFinancialYear, "ALL" for all FYs
    val snapshot: AccountingSnapshot? = null
)

sealed interface UiEvent {
    data class ShowMessage(val message: String, val isError: Boolean = false) : UiEvent
    data class RequestJsonBackupExport(val suggestedFileName: String, val jsonContent: String) : UiEvent
    data class RequestCsvExport(val suggestedFileName: String, val csvContent: String) : UiEvent
    data class RequestPdfExport(val suggestedFileName: String, val spec: ExportReportSpec) : UiEvent
}

class AccountingViewModel(
    private val repository: AccountingRepository
) : ViewModel() {

    private val _currentModule = MutableStateFlow(AppModule.DASHBOARD)
    private val _selectedFy = MutableStateFlow("")
    private val _isSaving = MutableStateFlow(false)
    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    val uiState: StateFlow<AccountingUiState> = combine(
        repository.observeAllData(),
        _currentModule,
        _selectedFy,
        _isSaving
    ) { bundle, module, fyOverride, saving ->
        val effectiveFy = fyOverride.ifBlank { bundle.company.activeFinancialYear }
        val snapshot = AccountingEngine.computeSnapshot(
            company = bundle.company,
            settings = bundle.settings,
            parties = bundle.parties,
            items = bundle.items,
            allVouchers = bundle.vouchers,
            allCashFlow = bundle.cashFlowVouchers,
            allExpenses = bundle.expenses,
            allAdjustments = bundle.stockAdjustments,
            activeFinancialYear = effectiveFy
        )
        AccountingUiState(
            isLoading = false,
            isSaving = saving,
            currentModule = module,
            selectedFyFilter = effectiveFy,
            snapshot = snapshot
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AccountingUiState(isLoading = true)
        )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.initializeDatabase()
        }
    }

    fun selectModule(module: AppModule) {
        _currentModule.value = module
    }

    fun selectFinancialYear(fy: String) {
        _selectedFy.value = fy
        if (fy != "ALL" && fy.isNotBlank()) {
            val currentCompany = uiState.value.snapshot?.company ?: return
            if (currentCompany.activeFinancialYear != fy) {
                runSaveAction("Switched Financial Year to $fy") {
                    repository.saveCompany(currentCompany.copy(activeFinancialYear = fy))
                    Result.success(Unit)
                }
            }
        }
    }

    private fun runSaveAction(
        successMessage: String,
        block: suspend () -> Result<Any>
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            _isSaving.value = true
            try {
                val res = block()
                if (res.isSuccess) {
                    _events.emit(UiEvent.ShowMessage(successMessage))
                } else {
                    _events.emit(UiEvent.ShowMessage(res.exceptionOrNull()?.message ?: "Operation failed", isError = true))
                }
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage(e.message ?: "Unexpected error occurred", isError = true))
            } finally {
                _isSaving.value = false
            }
        }
    }

    // ---- Company & Settings ----
    fun saveCompany(company: CompanyProfileEntity) {
        runSaveAction("Company profile saved offline") {
            repository.saveCompany(company)
            _selectedFy.value = company.activeFinancialYear
            Result.success(Unit)
        }
    }

    fun saveSettings(settings: AppSettingsEntity) {
        runSaveAction("Settings updated") {
            repository.saveSettings(settings)
            Result.success(Unit)
        }
    }

    // ---- Parties ----
    fun saveParty(party: PartyEntity) {
        val label = if (party.id == 0L) "Party created" else "Party updated"
        runSaveAction(label) { repository.saveParty(party) }
    }

    fun deleteParty(partyId: Long) {
        runSaveAction("Party deleted") { repository.deleteParty(partyId) }
    }

    // ---- Items ----
    fun saveItem(item: ItemEntity) {
        val label = if (item.id == 0L) "Item saved" else "Item updated"
        runSaveAction(label) { repository.saveItem(item) }
    }

    fun deleteItem(itemId: Long) {
        runSaveAction("Item deleted") { repository.deleteItem(itemId) }
    }

    // ---- Trade Vouchers (Sales, Purchase, Sales Return, Purchase Return) ----
    fun saveTradeVoucher(
        existingId: Long,
        existingNumber: String,
        voucherType: String,
        dateIso: String,
        party: PartyEntity,
        lines: List<VoucherLineEntity>,
        paidAmount: Double,
        paymentMode: String,
        referenceVoucherId: Long?,
        referenceVoucherNumber: String,
        notes: String,
        taxInclusive: Boolean
    ) {
        val snapshot = uiState.value.snapshot ?: return
        val settings = snapshot.settings
        val company = snapshot.company
        val prefix = when (voucherType) {
            VoucherTypes.SALES -> settings.invoicePrefix
            VoucherTypes.PURCHASE -> settings.purchasePrefix
            VoucherTypes.SALES_RETURN -> settings.salesReturnPrefix
            VoucherTypes.PURCHASE_RETURN -> settings.purchaseReturnPrefix
            else -> "VCH"
        }

        val isInterState = !company.state.equals(party.state, ignoreCase = true)
        val taxable = IndianFormatters.round2(lines.sumOf { it.taxableAmount })
        val cgst = IndianFormatters.round2(lines.sumOf { it.cgstAmount })
        val sgst = IndianFormatters.round2(lines.sumOf { it.sgstAmount })
        val igst = IndianFormatters.round2(lines.sumOf { it.igstAmount })
        val discount = IndianFormatters.round2(lines.sumOf { it.discountAmount })
        val grandTotal = IndianFormatters.round2(lines.sumOf { it.lineTotal })

        val cashBankAccount = when {
            paymentMode.equals("Credit", ignoreCase = true) ||
                paymentMode.equals("Party Account", ignoreCase = true) -> AccountTypes.NONE
            paymentMode.equals("Cash", ignoreCase = true) -> AccountTypes.CASH
            else -> AccountTypes.BANK // UPI, Bank, Cheque, Card
        }
        val effectivePaid = if (cashBankAccount == AccountTypes.NONE) {
            0.0
        } else {
            IndianFormatters.round2(paidAmount.coerceIn(0.0, grandTotal))
        }
        val balance = IndianFormatters.round2(grandTotal - effectivePaid)

        runSaveAction(if (existingId == 0L) "Voucher saved & accounts updated" else "Voucher updated & ledger recalculated") {
            val voucherNo = existingNumber.ifBlank { repository.nextVoucherNumber(prefix) }
            val voucher = VoucherEntity(
                id = existingId,
                voucherNumber = voucherNo,
                voucherType = voucherType,
                dateIso = dateIso,
                financialYear = IndianFormatters.financialYearForIso(dateIso),
                partyId = party.id,
                referenceVoucherId = referenceVoucherId,
                referenceVoucherNumber = referenceVoucherNumber,
                isInterState = isInterState,
                taxInclusive = taxInclusive,
                discountTotal = discount,
                taxableTotal = taxable,
                cgstTotal = cgst,
                sgstTotal = sgst,
                igstTotal = igst,
                grandTotal = grandTotal,
                paidAmount = effectivePaid,
                balanceAmount = balance,
                paymentMode = paymentMode,
                cashBankAccount = cashBankAccount,
                notes = notes.trim(),
                isSample = false
            )
            repository.saveTradeVoucher(voucher, lines)
        }
    }

    fun deleteTradeVoucher(voucherId: Long) {
        runSaveAction("Voucher deleted & balances reversed") {
            repository.deleteTradeVoucher(voucherId)
            Result.success(Unit)
        }
    }

    // ---- Receipts, Payments & Contra Transfers ----
    fun saveCashFlowVoucher(
        existingId: Long,
        existingNumber: String,
        voucherType: String,
        dateIso: String,
        partyId: Long?,
        referenceVoucherId: Long?,
        amount: Double,
        paymentMode: String,
        cashBankAccount: String,
        referenceNumber: String,
        remarks: String
    ) {
        val settings = uiState.value.snapshot?.settings ?: AppSettingsEntity()
        val prefix = when (voucherType) {
            CashFlowTypes.RECEIPT -> settings.receiptPrefix
            CashFlowTypes.PAYMENT -> settings.paymentPrefix
            else -> settings.contraPrefix
        }
        runSaveAction(if (existingId == 0L) "Entry saved" else "Entry updated") {
            val number = existingNumber.ifBlank { repository.nextCashFlowNumber(prefix) }
            val entity = CashFlowVoucherEntity(
                id = existingId,
                voucherNumber = number,
                voucherType = voucherType,
                dateIso = dateIso,
                financialYear = IndianFormatters.financialYearForIso(dateIso),
                partyId = partyId,
                referenceVoucherId = referenceVoucherId,
                amount = IndianFormatters.round2(amount),
                paymentMode = paymentMode,
                cashBankAccount = cashBankAccount,
                referenceNumber = referenceNumber.trim(),
                remarks = remarks.trim(),
                isSample = false
            )
            repository.saveCashFlowVoucher(entity)
        }
    }

    fun deleteCashFlowVoucher(id: Long) {
        runSaveAction("Entry deleted & book updated") {
            repository.deleteCashFlowVoucher(id)
            Result.success(Unit)
        }
    }

    // ---- Expenses ----
    fun saveExpense(
        existingId: Long,
        existingCode: String,
        expenseType: String,
        dateIso: String,
        category: String,
        description: String,
        baseAmount: Double,
        gstRate: Double,
        paymentMode: String,
        paidFrom: String,
        remarks: String
    ) {
        val settings = uiState.value.snapshot?.settings ?: AppSettingsEntity()
        val prefix = if (expenseType == ExpenseTypes.FIXED) settings.fixedExpensePrefix else settings.variableExpensePrefix
        val gstAmt = IndianFormatters.round2(baseAmount * gstRate / 100.0)
        val total = IndianFormatters.round2(baseAmount + gstAmt)

        runSaveAction(if (existingId == 0L) "Expense recorded" else "Expense updated") {
            val code = existingCode.ifBlank { repository.nextExpenseCode(prefix) }
            repository.saveExpense(
                ExpenseEntity(
                    id = existingId,
                    expenseCode = code,
                    expenseType = expenseType,
                    dateIso = dateIso,
                    financialYear = IndianFormatters.financialYearForIso(dateIso),
                    category = category,
                    description = description.trim().ifBlank { category },
                    baseAmount = IndianFormatters.round2(baseAmount),
                    gstRate = gstRate,
                    gstAmount = gstAmt,
                    totalAmount = total,
                    paymentMode = paymentMode,
                    paidFrom = paidFrom,
                    remarks = remarks.trim(),
                    isSample = false
                )
            )
        }
    }

    fun deleteExpense(id: Long) {
        runSaveAction("Expense deleted & P&L recalculated") {
            repository.deleteExpense(id)
            Result.success(Unit)
        }
    }

    // ---- Stock Adjustments ----
    fun saveStockAdjustment(
        existingId: Long,
        existingCode: String,
        dateIso: String,
        itemId: Long,
        adjustmentType: String,
        direction: String,
        quantity: Double,
        unitCost: Double,
        reason: String
    ) {
        val settings = uiState.value.snapshot?.settings ?: AppSettingsEntity()
        runSaveAction(if (existingId == 0L) "Stock adjustment recorded" else "Stock adjustment updated") {
            val code = existingCode.ifBlank { repository.nextAdjustmentCode(settings.adjustmentPrefix) }
            repository.saveStockAdjustment(
                StockAdjustmentEntity(
                    id = existingId,
                    adjustmentCode = code,
                    dateIso = dateIso,
                    financialYear = IndianFormatters.financialYearForIso(dateIso),
                    itemId = itemId,
                    adjustmentType = adjustmentType,
                    direction = direction,
                    quantity = quantity,
                    unitCost = unitCost,
                    reason = reason.trim(),
                    isSample = false
                )
            )
        }
    }

    fun deleteStockAdjustment(id: Long) {
        runSaveAction("Stock adjustment deleted") {
            repository.deleteStockAdjustment(id)
            Result.success(Unit)
        }
    }

    // ---- Backup, Restore, Exports & Sample Data ----
    fun triggerJsonBackupExport() {
        viewModelScope.launch(Dispatchers.IO) {
            _isSaving.value = true
            try {
                val json = repository.buildBackupJson()
                val fileName = "VyaparKhata_Backup_${IndianFormatters.todayIso()}.json"
                _events.emit(UiEvent.RequestJsonBackupExport(fileName, json))
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage("Backup failed: ${e.message}", isError = true))
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun restoreBackupFromJson(json: String) {
        runSaveAction("Backup restored cleanly! All ledgers recalculated.") {
            repository.restoreFromBackupJson(json)
        }
    }

    fun triggerCsvExport(spec: ExportReportSpec) {
        viewModelScope.launch(Dispatchers.Default) {
            val csv = com.example.domain.BackupAndExportManager.generateCsv(spec)
            val fileName = "${spec.filePrefix}_${IndianFormatters.todayIso()}.csv"
            _events.emit(UiEvent.RequestCsvExport(fileName, csv))
        }
    }

    fun triggerPdfExport(spec: ExportReportSpec) {
        viewModelScope.launch(Dispatchers.Default) {
            val fileName = "${spec.filePrefix}_${IndianFormatters.todayIso()}.pdf"
            _events.emit(UiEvent.RequestPdfExport(fileName, spec))
        }
    }

    fun removeSampleDataOnly() {
        runSaveAction("Sample records removed. Real business entries preserved.") {
            repository.removeSampleDataOnly()
            Result.success(Unit)
        }
    }

    fun reseedSampleData() {
        runSaveAction("Sample data restored for testing") {
            repository.reseedSampleData()
            Result.success(Unit)
        }
    }

    fun factoryResetAllData() {
        runSaveAction("All business data cleared") {
            repository.factoryResetAllData()
            Result.success(Unit)
        }
    }

    fun notifyMessage(message: String, isError: Boolean = false) {
        viewModelScope.launch {
            _events.emit(UiEvent.ShowMessage(message, isError))
        }
    }

    class Factory(private val repository: AccountingRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AccountingViewModel(repository) as T
        }
    }
}
