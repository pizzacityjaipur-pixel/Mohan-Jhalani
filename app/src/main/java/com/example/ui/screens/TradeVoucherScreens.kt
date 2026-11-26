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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.db.ItemEntity
import com.example.data.db.PartyEntity
import com.example.data.db.PartyTypes
import com.example.data.db.VoucherLineEntity
import com.example.data.db.VoucherTypes
import com.example.data.db.VoucherWithLines
import com.example.domain.AccountingEngine
import com.example.domain.AccountingSnapshot
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.DateRangeFilterBar
import com.example.ui.components.DividerLine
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

/**
 * Shared full-featured engine-connected screen for Modules 5, 6, 7, 8:
 * - SALES (Sales Entry)
 * - PURCHASE (Purchase Entry)
 * - SALES_RETURN (Sales Return linked to Original Sales Invoice)
 * - PURCHASE_RETURN (Purchase Return linked to Original Purchase Invoice)
 */
@Composable
fun TradeVoucherScreen(
    voucherType: String,
    snapshot: AccountingSnapshot,
    onSaveVoucher: (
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
    ) -> Unit,
    onDeleteVoucher: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAccountingColors.current
    val isSalesSide = voucherType == VoucherTypes.SALES || voucherType == VoucherTypes.SALES_RETURN
    val isReturn = voucherType == VoucherTypes.SALES_RETURN || voucherType == VoucherTypes.PURCHASE_RETURN

    val screenTitle = when (voucherType) {
        VoucherTypes.SALES -> "Sales Entry"
        VoucherTypes.PURCHASE -> "Purchase Entry"
        VoucherTypes.SALES_RETURN -> "Sales Return"
        else -> "Purchase Return"
    }
    val screenSubtitle = when (voucherType) {
        VoucherTypes.SALES -> "Auto-updates Stock, Customer Ledger, Cash/Bank, GST & P&L"
        VoucherTypes.PURCHASE -> "Auto-updates Stock & Weighted Avg Cost, Supplier Ledger, Cash/Bank & Input GST"
        VoucherTypes.SALES_RETURN -> "Reverses Stock (+), Sales Revenue, Output GST & credits Customer or Refunds"
        else -> "Reverses Stock (-), Purchase Inventory, Input GST & debits Supplier or Refunds"
    }
    val addButtonLabel = when (voucherType) {
        VoucherTypes.SALES -> "New Invoice"
        VoucherTypes.PURCHASE -> "New Purchase"
        VoucherTypes.SALES_RETURN -> "New Sales Return"
        else -> "New Pur. Return"
    }

    var search by remember { mutableStateOf("") }
    var fromDisplay by remember { mutableStateOf("") }
    var toDisplay by remember { mutableStateOf("") }
    var editingVoucher by remember { mutableStateOf<VoucherWithLines?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<VoucherWithLines?>(null) }

    val partyById = remember(snapshot.parties) { snapshot.parties.associateBy { it.id } }
    val eligibleParties = remember(snapshot.parties, isSalesSide) {
        snapshot.parties.filter {
            if (isSalesSide) it.partyType == PartyTypes.CUSTOMER || it.partyType == PartyTypes.BOTH
            else it.partyType == PartyTypes.SUPPLIER || it.partyType == PartyTypes.BOTH
        }
    }
    val referenceVouchers = remember(snapshot.vouchers, voucherType) {
        when (voucherType) {
            VoucherTypes.SALES_RETURN -> snapshot.vouchers.filter { it.voucher.voucherType == VoucherTypes.SALES }
            VoucherTypes.PURCHASE_RETURN -> snapshot.vouchers.filter { it.voucher.voucherType == VoucherTypes.PURCHASE }
            else -> emptyList()
        }
    }

    val filtered = remember(snapshot.vouchers, voucherType, search, fromDisplay, toDisplay, partyById) {
        val fromIso = IndianFormatters.displayToIso(fromDisplay)
        val toIso = IndianFormatters.displayToIso(toDisplay)
        val q = search.trim()
        snapshot.vouchers
            .filter { it.voucher.voucherType == voucherType }
            .filter { vwl ->
                val v = vwl.voucher
                val pName = partyById[v.partyId]?.name ?: ""
                val matchQ = q.isBlank() || v.voucherNumber.contains(q, true) || pName.contains(q, true) ||
                    v.referenceVoucherNumber.contains(q, true)
                val matchFrom = fromIso == null || v.dateIso >= fromIso
                val matchTo = toIso == null || v.dateIso <= toIso
                matchQ && matchFrom && matchTo
            }
    }

    val totalAmount = remember(filtered) { filtered.sumOf { it.voucher.grandTotal } }
    val totalGst = remember(filtered) { filtered.sumOf { it.voucher.cgstTotal + it.voucher.sgstTotal + it.voucher.igstTotal } }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("trade_voucher_${voucherType.lowercase()}"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "$screenTitle (${filtered.size})",
                subtitle = screenSubtitle,
                trailing = {
                    Button(
                        onClick = { editingVoucher = null; showForm = true },
                        enabled = eligibleParties.isNotEmpty() && snapshot.items.isNotEmpty(),
                        modifier = Modifier.testTag("add_voucher_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = addButtonLabel)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(addButtonLabel)
                    }
                }
            )
        }

        item {
            LedgerCard(contentPadding = PaddingValues(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Period Total", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(IndianFormatters.formatInr(totalAmount), style = MonoNumberStyle, color = if (isSalesSide && !isReturn) ext.profit else MaterialTheme.colorScheme.primary)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Total GST", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(IndianFormatters.formatInr(totalGst), style = MonoNumberStyle, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }

        item {
            SearchBarField(search, { search = it }, "Search voucher no or party name…")
            Spacer(modifier = Modifier.height(8.dp))
            DateRangeFilterBar(
                fromDateDisplay = fromDisplay,
                onFromChange = { fromDisplay = it },
                toDateDisplay = toDisplay,
                onToChange = { toDisplay = it },
                onClear = { fromDisplay = ""; toDisplay = "" }
            )
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = if (isSalesSide) Icons.Filled.PointOfSale else Icons.Filled.ShoppingCart,
                    title = "No $screenTitle entries",
                    subtitle = if (eligibleParties.isEmpty() || snapshot.items.isEmpty()) {
                        "Create at least one party and one item in Masters first."
                    } else {
                        "Tap '$addButtonLabel' to record a multi-item GST voucher."
                    }
                )
            }
        } else {
            items(filtered, key = { it.voucher.id }) { vwl ->
                val v = vwl.voucher
                val partyName = partyById[v.partyId]?.name ?: "Unknown Party"
                val taxLabel = if (v.isInterState) {
                    "IGST ${IndianFormatters.formatInr(v.igstTotal)}"
                } else {
                    "CGST ${IndianFormatters.formatInr(v.cgstTotal)} + SGST ${IndianFormatters.formatInr(v.sgstTotal)}"
                }

                LedgerCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(v.voucherNumber, style = MaterialTheme.typography.titleMedium)
                                StatusPill(
                                    text = IndianFormatters.isoToDisplay(v.dateIso),
                                    textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    bgColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                                StatusPill(
                                    text = if (v.taxInclusive) "Incl. Tax" else "Excl. Tax",
                                    textColor = MaterialTheme.colorScheme.primary,
                                    bgColor = MaterialTheme.colorScheme.primaryContainer
                                )
                                if (v.isSample) SampleTagBadge()
                            }
                            Text(partyName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            if (v.referenceVoucherNumber.isNotBlank()) {
                                Text(
                                    "Against: ${v.referenceVoucherNumber}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.warning
                                )
                            }
                            Text(
                                "${vwl.lines.size} item(s): " + vwl.lines.joinToString(", ") {
                                    "${it.itemName} (${IndianFormatters.formatQty(it.quantity)} ${it.unit})"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            DividerLine()
                            KeyValueLine("Taxable Value", IndianFormatters.formatInr(v.taxableTotal))
                            KeyValueLine(if (v.isInterState) "Inter-State GST" else "Intra-State GST", taxLabel)
                            KeyValueLine(
                                "Grand Total",
                                IndianFormatters.formatInr(v.grandTotal),
                                valueColor = if (isReturn) ext.loss else ext.profit,
                                bold = true
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(
                                    text = "${v.paymentMode} • Paid ${IndianFormatters.formatInr(v.paidAmount)}",
                                    textColor = MaterialTheme.colorScheme.secondary,
                                    bgColor = MaterialTheme.colorScheme.secondaryContainer
                                )
                                if (v.balanceAmount > 0.01) {
                                    StatusPill(
                                        text = "Bal ${IndianFormatters.formatInr(v.balanceAmount)}",
                                        textColor = ext.warning,
                                        bgColor = ext.warningContainer
                                    )
                                }
                            }
                        }
                        RowActionIcons(
                            onEdit = { editingVoucher = vwl; showForm = true },
                            onDelete = { deleteTarget = vwl }
                        )
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showForm && eligibleParties.isNotEmpty() && snapshot.items.isNotEmpty()) {
        TradeVoucherFormDialog(
            voucherType = voucherType,
            initial = editingVoucher,
            snapshot = snapshot,
            eligibleParties = eligibleParties,
            referenceVouchers = referenceVouchers,
            onDismiss = { showForm = false },
            onSave = { existingId, existingNo, dateIso, party, lines, paid, mode, refId, refNo, notes, taxInclusive ->
                onSaveVoucher(existingId, existingNo, voucherType, dateIso, party, lines, paid, mode, refId, refNo, notes, taxInclusive)
                showForm = false
            }
        )
    }

    deleteTarget?.let { vwl ->
        ConfirmActionDialog(
            title = "Delete ${vwl.voucher.voucherNumber}?",
            message = "Deleting this voucher will automatically reverse stock quantities, GST, party ledger, cash/bank book, and profit & loss.",
            onConfirm = {
                onDeleteVoucher(vwl.voucher.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

private data class DraftLine(
    val item: ItemEntity,
    val quantityText: String,
    val rateText: String,
    val discountText: String
)

@Composable
private fun TradeVoucherFormDialog(
    voucherType: String,
    initial: VoucherWithLines?,
    snapshot: AccountingSnapshot,
    eligibleParties: List<PartyEntity>,
    referenceVouchers: List<VoucherWithLines>,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long,
        existingNumber: String,
        dateIso: String,
        party: PartyEntity,
        lines: List<VoucherLineEntity>,
        paidAmount: Double,
        paymentMode: String,
        referenceVoucherId: Long?,
        referenceVoucherNumber: String,
        notes: String,
        taxInclusive: Boolean
    ) -> Unit
) {
    val isSalesSide = voucherType == VoucherTypes.SALES || voucherType == VoucherTypes.SALES_RETURN
    val isReturn = voucherType == VoucherTypes.SALES_RETURN || voucherType == VoucherTypes.PURCHASE_RETURN
    val activeItems = remember(snapshot.items) { snapshot.items.filter { it.isActive }.ifEmpty { snapshot.items } }
    val itemById = remember(snapshot.items) { snapshot.items.associateBy { it.id } }

    var dateDisplay by remember {
        mutableStateOf(IndianFormatters.isoToDisplay(initial?.voucher?.dateIso ?: IndianFormatters.todayIso()))
    }
    var selectedParty by remember {
        mutableStateOf(
            eligibleParties.firstOrNull { it.id == initial?.voucher?.partyId } ?: eligibleParties.first()
        )
    }
    var selectedRefVoucher by remember {
        mutableStateOf(referenceVouchers.firstOrNull { it.voucher.id == initial?.voucher?.referenceVoucherId })
    }

    val draftLines = remember {
        mutableStateListOf<DraftLine>().apply {
            if (initial != null && initial.lines.isNotEmpty()) {
                initial.lines.forEach { l ->
                    val item = itemById[l.itemId] ?: activeItems.first()
                    add(DraftLine(item, l.quantity.toString(), l.rate.toString(), l.discountAmount.toString()))
                }
            } else {
                val first = activeItems.first()
                val defRate = if (isSalesSide) first.sellingPrice else first.purchasePrice
                add(DraftLine(first, "1", defRate.toString(), "0"))
            }
        }
    }

    val paymentModes = remember(snapshot.settings.paymentModesCsv, isReturn) {
        if (isReturn) {
            listOf("Credit", "Cash", "Bank", "UPI")
        } else {
            snapshot.settings.paymentModesCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
                .ifEmpty { listOf("Cash", "UPI", "Bank", "Credit") }
        }
    }
    var paymentMode by remember {
        mutableStateOf(initial?.voucher?.paymentMode ?: if (isReturn) "Credit" else paymentModes.first())
    }
    var paidAmountText by remember {
        mutableStateOf(initial?.voucher?.paidAmount?.toString() ?: "")
    }
    var notes by remember { mutableStateOf(initial?.voucher?.notes ?: "") }
    var dateError by remember { mutableStateOf<String?>(null) }
    var taxInclusive by remember {
        mutableStateOf(
            initial?.voucher?.taxInclusive
                ?: if (isSalesSide) snapshot.settings.defaultSalesTaxInclusive else false
        )
    }

    val isInterState = !snapshot.company.state.equals(selectedParty.state, ignoreCase = true)
    val computedLines = draftLines.mapNotNull { dl ->
        val q = dl.quantityText.toDoubleOrNull() ?: 0.0
        val r = dl.rateText.toDoubleOrNull() ?: 0.0
        val d = dl.discountText.toDoubleOrNull() ?: 0.0
        if (q > 0.0) {
            AccountingEngine.buildVoucherLine(
                item = dl.item,
                quantity = q,
                rate = r,
                discountAmount = d,
                gstEnabled = snapshot.settings.gstEnabled,
                isInterState = isInterState,
                taxInclusive = taxInclusive
            )
        } else null
    }
    val taxableTotal = IndianFormatters.round2(computedLines.sumOf { it.taxableAmount })
    val cgstTotal = IndianFormatters.round2(computedLines.sumOf { it.cgstAmount })
    val sgstTotal = IndianFormatters.round2(computedLines.sumOf { it.sgstAmount })
    val igstTotal = IndianFormatters.round2(computedLines.sumOf { it.igstAmount })
    val grandTotal = IndianFormatters.round2(computedLines.sumOf { it.lineTotal })

    val effectivePaid = when {
        paymentMode.equals("Credit", true) -> 0.0
        paidAmountText.isBlank() -> grandTotal
        else -> (paidAmountText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, grandTotal)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) "New ${voucherType.replace("_", " ")}"
                else "Edit ${initial.voucher.voucherNumber}"
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = dateDisplay,
                    onValueChange = { dateDisplay = it; dateError = null },
                    label = { Text("Voucher Date (DD-MM-YYYY) *") },
                    isError = dateError != null,
                    supportingText = dateError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (isReturn && referenceVouchers.isNotEmpty()) {
                    DropdownSelectorField(
                        label = "Original Reference Invoice",
                        selectedText = selectedRefVoucher?.voucher?.voucherNumber ?: "Select Original Voucher (Optional)",
                        options = referenceVouchers,
                        optionLabel = { "${it.voucher.voucherNumber} (${IndianFormatters.isoToDisplay(it.voucher.dateIso)})" },
                        onSelect = { ref ->
                            selectedRefVoucher = ref
                            taxInclusive = ref.voucher.taxInclusive
                            eligibleParties.firstOrNull { it.id == ref.voucher.partyId }?.let { selectedParty = it }
                            if (ref.lines.isNotEmpty()) {
                                draftLines.clear()
                                ref.lines.forEach { l ->
                                    val item = itemById[l.itemId] ?: activeItems.first()
                                    draftLines.add(DraftLine(item, "1", l.rate.toString(), "0"))
                                }
                            }
                        }
                    )
                }

                DropdownSelectorField(
                    label = if (isSalesSide) "Customer *" else "Supplier *",
                    selectedText = "${selectedParty.name} (${selectedParty.state})",
                    options = eligibleParties,
                    optionLabel = { "${it.name} — ${it.state}" },
                    onSelect = { selectedParty = it }
                )

                // Pricing Tax Mode Toggle: Excluding Tax vs Including Tax
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Tax Pricing Mode",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !taxInclusive,
                            onClick = { taxInclusive = false },
                            label = { Text("Excluding Tax") },
                            modifier = Modifier.weight(1f).testTag("tax_mode_excluding")
                        )
                        FilterChip(
                            selected = taxInclusive,
                            onClick = { taxInclusive = true },
                            label = { Text("Including Tax") },
                            modifier = Modifier.weight(1f).testTag("tax_mode_including")
                        )
                    }
                }

                StatusPill(
                    text = (if (isInterState) "Inter-State: IGST" else "Intra-State: CGST + SGST") +
                        if (taxInclusive) " (Extracted from Rate)" else " (Added on Rate)",
                    textColor = MaterialTheme.colorScheme.secondary,
                    bgColor = MaterialTheme.colorScheme.secondaryContainer
                )

                DividerLine()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Line Items (${draftLines.size})", style = MaterialTheme.typography.titleSmall)
                    OutlinedButton(
                        onClick = {
                            val nextItem = activeItems.first()
                            val rate = if (isSalesSide) nextItem.sellingPrice else nextItem.purchasePrice
                            draftLines.add(DraftLine(nextItem, "1", rate.toString(), "0"))
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add line", modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Item")
                    }
                }

                draftLines.forEachIndexed { idx, dl ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                DropdownSelectorField(
                                    label = "Item #${idx + 1}",
                                    selectedText = "${dl.item.itemCode} - ${dl.item.name}",
                                    options = activeItems,
                                    optionLabel = { "${it.itemCode} • ${it.name} (GST ${IndianFormatters.formatQty(it.gstRate)}%)" },
                                    onSelect = { chosen ->
                                        val rate = if (isSalesSide) chosen.sellingPrice else chosen.purchasePrice
                                        draftLines[idx] = dl.copy(item = chosen, rateText = rate.toString())
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                if (draftLines.size > 1) {
                                    IconButton(onClick = { draftLines.removeAt(idx) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Remove line", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = dl.quantityText,
                                    onValueChange = { draftLines[idx] = dl.copy(quantityText = it) },
                                    label = { Text("Qty (${dl.item.unit})") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = dl.rateText,
                                    onValueChange = { draftLines[idx] = dl.copy(rateText = it) },
                                    label = { Text(if (taxInclusive) "Rate (Incl) ₹" else "Rate (Excl) ₹") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = dl.discountText,
                                    onValueChange = { draftLines[idx] = dl.copy(discountText = it) },
                                    label = { Text("Disc ₹") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(0.9f)
                                )
                            }
                            val q = dl.quantityText.toDoubleOrNull() ?: 0.0
                            val r = dl.rateText.toDoubleOrNull() ?: 0.0
                            val d = dl.discountText.toDoubleOrNull() ?: 0.0
                            if (q > 0.0) {
                                val preview = AccountingEngine.buildVoucherLine(
                                    item = dl.item,
                                    quantity = q,
                                    rate = r,
                                    discountAmount = d,
                                    gstEnabled = snapshot.settings.gstEnabled,
                                    isInterState = isInterState,
                                    taxInclusive = taxInclusive
                                )
                                val lineGst = preview.cgstAmount + preview.sgstAmount + preview.igstAmount
                                Text(
                                    text = "Taxable ${IndianFormatters.formatInr(preview.taxableAmount)} + GST (${IndianFormatters.formatQty(preview.gstRate)}%) ${IndianFormatters.formatInr(lineGst)} = ${IndianFormatters.formatInr(preview.lineTotal)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                DividerLine()
                KeyValueLine("Taxable Amount", IndianFormatters.formatInr(taxableTotal))
                if (isInterState) {
                    KeyValueLine("IGST", IndianFormatters.formatInr(igstTotal))
                } else {
                    KeyValueLine("CGST + SGST", "${IndianFormatters.formatInr(cgstTotal)} + ${IndianFormatters.formatInr(sgstTotal)}")
                }
                KeyValueLine("Grand Total", IndianFormatters.formatInr(grandTotal), bold = true)

                DropdownSelectorField(
                    label = if (isReturn) "Settlement Mode" else "Payment Mode",
                    selectedText = paymentMode,
                    options = paymentModes,
                    optionLabel = {
                        if (isReturn && it == "Credit") {
                            if (isSalesSide) "Credit to Customer Account" else "Debit to Supplier Account"
                        } else it
                    },
                    onSelect = {
                        paymentMode = it
                        if (it.equals("Credit", true)) paidAmountText = "0"
                        else if (paidAmountText == "0" || paidAmountText.isBlank()) paidAmountText = grandTotal.toString()
                    }
                )

                if (!paymentMode.equals("Credit", true)) {
                    OutlinedTextField(
                        value = paidAmountText,
                        onValueChange = { paidAmountText = it },
                        label = { Text(if (isReturn) "Refund Amount ₹ (blank = full)" else "Paid Amount ₹ (blank = full)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                KeyValueLine(
                    label = "Balance on Party Ledger",
                    value = IndianFormatters.formatInr(IndianFormatters.round2(grandTotal - effectivePaid))
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / Remarks") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val iso = IndianFormatters.displayToIso(dateDisplay)
                    if (iso == null) {
                        dateError = "Use valid DD-MM-YYYY date"
                        return@Button
                    }
                    onSave(
                        initial?.voucher?.id ?: 0L,
                        initial?.voucher?.voucherNumber ?: "",
                        iso,
                        selectedParty,
                        computedLines,
                        effectivePaid,
                        paymentMode,
                        selectedRefVoucher?.voucher?.id,
                        selectedRefVoucher?.voucher?.voucherNumber ?: "",
                        notes,
                        taxInclusive
                    )
                },
                enabled = computedLines.isNotEmpty(),
                modifier = Modifier.testTag("save_voucher_dialog_btn")
            ) {
                Text("Save Voucher")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
