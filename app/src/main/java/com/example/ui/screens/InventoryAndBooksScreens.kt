package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.AccountTypes
import com.example.data.db.AdjustmentDirection
import com.example.data.db.AdjustmentTypes
import com.example.data.db.CashFlowTypes
import com.example.data.db.StockAdjustmentEntity
import com.example.domain.AccountingSnapshot
import com.example.domain.BackupAndExportManager
import com.example.domain.CashBankBookReport
import com.example.domain.ExportReportSpec
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.DividerLine
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ExportActionButtons
import com.example.ui.components.KeyValueLine
import com.example.ui.components.LedgerCard
import com.example.ui.components.RowActionIcons
import com.example.ui.components.SampleTagBadge
import com.example.ui.components.SearchBarField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalAccountingColors
import com.example.ui.theme.MonoNumberStyle
import com.example.util.IndianFormatters

// ==================== MODULE 18: STOCK REGISTER ====================
@Composable
fun StockRegisterScreen(
    snapshot: AccountingSnapshot,
    onExportCsv: (ExportReportSpec) -> Unit,
    onExportPdf: (ExportReportSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAccountingColors.current
    var search by remember { mutableStateOf("") }
    var lowStockOnly by remember { mutableStateOf(false) }

    val filtered = remember(snapshot.stockRegister, search, lowStockOnly) {
        val q = search.trim()
        snapshot.stockRegister.filter { r ->
            val matchLow = !lowStockOnly || r.isLowStock
            val matchQ = q.isBlank() || r.item.name.contains(q, true) || r.item.itemCode.contains(q, true) || r.item.category.contains(q, true)
            matchLow && matchQ
        }
    }
    val totalValue = remember(filtered) { filtered.sumOf { it.stockValue } }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("stock_register_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "Stock Register",
                subtitle = "Opening + Purchases + Sales Ret + Adj In - Sales - Pur Ret - Adj Out (Weighted Avg)",
                trailing = {
                    ExportActionButtons(
                        onExportCsv = { onExportCsv(BackupAndExportManager.stockRegisterReport(snapshot)) },
                        onExportPdf = { onExportPdf(BackupAndExportManager.stockRegisterReport(snapshot)) }
                    )
                }
            )
        }
        item {
            LedgerCard(contentPadding = PaddingValues(12.dp)) {
                KeyValueLine("Total Closing Stock Valuation", IndianFormatters.formatInr(totalValue), MaterialTheme.colorScheme.primary, bold = true)
            }
        }
        item {
            SearchBarField(search, { search = it }, "Search item code, name, category…")
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !lowStockOnly, onClick = { lowStockOnly = false }, label = { Text("All Items (${snapshot.stockRegister.size})") })
                FilterChip(
                    selected = lowStockOnly,
                    onClick = { lowStockOnly = true },
                    label = { Text("Low Stock (${snapshot.stockRegister.count { it.isLowStock }})") }
                )
            }
        }

        if (filtered.isEmpty()) {
            item { EmptyStatePanel(Icons.Filled.Inventory2, "No items in register", "Add items in Item Master to track real-time inventory.") }
        } else {
            items(filtered, key = { it.item.id }) { row ->
                LedgerCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(row.item.name, style = MaterialTheme.typography.titleMedium)
                                if (row.item.isSample) SampleTagBadge()
                            }
                            Text("${row.item.itemCode} • ${row.item.category} • Unit: ${row.item.unit}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(
                            text = "${IndianFormatters.formatQty(row.closingStock)} ${row.item.unit}",
                            textColor = if (row.closingStock < 0) ext.loss else if (row.isLowStock) ext.warning else ext.profit,
                            bgColor = if (row.closingStock < 0) ext.lossContainer else if (row.isLowStock) ext.warningContainer else ext.profitContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    KeyValueLine("Opening / Purchases", "${IndianFormatters.formatQty(row.openingStock)} / +${IndianFormatters.formatQty(row.purchaseQty)}")
                    KeyValueLine("Sales / Net Returns", "-${IndianFormatters.formatQty(row.salesQty)} / ${if (row.netReturnQty >= 0) "+" else ""}${IndianFormatters.formatQty(row.netReturnQty)}")
                    KeyValueLine("Stock Adjustments (In / Out)", "+${IndianFormatters.formatQty(row.stockInAdj)} / -${IndianFormatters.formatQty(row.stockOutAdj)}")
                    DividerLine()
                    KeyValueLine("Weighted Avg Cost", "${IndianFormatters.formatInr(row.weightedAvgCost)} / ${row.item.unit}")
                    KeyValueLine("Closing Stock Value", IndianFormatters.formatInr(row.stockValue), MaterialTheme.colorScheme.primary, bold = true)
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

// ==================== MODULE 19: STOCK ADJUSTMENT ====================
@Composable
fun StockAdjustmentScreen(
    snapshot: AccountingSnapshot,
    onSaveAdjustment: (
        existingId: Long,
        existingCode: String,
        dateIso: String,
        itemId: Long,
        adjustmentType: String,
        direction: String,
        quantity: Double,
        unitCost: Double,
        reason: String
    ) -> Unit,
    onDeleteAdjustment: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAccountingColors.current
    var editing by remember { mutableStateOf<StockAdjustmentEntity?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<StockAdjustmentEntity?>(null) }
    val itemById = remember(snapshot.items) { snapshot.items.associateBy { it.id } }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("stock_adjustment_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "Stock Adjustment (${snapshot.stockAdjustments.size})",
                subtitle = "Stock In, Stock Out, Damaged, Expired, Wastage & Physical Stock Correction",
                trailing = {
                    Button(
                        onClick = { editing = null; showForm = true },
                        enabled = snapshot.items.isNotEmpty(),
                        modifier = Modifier.testTag("add_adjustment_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add adjustment")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Adjust Stock")
                    }
                }
            )
        }
        if (snapshot.stockAdjustments.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.Tune,
                    title = "No stock adjustments recorded",
                    subtitle = "Record physical verification corrections, damaged goods, or wastage with mandatory reason & date."
                )
            }
        } else {
            items(snapshot.stockAdjustments, key = { it.id }) { adj ->
                val item = itemById[adj.itemId]
                val isIn = adj.direction == AdjustmentDirection.IN
                LedgerCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(adj.adjustmentCode, style = MaterialTheme.typography.titleMedium)
                                StatusPill(IndianFormatters.isoToDisplay(adj.dateIso), MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.surfaceVariant)
                                StatusPill(
                                    text = "${if (isIn) "+" else "-"}${IndianFormatters.formatQty(adj.quantity)} ${item?.unit ?: ""}",
                                    textColor = if (isIn) ext.profit else ext.loss,
                                    bgColor = if (isIn) ext.profitContainer else ext.lossContainer
                                )
                            }
                            Text(item?.name ?: "Item #${adj.itemId}", style = MaterialTheme.typography.titleSmall)
                            Text("Type: ${adj.adjustmentType.replace("_", " ")} • Reason: ${adj.reason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        RowActionIcons(
                            onEdit = { editing = adj; showForm = true },
                            onDelete = { deleteTarget = adj }
                        )
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showForm && snapshot.items.isNotEmpty()) {
        var dateDisplay by remember(editing) { mutableStateOf(IndianFormatters.isoToDisplay(editing?.dateIso ?: IndianFormatters.todayIso())) }
        var selectedItem by remember(editing) { mutableStateOf(snapshot.items.firstOrNull { it.id == editing?.itemId } ?: snapshot.items.first()) }
        var adjType by remember(editing) { mutableStateOf(editing?.adjustmentType ?: AdjustmentTypes.STOCK_OUT) }
        var direction by remember(editing) { mutableStateOf(editing?.direction ?: AdjustmentDirection.OUT) }
        var qtyText by remember(editing) { mutableStateOf(editing?.quantity?.toString() ?: "") }
        var unitCostText by remember(editing) { mutableStateOf((editing?.unitCost ?: selectedItem.purchasePrice).toString()) }
        var reason by remember(editing) { mutableStateOf(editing?.reason ?: "") }
        var dateErr by remember { mutableStateOf<String?>(null) }

        val typeOptions = listOf(
            AdjustmentTypes.STOCK_IN to "Stock In",
            AdjustmentTypes.STOCK_OUT to "Stock Out",
            AdjustmentTypes.DAMAGED to "Damaged Stock",
            AdjustmentTypes.EXPIRED to "Expired Stock",
            AdjustmentTypes.WASTAGE to "Wastage",
            AdjustmentTypes.PHYSICAL_CORRECTION to "Physical Stock Correction"
        )

        AlertDialog(
            onDismissRequest = { showForm = false },
            title = { Text(if (editing == null) "Record Stock Adjustment" else "Edit ${editing!!.adjustmentCode}") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dateDisplay,
                        onValueChange = { dateDisplay = it; dateErr = null },
                        label = { Text("Date (DD-MM-YYYY) *") },
                        isError = dateErr != null,
                        supportingText = dateErr?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownSelectorField(
                        label = "Item *",
                        selectedText = "${selectedItem.itemCode} - ${selectedItem.name}",
                        options = snapshot.items,
                        optionLabel = { "${it.itemCode} • ${it.name}" },
                        onSelect = {
                            selectedItem = it
                            unitCostText = it.purchasePrice.toString()
                        }
                    )
                    DropdownSelectorField(
                        label = "Adjustment Type",
                        selectedText = typeOptions.firstOrNull { it.first == adjType }?.second ?: adjType,
                        options = typeOptions,
                        optionLabel = { it.second },
                        onSelect = { (code, _) ->
                            adjType = code
                            direction = if (code == AdjustmentTypes.STOCK_IN) AdjustmentDirection.IN else AdjustmentDirection.OUT
                        }
                    )
                    if (adjType == AdjustmentTypes.PHYSICAL_CORRECTION) {
                        DropdownSelectorField(
                            label = "Correction Direction",
                            selectedText = if (direction == AdjustmentDirection.IN) "Increase Stock (IN)" else "Decrease Stock (OUT)",
                            options = listOf(AdjustmentDirection.IN, AdjustmentDirection.OUT),
                            optionLabel = { if (it == AdjustmentDirection.IN) "Increase Stock (IN)" else "Decrease Stock (OUT)" },
                            onSelect = { direction = it }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = qtyText,
                            onValueChange = { qtyText = it },
                            label = { Text("Qty (${selectedItem.unit}) *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = unitCostText,
                            onValueChange = { unitCostText = it },
                            label = { Text("Unit Cost ₹") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason (Required) *") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val iso = IndianFormatters.displayToIso(dateDisplay)
                        val q = qtyText.toDoubleOrNull() ?: 0.0
                        if (iso == null) {
                            dateErr = "Invalid DD-MM-YYYY date"
                            return@Button
                        }
                        if (q > 0 && reason.isNotBlank()) {
                            onSaveAdjustment(
                                editing?.id ?: 0L,
                                editing?.adjustmentCode ?: "",
                                iso,
                                selectedItem.id,
                                adjType,
                                direction,
                                q,
                                unitCostText.toDoubleOrNull() ?: selectedItem.purchasePrice,
                                reason
                            )
                            showForm = false
                        }
                    },
                    enabled = (qtyText.toDoubleOrNull() ?: 0.0) > 0.0 && reason.isNotBlank()
                ) { Text("Save Adjustment") }
            },
            dismissButton = { TextButton(onClick = { showForm = false }) { Text("Cancel") } }
        )
    }

    deleteTarget?.let { adj ->
        ConfirmActionDialog(
            title = "Delete ${adj.adjustmentCode}?",
            message = "Delete this stock adjustment and recalculate weighted-average inventory?",
            onConfirm = {
                onDeleteAdjustment(adj.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

// ==================== MODULES 20 & 21: CASH BOOK & BANK BOOK ====================
@Composable
fun CashBankBookScreen(
    isCash: Boolean,
    snapshot: AccountingSnapshot,
    onRecordTransfer: (dateIso: String, cashToBank: Boolean, amount: Double, refNo: String, remarks: String) -> Unit,
    onExportCsv: (ExportReportSpec) -> Unit,
    onExportPdf: (ExportReportSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAccountingColors.current
    val book: CashBankBookReport = if (isCash) snapshot.cashBook else snapshot.bankBook
    var showTransferDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag(if (isCash) "cash_book_screen" else "bank_book_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = book.accountName,
                subtitle = "Credit sales/purchases excluded • Cash↔Bank transfers do not affect Profit & Loss",
                trailing = {
                    ExportActionButtons(
                        onExportCsv = { onExportCsv(BackupAndExportManager.cashBankBookReport(book, snapshot.activeFinancialYear)) },
                        onExportPdf = { onExportPdf(BackupAndExportManager.cashBankBookReport(book, snapshot.activeFinancialYear)) }
                    )
                }
            )
        }
        item {
            LedgerCard {
                KeyValueLine("Opening Balance", IndianFormatters.formatInr(book.openingBalance))
                KeyValueLine("Total Receipts / Inflows", IndianFormatters.formatInr(book.totalReceipts), ext.profit)
                KeyValueLine("Total Payments / Outflows", IndianFormatters.formatInr(book.totalPayments), ext.loss)
                KeyValueLine("Net Cash↔Bank Transfers", IndianFormatters.formatInr(book.netTransfers), MaterialTheme.colorScheme.secondary)
                DividerLine()
                KeyValueLine("Closing Balance", IndianFormatters.formatInr(book.closingBalance), MaterialTheme.colorScheme.primary, bold = true)
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showTransferDialog = true },
                    modifier = Modifier.fillMaxWidth().testTag("contra_transfer_button")
                ) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = "Contra transfer")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Record Cash ↔ Bank Contra Transfer")
                }
            }
        }

        if (book.entries.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = if (isCash) Icons.Filled.AccountBalanceWallet else Icons.Filled.AccountBalance,
                    title = "No ${book.accountName.lowercase()} entries",
                    subtitle = "Cash/Bank receipts, payments, paid invoices, expenses, and transfers appear here automatically."
                )
            }
        } else {
            items(book.entries.reversed()) { entry ->
                LedgerCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(entry.voucherNumber, style = MaterialTheme.typography.titleSmall)
                            StatusPill(
                                entry.entryType,
                                if (entry.isTransfer) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                if (entry.isTransfer) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer
                            )
                            if (entry.isSample) SampleTagBadge()
                        }
                        Text(IndianFormatters.isoToDisplay(entry.dateIso), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(entry.particulars, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("In: ${if (entry.inflow > 0) IndianFormatters.formatInr(entry.inflow) else "—"}", style = MonoNumberStyle, color = ext.profit)
                        Text("Out: ${if (entry.outflow > 0) IndianFormatters.formatInr(entry.outflow) else "—"}", style = MonoNumberStyle, color = ext.loss)
                        Text("Bal: ${IndianFormatters.formatInr(entry.runningBalance)}", style = MonoNumberStyle)
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showTransferDialog) {
        var dateDisplay by remember { mutableStateOf(IndianFormatters.isoToDisplay(IndianFormatters.todayIso())) }
        var cashToBank by remember { mutableStateOf(isCash) }
        var amountText by remember { mutableStateOf("") }
        var refNo by remember { mutableStateOf("") }
        var remarks by remember { mutableStateOf("") }
        var dateErr by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showTransferDialog = false },
            title = { Text("Cash ↔ Bank Contra Transfer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Transfers adjust Cash & Bank books symmetrically with zero impact on Profit & Loss.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = dateDisplay,
                        onValueChange = { dateDisplay = it; dateErr = null },
                        label = { Text("Date (DD-MM-YYYY) *") },
                        isError = dateErr != null,
                        supportingText = dateErr?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownSelectorField(
                        label = "Transfer Direction",
                        selectedText = if (cashToBank) "Deposit Cash → Bank" else "Withdraw Bank → Cash",
                        options = listOf(true, false),
                        optionLabel = { if (it) "Deposit Cash → Bank" else "Withdraw Bank → Cash" },
                        onSelect = { cashToBank = it }
                    )
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Transfer Amount ₹ *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(value = refNo, onValueChange = { refNo = it }, label = { Text("Slip / UTR Reference") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = remarks, onValueChange = { remarks = it }, label = { Text("Remarks") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val iso = IndianFormatters.displayToIso(dateDisplay)
                        val amt = amountText.toDoubleOrNull() ?: 0.0
                        if (iso == null) {
                            dateErr = "Invalid DD-MM-YYYY date"
                            return@Button
                        }
                        if (amt > 0.0) {
                            onRecordTransfer(iso, cashToBank, amt, refNo, remarks)
                            showTransferDialog = false
                        }
                    },
                    enabled = (amountText.toDoubleOrNull() ?: 0.0) > 0.0
                ) { Text("Record Transfer") }
            },
            dismissButton = { TextButton(onClick = { showTransferDialog = false }) { Text("Cancel") } }
        )
    }
}

// ==================== MODULE 22: OUTSTANDING REPORT ====================
@Composable
fun OutstandingReportScreen(
    snapshot: AccountingSnapshot,
    onExportCsv: (ExportReportSpec) -> Unit,
    onExportPdf: (ExportReportSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAccountingColors.current
    var showCustomers by remember { mutableStateOf(true) }
    val rows = if (showCustomers) snapshot.customerOutstandings else snapshot.supplierOutstandings
    val reportTitle = if (showCustomers) "Customer Outstanding" else "Supplier Outstanding"

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("outstanding_report_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "Outstanding Report",
                subtitle = "Invoice-level receivables & payables with overdue aging",
                trailing = {
                    ExportActionButtons(
                        onExportCsv = { onExportCsv(BackupAndExportManager.outstandingReport(reportTitle, rows, snapshot.activeFinancialYear)) },
                        onExportPdf = { onExportPdf(BackupAndExportManager.outstandingReport(reportTitle, rows, snapshot.activeFinancialYear)) }
                    )
                }
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = showCustomers,
                    onClick = { showCustomers = true },
                    label = { Text("Customer Receivables (${snapshot.customerOutstandings.size})") }
                )
                FilterChip(
                    selected = !showCustomers,
                    onClick = { showCustomers = false },
                    label = { Text("Supplier Payables (${snapshot.supplierOutstandings.size})") }
                )
            }
        }
        item {
            LedgerCard(contentPadding = PaddingValues(12.dp)) {
                KeyValueLine(
                    label = "Total $reportTitle",
                    value = IndianFormatters.formatInr(rows.sumOf { it.balanceAmount }),
                    valueColor = if (showCustomers) ext.warning else ext.loss,
                    bold = true
                )
            }
        }
        if (rows.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.PendingActions,
                    title = "All settled!",
                    subtitle = "No unpaid invoices in $reportTitle."
                )
            }
        } else {
            items(rows, key = { it.voucherId }) { row ->
                LedgerCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(row.partyName, style = MaterialTheme.typography.titleMedium)
                            Text("${row.voucherNumber} • ${IndianFormatters.isoToDisplay(row.dateIso)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(
                            text = "${row.dueDays} days${if (row.isOverdue) " OVERDUE" else ""}",
                            textColor = if (row.isOverdue) ext.loss else ext.warning,
                            bgColor = if (row.isOverdue) ext.lossContainer else ext.warningContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    KeyValueLine("Bill Amount / Settled", "${IndianFormatters.formatInr(row.invoiceAmount)} / ${IndianFormatters.formatInr(row.settledAmount)}")
                    KeyValueLine("Balance Due", IndianFormatters.formatInr(row.balanceAmount), if (row.isOverdue) ext.loss else ext.warning, bold = true)
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

// ==================== MODULE 23: GST SUMMARY ====================
@Composable
fun GstSummaryScreen(
    snapshot: AccountingSnapshot,
    onExportCsv: (ExportReportSpec) -> Unit,
    onExportPdf: (ExportReportSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAccountingColors.current
    val gst = snapshot.gstSummary
    var monthWiseView by remember { mutableStateOf(true) }
    val periods = if (monthWiseView) gst.monthWise.reversed() else gst.dateWise.reversed()

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("gst_summary_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "GST Summary",
                subtitle = "Intra-state CGST/SGST & Inter-state IGST calculated from Company & Party states",
                trailing = {
                    ExportActionButtons(
                        onExportCsv = { onExportCsv(BackupAndExportManager.gstSummaryReport(snapshot)) },
                        onExportPdf = { onExportPdf(BackupAndExportManager.gstSummaryReport(snapshot)) }
                    )
                }
            )
        }
        item {
            LedgerCard {
                Text("Output GST (Sales)", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                KeyValueLine("Taxable Sales", IndianFormatters.formatInr(gst.totalTaxableSales))
                KeyValueLine("Output CGST / SGST", "${IndianFormatters.formatInr(gst.outputCgst)} / ${IndianFormatters.formatInr(gst.outputSgst)}")
                KeyValueLine("Output IGST", IndianFormatters.formatInr(gst.outputIgst))
                KeyValueLine("Less: Sales Return GST Reversal", "-${IndianFormatters.formatInr(gst.salesReturnGst)}", ext.profit)
                DividerLine()
                Spacer(modifier = Modifier.height(4.dp))
                Text("Input Tax Credit (Purchases & Expenses)", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                KeyValueLine("Taxable Purchases + GST Exp", IndianFormatters.formatInr(gst.totalPurchaseTaxable))
                KeyValueLine("Input CGST / SGST", "${IndianFormatters.formatInr(gst.inputCgst)} / ${IndianFormatters.formatInr(gst.inputSgst)}")
                KeyValueLine("Input IGST", IndianFormatters.formatInr(gst.inputIgst))
                KeyValueLine("Less: Purchase Return GST Reversal", "-${IndianFormatters.formatInr(gst.purchaseReturnGst)}", ext.warning)
                DividerLine()
                KeyValueLine(
                    label = if (gst.netGstPayable >= 0) "Net GST Payable" else "Net Input Tax Credit (ITC)",
                    value = IndianFormatters.formatInr(kotlin.math.abs(gst.netGstPayable)),
                    valueColor = if (gst.netGstPayable >= 0) ext.loss else ext.profit,
                    bold = true
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.gst_disclaimer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = monthWiseView, onClick = { monthWiseView = true }, label = { Text("Month-wise (${gst.monthWise.size})") })
                FilterChip(selected = !monthWiseView, onClick = { monthWiseView = false }, label = { Text("Date-wise (${gst.dateWise.size})") })
            }
        }
        items(periods, key = { it.periodKey }) { row ->
            LedgerCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(row.periodLabel, style = MaterialTheme.typography.titleMedium)
                    StatusPill(
                        text = (if (row.netGstPayable >= 0) "Pay " else "ITC ") + IndianFormatters.formatInr(kotlin.math.abs(row.netGstPayable)),
                        textColor = if (row.netGstPayable >= 0) ext.loss else ext.profit,
                        bgColor = if (row.netGstPayable >= 0) ext.lossContainer else ext.profitContainer
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                KeyValueLine("Taxable Sales / Net Output GST", "${IndianFormatters.formatInr(row.taxableSales)} / ${IndianFormatters.formatInr(row.netOutputGst)}")
                KeyValueLine("Taxable Purchases / Net Input GST", "${IndianFormatters.formatInr(row.purchaseTaxable)} / ${IndianFormatters.formatInr(row.netInputGst)}")
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}
