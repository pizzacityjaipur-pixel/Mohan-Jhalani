package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.db.AccountTypes
import com.example.data.db.CashFlowTypes
import com.example.data.db.CashFlowVoucherEntity
import com.example.data.db.ExpenseEntity
import com.example.data.db.ExpenseTypes
import com.example.data.db.PartyTypes
import com.example.domain.AccountingSnapshot
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.DateRangeFilterBar
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.EmptyStatePanel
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

// ==================== MODULES 9 & 10: RECEIPT REGISTER & PAYMENT REGISTER ====================
@Composable
fun CashFlowRegisterScreen(
    isReceipt: Boolean,
    snapshot: AccountingSnapshot,
    onSaveCashFlow: (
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
    ) -> Unit,
    onDeleteCashFlow: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAccountingColors.current
    val flowType = if (isReceipt) CashFlowTypes.RECEIPT else CashFlowTypes.PAYMENT
    val title = if (isReceipt) "Receipt Register" else "Payment Register"
    val subtitle = if (isReceipt) {
        "Reduces customer outstanding & increases Cash/Bank balance"
    } else {
        "Reduces supplier outstanding & decreases Cash/Bank balance"
    }

    var search by remember { mutableStateOf("") }
    var fromDisplay by remember { mutableStateOf("") }
    var toDisplay by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<CashFlowVoucherEntity?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<CashFlowVoucherEntity?>(null) }

    val partyById = remember(snapshot.parties) { snapshot.parties.associateBy { it.id } }
    val eligibleParties = remember(snapshot.parties, isReceipt) {
        if (isReceipt) {
            snapshot.parties.filter { it.partyType == PartyTypes.CUSTOMER || it.partyType == PartyTypes.BOTH }
        } else {
            snapshot.parties // Payments can go to suppliers or any party
        }
    }

    val filtered = remember(snapshot.cashFlowVouchers, flowType, search, fromDisplay, toDisplay, partyById) {
        val fromIso = IndianFormatters.displayToIso(fromDisplay)
        val toIso = IndianFormatters.displayToIso(toDisplay)
        val q = search.trim()
        snapshot.cashFlowVouchers
            .filter { it.voucherType == flowType }
            .filter { cf ->
                val partyName = cf.partyId?.let { partyById[it]?.name } ?: ""
                val matchQ = q.isBlank() || cf.voucherNumber.contains(q, true) ||
                    partyName.contains(q, true) || cf.referenceNumber.contains(q, true)
                val matchFrom = fromIso == null || cf.dateIso >= fromIso
                val matchTo = toIso == null || cf.dateIso <= toIso
                matchQ && matchFrom && matchTo
            }
    }

    val total = remember(filtered) { filtered.sumOf { it.amount } }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag(if (isReceipt) "receipt_register_screen" else "payment_register_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "$title (${filtered.size})",
                subtitle = subtitle,
                trailing = {
                    Button(
                        onClick = { editing = null; showForm = true },
                        enabled = eligibleParties.isNotEmpty(),
                        modifier = Modifier.testTag("add_cashflow_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isReceipt) "New Receipt" else "New Payment")
                    }
                }
            )
        }
        item {
            LedgerCard(contentPadding = PaddingValues(12.dp)) {
                KeyValueLine(
                    label = if (isReceipt) "Total Receipts in Period" else "Total Payments in Period",
                    value = IndianFormatters.formatInr(total),
                    valueColor = if (isReceipt) ext.profit else ext.loss,
                    bold = true
                )
            }
        }
        item {
            SearchBarField(search, { search = it }, "Search voucher no, party, or reference…")
            Spacer(modifier = Modifier.height(8.dp))
            DateRangeFilterBar(fromDisplay, { fromDisplay = it }, toDisplay, { toDisplay = it }, { fromDisplay = ""; toDisplay = "" })
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = if (isReceipt) Icons.Filled.Savings else Icons.Filled.Payments,
                    title = "No ${if (isReceipt) "receipts" else "payments"} recorded",
                    subtitle = "Record collections or supplier settlements to reconcile outstandings and cash/bank books."
                )
            }
        } else {
            items(filtered, key = { it.id }) { cf ->
                val partyName = cf.partyId?.let { partyById[it]?.name } ?: "Party"
                LedgerCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(cf.voucherNumber, style = MaterialTheme.typography.titleMedium)
                                StatusPill(IndianFormatters.isoToDisplay(cf.dateIso), MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.surfaceVariant)
                                if (cf.isSample) SampleTagBadge()
                            }
                            Text(partyName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            Text(
                                "${cf.paymentMode} (${cf.cashBankAccount}) • Ref: ${cf.referenceNumber.ifBlank { "—" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (cf.remarks.isNotBlank()) {
                                Text(cf.remarks, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                IndianFormatters.formatInr(cf.amount),
                                style = MonoNumberStyle,
                                color = if (isReceipt) ext.profit else ext.loss
                            )
                        }
                        RowActionIcons(
                            onEdit = { editing = cf; showForm = true },
                            onDelete = { deleteTarget = cf }
                        )
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showForm && eligibleParties.isNotEmpty()) {
        var dateDisplay by remember(editing) {
            mutableStateOf(IndianFormatters.isoToDisplay(editing?.dateIso ?: IndianFormatters.todayIso()))
        }
        var selectedParty by remember(editing) {
            mutableStateOf(eligibleParties.firstOrNull { it.id == editing?.partyId } ?: eligibleParties.first())
        }
        var amountText by remember(editing) { mutableStateOf(editing?.amount?.toString() ?: "") }
        var paymentMode by remember(editing) { mutableStateOf(editing?.paymentMode ?: "Cash") }
        var account by remember(editing) { mutableStateOf(editing?.cashBankAccount ?: AccountTypes.CASH) }
        var refNo by remember(editing) { mutableStateOf(editing?.referenceNumber ?: "") }
        var remarks by remember(editing) { mutableStateOf(editing?.remarks ?: "") }
        var dateErr by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showForm = false },
            title = { Text(if (editing == null) (if (isReceipt) "Record Receipt" else "Record Payment") else "Edit ${editing!!.voucherNumber}") },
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
                        label = if (isReceipt) "Customer *" else "Supplier / Party *",
                        selectedText = selectedParty.name,
                        options = eligibleParties,
                        optionLabel = { "${it.name} (${it.partyCode})" },
                        onSelect = { selectedParty = it }
                    )
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Amount (₹) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("cashflow_amount_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DropdownSelectorField(
                            label = "Payment Mode",
                            selectedText = paymentMode,
                            options = listOf("Cash", "UPI", "Bank", "Cheque"),
                            optionLabel = { it },
                            onSelect = {
                                paymentMode = it
                                account = if (it == "Cash") AccountTypes.CASH else AccountTypes.BANK
                            },
                            modifier = Modifier.weight(1f)
                        )
                        DropdownSelectorField(
                            label = "Account",
                            selectedText = account,
                            options = listOf(AccountTypes.CASH, AccountTypes.BANK),
                            optionLabel = { it },
                            onSelect = { account = it },
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                    OutlinedTextField(
                        value = refNo,
                        onValueChange = { refNo = it },
                        label = { Text("Reference / UTR / Cheque No") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = remarks,
                        onValueChange = { remarks = it },
                        label = { Text("Remarks") },
                        modifier = Modifier.fillMaxWidth()
                    )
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
                            onSaveCashFlow(
                                editing?.id ?: 0L,
                                editing?.voucherNumber ?: "",
                                flowType,
                                iso,
                                selectedParty.id,
                                editing?.referenceVoucherId,
                                amt,
                                paymentMode,
                                account,
                                refNo,
                                remarks
                            )
                            showForm = false
                        }
                    },
                    enabled = (amountText.toDoubleOrNull() ?: 0.0) > 0.0,
                    modifier = Modifier.testTag("save_cashflow_dialog_btn")
                ) {
                    Text("Save")
                }
            },
            dismissButton = { TextButton(onClick = { showForm = false }) { Text("Cancel") } }
        )
    }

    deleteTarget?.let { cf ->
        ConfirmActionDialog(
            title = "Delete ${cf.voucherNumber}?",
            message = "This will remove the ${if (isReceipt) "receipt" else "payment"} and recalculate party outstanding and cash/bank balances.",
            onConfirm = {
                onDeleteCashFlow(cf.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

// ==================== MODULES 11 & 12: FIXED & VARIABLE EXPENSES ====================
@Composable
fun ExpenseRegisterScreen(
    expenseType: String, // FIXED or VARIABLE
    snapshot: AccountingSnapshot,
    onSaveExpense: (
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
    ) -> Unit,
    onDeleteExpense: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAccountingColors.current
    val isFixed = expenseType == ExpenseTypes.FIXED
    val title = if (isFixed) "Fixed Expenses" else "Variable Expenses"
    val subtitle = if (isFixed) {
        "Recurring monthly overheads (Rent, Salary, Internet, Insurance) — prorated daily in Daily P&L without double counting"
    } else {
        "Operating expenses (Transport, Packaging, Repair, Commission, Hamali)"
    }

    val categories = remember(snapshot.settings, isFixed) {
        val csv = if (isFixed) snapshot.settings.fixedExpenseCategoriesCsv else snapshot.settings.variableExpenseCategoriesCsv
        csv.split(",").map { it.trim() }.filter { it.isNotBlank() }.ifEmpty {
            if (isFixed) listOf("Rent", "Salary", "Electricity Minimum Charges", "Internet", "Insurance", "Other")
            else listOf("Transport", "Packaging", "Repair", "Commission", "Loading / Unloading", "Other")
        }
    }

    var search by remember { mutableStateOf("") }
    var fromDisplay by remember { mutableStateOf("") }
    var toDisplay by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<ExpenseEntity?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ExpenseEntity?>(null) }

    val filtered = remember(snapshot.expenses, expenseType, search, fromDisplay, toDisplay) {
        val fromIso = IndianFormatters.displayToIso(fromDisplay)
        val toIso = IndianFormatters.displayToIso(toDisplay)
        val q = search.trim()
        snapshot.expenses
            .filter { it.expenseType == expenseType }
            .filter { e ->
                val matchQ = q.isBlank() || e.expenseCode.contains(q, true) ||
                    e.category.contains(q, true) || e.description.contains(q, true)
                val matchFrom = fromIso == null || e.dateIso >= fromIso
                val matchTo = toIso == null || e.dateIso <= toIso
                matchQ && matchFrom && matchTo
            }
    }

    val totalBase = remember(filtered) { filtered.sumOf { it.baseAmount } }
    val totalGst = remember(filtered) { filtered.sumOf { it.gstAmount } }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("expenses_${expenseType.lowercase()}_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "$title (${filtered.size})",
                subtitle = subtitle,
                trailing = {
                    Button(
                        onClick = { editing = null; showForm = true },
                        modifier = Modifier.testTag("add_expense_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add expense")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Expense")
                    }
                }
            )
        }
        item {
            LedgerCard(contentPadding = PaddingValues(12.dp)) {
                KeyValueLine("Base Expense (P&L Impact)", IndianFormatters.formatInr(totalBase), ext.loss, bold = true)
                KeyValueLine("Input GST on Expenses", IndianFormatters.formatInr(totalGst), MaterialTheme.colorScheme.secondary)
                KeyValueLine("Total Cash/Bank Outflow", IndianFormatters.formatInr(totalBase + totalGst))
            }
        }
        item {
            SearchBarField(search, { search = it }, "Search expense ID, category, or description…")
            Spacer(modifier = Modifier.height(8.dp))
            DateRangeFilterBar(fromDisplay, { fromDisplay = it }, toDisplay, { toDisplay = it }, { fromDisplay = ""; toDisplay = "" })
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.Receipt,
                    title = "No $title recorded",
                    subtitle = "Note: Do not record loan principal repayments or cash-bank transfers as operating expenses."
                )
            }
        } else {
            items(filtered, key = { it.id }) { exp ->
                LedgerCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(exp.expenseCode, style = MaterialTheme.typography.titleMedium)
                                StatusPill(IndianFormatters.isoToDisplay(exp.dateIso), MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.surfaceVariant)
                                if (exp.isSample) SampleTagBadge()
                            }
                            Text("${exp.category} — ${exp.description}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Paid via ${exp.paymentMode} (${exp.paidFrom}) • GST: ${IndianFormatters.formatInr(exp.gstAmount)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                IndianFormatters.formatInr(exp.totalAmount),
                                style = MonoNumberStyle,
                                color = ext.loss
                            )
                        }
                        RowActionIcons(
                            onEdit = { editing = exp; showForm = true },
                            onDelete = { deleteTarget = exp }
                        )
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showForm) {
        var dateDisplay by remember(editing) {
            mutableStateOf(IndianFormatters.isoToDisplay(editing?.dateIso ?: IndianFormatters.todayIso()))
        }
        var category by remember(editing) { mutableStateOf(editing?.category ?: categories.first()) }
        var description by remember(editing) { mutableStateOf(editing?.description ?: "") }
        var baseAmount by remember(editing) { mutableStateOf(editing?.baseAmount?.toString() ?: "") }
        var gstRate by remember(editing) { mutableStateOf((editing?.gstRate ?: 0.0).toString()) }
        var paymentMode by remember(editing) { mutableStateOf(editing?.paymentMode ?: "Cash") }
        var paidFrom by remember(editing) { mutableStateOf(editing?.paidFrom ?: AccountTypes.CASH) }
        var remarks by remember(editing) { mutableStateOf(editing?.remarks ?: "") }
        var dateErr by remember { mutableStateOf<String?>(null) }

        val baseNum = baseAmount.toDoubleOrNull() ?: 0.0
        val gstNum = gstRate.toDoubleOrNull() ?: 0.0
        val gstAmt = IndianFormatters.round2(baseNum * gstNum / 100.0)
        val total = IndianFormatters.round2(baseNum + gstAmt)

        AlertDialog(
            onDismissRequest = { showForm = false },
            title = { Text(if (editing == null) "Add $title" else "Edit ${editing!!.expenseCode}") },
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
                        label = "Expense Category",
                        selectedText = category,
                        options = categories,
                        optionLabel = { it },
                        onSelect = { category = it }
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("expense_desc_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = baseAmount,
                            onValueChange = { baseAmount = it },
                            label = { Text("Amount ₹ *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1.2f).testTag("expense_amount_input")
                        )
                        DropdownSelectorField(
                            label = "GST %",
                            selectedText = "${gstRate}%",
                            options = listOf(0.0, 5.0, 12.0, 18.0, 28.0),
                            optionLabel = { "${IndianFormatters.formatQty(it)}%" },
                            onSelect = { gstRate = it.toString() },
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                    KeyValueLine("Total Outflow (incl. GST)", IndianFormatters.formatInr(total), bold = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DropdownSelectorField(
                            label = "Mode",
                            selectedText = paymentMode,
                            options = listOf("Cash", "UPI", "Bank", "Cheque"),
                            optionLabel = { it },
                            onSelect = {
                                paymentMode = it
                                paidFrom = if (it == "Cash") AccountTypes.CASH else AccountTypes.BANK
                            },
                            modifier = Modifier.weight(1f)
                        )
                        DropdownSelectorField(
                            label = "Paid From",
                            selectedText = paidFrom,
                            options = listOf(AccountTypes.CASH, AccountTypes.BANK),
                            optionLabel = { it },
                            onSelect = { paidFrom = it },
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                    OutlinedTextField(
                        value = remarks,
                        onValueChange = { remarks = it },
                        label = { Text("Remarks") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val iso = IndianFormatters.displayToIso(dateDisplay)
                        if (iso == null) {
                            dateErr = "Use valid DD-MM-YYYY"
                            return@Button
                        }
                        if (baseNum > 0.0) {
                            onSaveExpense(
                                editing?.id ?: 0L,
                                editing?.expenseCode ?: "",
                                expenseType,
                                iso,
                                category,
                                description,
                                baseNum,
                                gstNum,
                                paymentMode,
                                paidFrom,
                                remarks
                            )
                            showForm = false
                        }
                    },
                    enabled = baseNum > 0.0,
                    modifier = Modifier.testTag("save_expense_dialog_btn")
                ) {
                    Text("Save Expense")
                }
            },
            dismissButton = { TextButton(onClick = { showForm = false }) { Text("Cancel") } }
        )
    }

    deleteTarget?.let { exp ->
        ConfirmActionDialog(
            title = "Delete ${exp.expenseCode}?",
            message = "Delete expense '${exp.description}' (${IndianFormatters.formatInr(exp.totalAmount)})? Cash/Bank book and P&L will update automatically.",
            onConfirm = {
                onDeleteExpense(exp.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}
