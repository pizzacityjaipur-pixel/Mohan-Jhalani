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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.db.BalanceTypes
import com.example.data.db.CompanyProfileEntity
import com.example.data.db.ItemEntity
import com.example.data.db.PartyEntity
import com.example.data.db.PartyTypes
import com.example.domain.AccountingSnapshot
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.DividerLine
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LedgerCard
import com.example.ui.components.RowActionIcons
import com.example.ui.components.SampleTagBadge
import com.example.ui.components.SearchBarField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalAccountingColors
import com.example.ui.theme.MonoNumberStyle
import com.example.util.IndianFormatters
import kotlin.math.abs

// ==================== MODULE 2: COMPANY MASTER ====================
@Composable
fun CompanyMasterScreen(
    snapshot: AccountingSnapshot,
    onSaveCompany: (CompanyProfileEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val company = snapshot.company
    var companyName by remember(company) { mutableStateOf(company.companyName) }
    var businessName by remember(company) { mutableStateOf(company.businessName) }
    var address by remember(company) { mutableStateOf(company.address) }
    var mobile by remember(company) { mutableStateOf(company.mobile) }
    var gstin by remember(company) { mutableStateOf(company.gstin) }
    var fssai by remember(company) { mutableStateOf(company.fssaiNumber) }
    var state by remember(company) { mutableStateOf(company.state) }
    var stateCode by remember(company) { mutableStateOf(company.stateCode) }
    var fy by remember(company) { mutableStateOf(company.activeFinancialYear) }
    var openingCash by remember(company) { mutableStateOf(company.openingCashBalance.toString()) }
    var openingBank by remember(company) { mutableStateOf(company.openingBankBalance.toString()) }

    val fyOptions = remember(snapshot.settings.financialYearsCsv) {
        snapshot.settings.financialYearsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
            .ifEmpty { listOf("2024-25", "2025-26", "2026-27") }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("company_master_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Company Master",
                subtitle = "Used for GST intra-state/inter-state rules, PDF report headers, and opening cash/bank balances"
            )
        }
        item {
            LedgerCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = companyName,
                        onValueChange = { companyName = it },
                        label = { Text("Company Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("company_name_input")
                    )
                    OutlinedTextField(
                        value = businessName,
                        onValueChange = { businessName = it },
                        label = { Text("Business / Trade Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Registered Address") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = mobile,
                            onValueChange = { mobile = it },
                            label = { Text("Mobile Number") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = gstin,
                            onValueChange = { gstin = it.uppercase() },
                            label = { Text("GSTIN (15-char)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = fssai,
                        onValueChange = { fssai = it },
                        label = { Text("FSSAI Number (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DropdownSelectorField(
                            label = "State",
                            selectedText = state,
                            options = IndianFormatters.INDIAN_STATES,
                            optionLabel = { "${it.code} - ${it.name}" },
                            onSelect = {
                                state = it.name
                                stateCode = it.code
                            },
                            modifier = Modifier.weight(1.4f),
                            testTagName = "company_state_dropdown"
                        )
                        OutlinedTextField(
                            value = stateCode,
                            onValueChange = { stateCode = it },
                            label = { Text("State Code") },
                            singleLine = true,
                            modifier = Modifier.weight(0.6f)
                        )
                    }
                    DropdownSelectorField(
                        label = "Active Financial Year",
                        selectedText = fy,
                        options = fyOptions,
                        optionLabel = { "FY $it" },
                        onSelect = { fy = it },
                        modifier = Modifier.fillMaxWidth(),
                        testTagName = "company_fy_dropdown"
                    )
                    DividerLine()
                    Text("Opening Balances (Excluded from P&L)", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = openingCash,
                            onValueChange = { openingCash = it },
                            label = { Text("Opening Cash (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = openingBank,
                            onValueChange = { openingBank = it },
                            label = { Text("Opening Bank (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = {
                            onSaveCompany(
                                company.copy(
                                    companyName = companyName.trim().ifBlank { "My Business" },
                                    businessName = businessName.trim(),
                                    address = address.trim(),
                                    mobile = mobile.trim(),
                                    gstin = gstin.trim(),
                                    fssaiNumber = fssai.trim(),
                                    state = state,
                                    stateCode = stateCode.trim().ifBlank { IndianFormatters.stateCodeFor(state) },
                                    activeFinancialYear = fy,
                                    openingCashBalance = openingCash.toDoubleOrNull() ?: 0.0,
                                    openingBankBalance = openingBank.toDoubleOrNull() ?: 0.0
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("save_company_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = "Save company")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save Company Profile")
                    }
                }
            }
        }
    }
}

// ==================== MODULE 3: PARTY MASTER ====================
@Composable
fun PartyMasterScreen(
    snapshot: AccountingSnapshot,
    onSaveParty: (PartyEntity) -> Unit,
    onDeleteParty: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAccountingColors.current
    var search by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("ALL") }
    var editingParty by remember { mutableStateOf<PartyEntity?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var partyToDelete by remember { mutableStateOf<PartyEntity?>(null) }

    val filtered = remember(snapshot.parties, search, typeFilter) {
        snapshot.parties.filter { p ->
            val matchType = typeFilter == "ALL" || p.partyType == typeFilter
            val q = search.trim()
            val matchQuery = q.isBlank() ||
                p.name.contains(q, true) ||
                p.partyCode.contains(q, true) ||
                p.mobile.contains(q, true) ||
                p.gstin.contains(q, true)
            matchType && matchQuery
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("party_master_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "Party Master (${snapshot.parties.size})",
                subtitle = "Manage customers & suppliers with duplicate checks and GST state",
                trailing = {
                    Button(
                        onClick = {
                            editingParty = null
                            showForm = true
                        },
                        modifier = Modifier.testTag("add_party_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add party")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Party")
                    }
                }
            )
        }
        item {
            SearchBarField(search, { search = it }, "Search by name, ID, mobile, or GSTIN…")
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL" to "All", PartyTypes.CUSTOMER to "Customers", PartyTypes.SUPPLIER to "Suppliers", PartyTypes.BOTH to "Both").forEach { (key, label) ->
                    FilterChip(
                        selected = typeFilter == key,
                        onClick = { typeFilter = key },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.Group,
                    title = "No matching parties",
                    subtitle = "Add a customer or supplier to start invoicing and ledger tracking.",
                    actionLabel = "Add First Party",
                    onAction = { editingParty = null; showForm = true }
                )
            }
        } else {
            items(filtered, key = { it.id }) { party ->
                val ledgerBal = snapshot.partyLedgers[party.id]?.closingBalanceSigned ?: 0.0
                LedgerCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(party.name, style = MaterialTheme.typography.titleMedium)
                                if (party.isSample) SampleTagBadge()
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(
                                    text = party.partyCode,
                                    textColor = MaterialTheme.colorScheme.primary,
                                    bgColor = MaterialTheme.colorScheme.primaryContainer
                                )
                                StatusPill(
                                    text = party.partyType,
                                    textColor = if (party.partyType == PartyTypes.SUPPLIER) ext.warning else ext.profit,
                                    bgColor = if (party.partyType == PartyTypes.SUPPLIER) ext.warningContainer else ext.profitContainer
                                )
                            }
                            Text(
                                text = "${party.state} • Mob: ${party.mobile.ifBlank { "—" }} • GSTIN: ${party.gstin.ifBlank { "Unregistered" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Ledger Bal: ${IndianFormatters.formatInr(abs(ledgerBal))} ${if (ledgerBal >= 0) "Dr" else "Cr"}  •  Limit: ${IndianFormatters.formatInr(party.creditLimit)}",
                                style = MonoNumberStyle,
                                color = if (ledgerBal > 0) ext.warning else if (ledgerBal < 0) ext.loss else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        RowActionIcons(
                            onEdit = { editingParty = party; showForm = true },
                            onDelete = { partyToDelete = party }
                        )
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showForm) {
        PartyFormDialog(
            initial = editingParty,
            defaultState = snapshot.company.state,
            onDismiss = { showForm = false },
            onSave = { party ->
                onSaveParty(party)
                showForm = false
            }
        )
    }

    partyToDelete?.let { party ->
        ConfirmActionDialog(
            title = "Delete Party?",
            message = "Delete '${party.name}' (${party.partyCode})? Parties with linked invoices or receipts cannot be deleted.",
            onConfirm = {
                onDeleteParty(party.id)
                partyToDelete = null
            },
            onDismiss = { partyToDelete = null }
        )
    }
}

@Composable
private fun PartyFormDialog(
    initial: PartyEntity?,
    defaultState: String,
    onDismiss: () -> Unit,
    onSave: (PartyEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var partyType by remember { mutableStateOf(initial?.partyType ?: PartyTypes.CUSTOMER) }
    var mobile by remember { mutableStateOf(initial?.mobile ?: "") }
    var gstin by remember { mutableStateOf(initial?.gstin ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var state by remember { mutableStateOf(initial?.state ?: defaultState) }
    var openingBal by remember { mutableStateOf((initial?.openingBalance ?: 0.0).toString()) }
    var openingType by remember { mutableStateOf(initial?.openingBalanceType ?: BalanceTypes.DEBIT) }
    var creditLimit by remember { mutableStateOf((initial?.creditLimit ?: 0.0).toString()) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Party" else "Edit ${initial.partyCode}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Party Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("party_name_input")
                )
                DropdownSelectorField(
                    label = "Party Type",
                    selectedText = partyType,
                    options = listOf(PartyTypes.CUSTOMER, PartyTypes.SUPPLIER, PartyTypes.BOTH),
                    optionLabel = { it },
                    onSelect = {
                        partyType = it
                        if (initial == null) {
                            openingType = if (it == PartyTypes.SUPPLIER) BalanceTypes.CREDIT else BalanceTypes.DEBIT
                        }
                    }
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = { Text("Mobile Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = gstin,
                    onValueChange = { gstin = it.uppercase() },
                    label = { Text("GSTIN (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DropdownSelectorField(
                    label = "State (Determines CGST/SGST vs IGST)",
                    selectedText = state,
                    options = IndianFormatters.INDIAN_STATES,
                    optionLabel = { "${it.code} - ${it.name}" },
                    onSelect = { state = it.name }
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Address") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = openingBal,
                        onValueChange = { openingBal = it },
                        label = { Text("Opening Bal (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    DropdownSelectorField(
                        label = "Dr / Cr",
                        selectedText = openingType,
                        options = listOf(BalanceTypes.DEBIT, BalanceTypes.CREDIT),
                        optionLabel = { it },
                        onSelect = { openingType = it },
                        modifier = Modifier.weight(0.9f)
                    )
                }
                OutlinedTextField(
                    value = creditLimit,
                    onValueChange = { creditLimit = it },
                    label = { Text("Credit Limit (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        PartyEntity(
                            id = initial?.id ?: 0L,
                            partyCode = initial?.partyCode ?: "",
                            name = name.trim(),
                            partyType = partyType,
                            mobile = mobile.trim(),
                            gstin = gstin.trim(),
                            address = address.trim(),
                            state = state,
                            openingBalance = openingBal.toDoubleOrNull() ?: 0.0,
                            openingBalanceType = openingType,
                            creditLimit = creditLimit.toDoubleOrNull() ?: 0.0,
                            notes = notes.trim(),
                            isSample = false
                        )
                    )
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_party_dialog_btn")
            ) {
                Text("Save Party")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

// ==================== MODULE 4: ITEM MASTER ====================
@Composable
fun ItemMasterScreen(
    snapshot: AccountingSnapshot,
    onSaveItem: (ItemEntity) -> Unit,
    onDeleteItem: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAccountingColors.current
    var search by remember { mutableStateOf("") }
    var editingItem by remember { mutableStateOf<ItemEntity?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var itemToDelete by remember { mutableStateOf<ItemEntity?>(null) }

    val stockByItemId = remember(snapshot.stockRegister) {
        snapshot.stockRegister.associateBy { it.item.id }
    }
    val units = remember(snapshot.settings.unitsCsv) {
        snapshot.settings.unitsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
            .ifEmpty { listOf("PCS", "KG", "BOX", "PACKET", "LTR") }
    }
    val filtered = remember(snapshot.items, search) {
        val q = search.trim()
        snapshot.items.filter {
            q.isBlank() || it.name.contains(q, true) || it.itemCode.contains(q, true) ||
                it.category.contains(q, true) || it.hsnCode.contains(q, true)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("item_master_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "Item Master (${snapshot.items.size})",
                subtitle = "Decimal quantities, HSN, GST slabs, opening stock & low-stock alerts",
                trailing = {
                    Button(
                        onClick = { editingItem = null; showForm = true },
                        modifier = Modifier.testTag("add_item_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add item")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Item")
                    }
                }
            )
        }
        item {
            SearchBarField(search, { search = it }, "Search item name, code, HSN, category…")
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.Inventory2,
                    title = "No items found",
                    subtitle = "Create inventory items with HSN codes, GST rates, and opening stock.",
                    actionLabel = "Add First Item",
                    onAction = { editingItem = null; showForm = true }
                )
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                val stockRow = stockByItemId[item.id]
                val closing = stockRow?.closingStock ?: item.openingStock
                val isLow = stockRow?.isLowStock ?: false
                LedgerCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(item.name, style = MaterialTheme.typography.titleMedium)
                                if (item.isSample) SampleTagBadge()
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(item.itemCode, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
                                StatusPill("GST ${IndianFormatters.formatQty(item.gstRate)}%", MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.secondaryContainer)
                                if (!item.isActive) {
                                    StatusPill("INACTIVE", ext.loss, ext.lossContainer)
                                } else if (isLow) {
                                    StatusPill("LOW STOCK", ext.warning, ext.warningContainer)
                                }
                            }
                            Text(
                                "${item.category} • HSN: ${item.hsnCode.ifBlank { "—" }} • Unit: ${item.unit}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Buy: ${IndianFormatters.formatInr(item.purchasePrice)}  |  Sell: ${IndianFormatters.formatInr(item.sellingPrice)}  |  Stock: ${IndianFormatters.formatQty(closing)} ${item.unit}",
                                style = MonoNumberStyle,
                                color = if (isLow) ext.warning else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        RowActionIcons(
                            onEdit = { editingItem = item; showForm = true },
                            onDelete = { itemToDelete = item }
                        )
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showForm) {
        ItemFormDialog(
            initial = editingItem,
            units = units,
            defaultGst = snapshot.settings.defaultGstRate,
            onDismiss = { showForm = false },
            onSave = {
                onSaveItem(it)
                showForm = false
            }
        )
    }

    itemToDelete?.let { item ->
        ConfirmActionDialog(
            title = "Delete Item?",
            message = "Delete '${item.name}' (${item.itemCode})? Items used in invoices or adjustments cannot be deleted (mark Inactive instead).",
            onConfirm = {
                onDeleteItem(item.id)
                itemToDelete = null
            },
            onDismiss = { itemToDelete = null }
        )
    }
}

@Composable
private fun ItemFormDialog(
    initial: ItemEntity?,
    units: List<String>,
    defaultGst: Double,
    onDismiss: () -> Unit,
    onSave: (ItemEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "General") }
    var unit by remember { mutableStateOf(initial?.unit ?: units.first()) }
    var hsn by remember { mutableStateOf(initial?.hsnCode ?: "") }
    var gstRate by remember { mutableStateOf((initial?.gstRate ?: defaultGst).toString()) }
    var openingStock by remember { mutableStateOf((initial?.openingStock ?: 0.0).toString()) }
    var purchasePrice by remember { mutableStateOf((initial?.purchasePrice ?: 0.0).toString()) }
    var openingValue by remember { mutableStateOf((initial?.openingStockValue ?: 0.0).toString()) }
    var sellingPrice by remember { mutableStateOf((initial?.sellingPrice ?: 0.0).toString()) }
    var minAlert by remember { mutableStateOf((initial?.minStockAlert ?: 5.0).toString()) }
    var isActive by remember { mutableStateOf(initial?.isActive ?: true) }

    // Auto-calculate opening stock value when user edits opening stock or purchase price on new items
    LaunchedEffect(openingStock, purchasePrice) {
        if (initial == null) {
            val qty = openingStock.toDoubleOrNull() ?: 0.0
            val rate = purchasePrice.toDoubleOrNull() ?: 0.0
            openingValue = IndianFormatters.round2(qty * rate).toString()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Item" else "Edit ${initial.itemCode}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Item Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("item_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Category") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    DropdownSelectorField(
                        label = "Unit",
                        selectedText = unit,
                        options = units,
                        optionLabel = { it },
                        onSelect = { unit = it },
                        modifier = Modifier.weight(0.9f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hsn,
                        onValueChange = { hsn = it },
                        label = { Text("HSN Code") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    DropdownSelectorField(
                        label = "GST %",
                        selectedText = "${gstRate}%",
                        options = listOf(0.0, 5.0, 12.0, 18.0, 28.0),
                        optionLabel = { "${IndianFormatters.formatQty(it)}%" },
                        onSelect = { gstRate = it.toString() },
                        modifier = Modifier.weight(0.9f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = purchasePrice,
                        onValueChange = { purchasePrice = it },
                        label = { Text("Purchase ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sellingPrice,
                        onValueChange = { sellingPrice = it },
                        label = { Text("Selling ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = openingStock,
                        onValueChange = { openingStock = it },
                        label = { Text("Opening Stock") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = openingValue,
                        onValueChange = { openingValue = it },
                        label = { Text("Opening Value ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = minAlert,
                    onValueChange = { minAlert = it },
                    label = { Text("Minimum Stock Alert") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Active Item", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = openingStock.toDoubleOrNull() ?: 0.0
                    val buy = purchasePrice.toDoubleOrNull() ?: 0.0
                    val openVal = openingValue.toDoubleOrNull() ?: IndianFormatters.round2(qty * buy)
                    onSave(
                        ItemEntity(
                            id = initial?.id ?: 0L,
                            itemCode = initial?.itemCode ?: "",
                            name = name.trim(),
                            category = category.trim().ifBlank { "General" },
                            unit = unit,
                            hsnCode = hsn.trim(),
                            gstRate = gstRate.toDoubleOrNull() ?: defaultGst,
                            openingStock = qty,
                            openingStockValue = openVal,
                            purchasePrice = buy,
                            sellingPrice = sellingPrice.toDoubleOrNull() ?: 0.0,
                            minStockAlert = minAlert.toDoubleOrNull() ?: 5.0,
                            isActive = isActive,
                            isSample = false
                        )
                    )
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_item_dialog_btn")
            ) {
                Text("Save Item")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
