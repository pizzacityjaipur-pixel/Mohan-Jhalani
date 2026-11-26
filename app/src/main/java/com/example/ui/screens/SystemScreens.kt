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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import com.example.data.db.AppDatabase
import com.example.data.db.AppSettingsEntity
import com.example.domain.AccountingSnapshot
import com.example.domain.BackupAndExportManager
import com.example.domain.ExportReportSpec
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.DividerLine
import com.example.ui.components.ExportActionButtons
import com.example.ui.components.KeyValueLine
import com.example.ui.components.LedgerCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalAccountingColors
import com.example.util.IndianFormatters

// ==================== MODULE 24: SETTINGS ====================
@Composable
fun SettingsScreen(
    snapshot: AccountingSnapshot,
    onSaveSettings: (AppSettingsEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = snapshot.settings
    var invPrefix by remember(s) { mutableStateOf(s.invoicePrefix) }
    var purPrefix by remember(s) { mutableStateOf(s.purchasePrefix) }
    var srPrefix by remember(s) { mutableStateOf(s.salesReturnPrefix) }
    var prPrefix by remember(s) { mutableStateOf(s.purchaseReturnPrefix) }
    var rcpPrefix by remember(s) { mutableStateOf(s.receiptPrefix) }
    var payPrefix by remember(s) { mutableStateOf(s.paymentPrefix) }
    var autoNum by remember(s) { mutableStateOf(s.autoNumbering) }
    var gstEnabled by remember(s) { mutableStateOf(s.gstEnabled) }
    var defaultGst by remember(s) { mutableStateOf(s.defaultGstRate.toString()) }
    var defaultSalesTaxInclusive by remember(s) { mutableStateOf(s.defaultSalesTaxInclusive) }
    var dailyBackupReminder by remember(s) { mutableStateOf(s.dailyBackupReminder) }
    var unitsCsv by remember(s) { mutableStateOf(s.unitsCsv) }
    var modesCsv by remember(s) { mutableStateOf(s.paymentModesCsv) }
    var fixedCatCsv by remember(s) { mutableStateOf(s.fixedExpenseCategoriesCsv) }
    var varCatCsv by remember(s) { mutableStateOf(s.variableExpenseCategoriesCsv) }
    var fyCsv by remember(s) { mutableStateOf(s.financialYearsCsv) }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader("Settings", "Configure prefixes, GST defaults, units, categories, financial years & backup preferences")
        }
        item {
            LedgerCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Voucher Numbering Prefixes", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(invPrefix, { invPrefix = it.uppercase() }, label = { Text("Sales") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(purPrefix, { purPrefix = it.uppercase() }, label = { Text("Purchase") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(srPrefix, { srPrefix = it.uppercase() }, label = { Text("Sales Ret") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(prPrefix, { prPrefix = it.uppercase() }, label = { Text("Pur Ret") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(rcpPrefix, { rcpPrefix = it.uppercase() }, label = { Text("Receipt") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(payPrefix, { payPrefix = it.uppercase() }, label = { Text("Payment") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    SettingSwitchRow("Automatic Voucher Numbering", autoNum) { autoNum = it }

                    DividerLine()
                    Text("GST & Stock Valuation", style = MaterialTheme.typography.titleMedium)
                    SettingSwitchRow("Enable GST Calculations", gstEnabled) { gstEnabled = it }
                    SettingSwitchRow("Default Sales Mode: Including Tax (MRP)", defaultSalesTaxInclusive) { defaultSalesTaxInclusive = it }
                    OutlinedTextField(
                        value = defaultGst,
                        onValueChange = { defaultGst = it },
                        label = { Text("Default GST Rate (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    KeyValueLine("Inventory Valuation Method", s.stockValuationMethod)

                    DividerLine()
                    Text("Masters & Lists (Comma-Separated)", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(fyCsv, { fyCsv = it }, label = { Text("Financial Years") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(unitsCsv, { unitsCsv = it }, label = { Text("Units") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(modesCsv, { modesCsv = it }, label = { Text("Payment Modes") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(fixedCatCsv, { fixedCatCsv = it }, label = { Text("Fixed Expense Categories") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(varCatCsv, { varCatCsv = it }, label = { Text("Variable Expense Categories") }, modifier = Modifier.fillMaxWidth())

                    DividerLine()
                    SettingSwitchRow("Daily Backup Reminder Banner", dailyBackupReminder) { dailyBackupReminder = it }

                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = {
                            onSaveSettings(
                                s.copy(
                                    invoicePrefix = invPrefix.ifBlank { "INV" },
                                    purchasePrefix = purPrefix.ifBlank { "PUR" },
                                    salesReturnPrefix = srPrefix.ifBlank { "SR" },
                                    purchaseReturnPrefix = prPrefix.ifBlank { "PR" },
                                    receiptPrefix = rcpPrefix.ifBlank { "RCP" },
                                    paymentPrefix = payPrefix.ifBlank { "PAY" },
                                    autoNumbering = autoNum,
                                    gstEnabled = gstEnabled,
                                    defaultGstRate = defaultGst.toDoubleOrNull() ?: 18.0,
                                    defaultSalesTaxInclusive = defaultSalesTaxInclusive,
                                    dailyBackupReminder = dailyBackupReminder,
                                    unitsCsv = unitsCsv,
                                    paymentModesCsv = modesCsv,
                                    fixedExpenseCategoriesCsv = fixedCatCsv,
                                    variableExpenseCategoriesCsv = varCatCsv,
                                    financialYearsCsv = fyCsv
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("save_settings_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = "Save settings")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save Settings")
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun SettingSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

// ==================== MODULE 25: INSTRUCTIONS & BACKUP ====================
@Composable
fun InstructionsAndBackupScreen(
    snapshot: AccountingSnapshot,
    onExportBackupJson: () -> Unit,
    onRequestRestoreJson: () -> Unit,
    onExportCsv: (ExportReportSpec) -> Unit,
    onExportPdf: (ExportReportSpec) -> Unit,
    onRemoveSampleData: () -> Unit,
    onReseedSampleData: () -> Unit,
    onFactoryReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAccountingColors.current
    var showRemoveSampleDialog by remember { mutableStateOf(false) }
    var showReseedDialog by remember { mutableStateOf(false) }
    var showFactoryResetDialog by remember { mutableStateOf(false) }

    val integrity = snapshot.integrityResult

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("backup_instructions_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Instructions & Backup",
                subtitle = "100% Offline SQLite Database (Schema v${AppDatabase.SCHEMA_VERSION}) • Zero internet required"
            )
        }

        // Local Storage & Backup Card
        item {
            LedgerCard {
                Text("JSON Backup & Restore", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.storage_disclaimer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                KeyValueLine(
                    "Last Backup Date",
                    if (snapshot.settings.lastBackupDateIso.isBlank()) "Not backed up yet"
                    else IndianFormatters.isoToDisplay(snapshot.settings.lastBackupDateIso)
                )
                KeyValueLine(
                    "Local Database Records",
                    "${snapshot.parties.size} Parties • ${snapshot.items.size} Items • ${snapshot.vouchers.size} Invoices"
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onExportBackupJson,
                        modifier = Modifier.weight(1f).testTag("export_json_backup_btn")
                    ) {
                        Icon(Icons.Filled.Backup, contentDescription = "Export JSON backup")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export JSON")
                    }
                    OutlinedButton(
                        onClick = onRequestRestoreJson,
                        modifier = Modifier.weight(1f).testTag("restore_json_backup_btn")
                    ) {
                        Icon(Icons.Filled.Restore, contentDescription = "Restore JSON backup")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restore JSON")
                    }
                }
            }
        }

        // Data Integrity Audit Card
        item {
            LedgerCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = "Integrity check", tint = if (integrity.isTrialBalanceBalanced) ext.profit else ext.loss)
                        Text("Accounting Data Integrity Check", style = MaterialTheme.typography.titleMedium)
                    }
                    StatusPill(
                        text = if (integrity.isTrialBalanceBalanced) "BALANCED" else "CHECK",
                        textColor = if (integrity.isTrialBalanceBalanced) ext.profit else ext.loss,
                        bgColor = if (integrity.isTrialBalanceBalanced) ext.profitContainer else ext.lossContainer
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                integrity.issues.forEach { issue ->
                    val tint = when (issue.severity) {
                        "OK" -> ext.profit
                        "WARNING" -> ext.warning
                        else -> ext.loss
                    }
                    val icon = when (issue.severity) {
                        "OK" -> Icons.Filled.CheckCircle
                        "WARNING" -> Icons.Filled.Warning
                        else -> Icons.Filled.Error
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(icon, contentDescription = issue.severity, tint = tint)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(issue.title, style = MaterialTheme.typography.titleSmall, color = tint)
                            Text(issue.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }

        // Quick Report Exports (CSV & Printable A4 PDF)
        item {
            LedgerCard {
                Text("Quick Report Exports (Excel CSV & Printable PDF)", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                ExportQuickRow(
                    label = "Monthly Profit & Loss",
                    onCsv = { onExportCsv(BackupAndExportManager.monthlyPnlReport(snapshot)) },
                    onPdf = { onExportPdf(BackupAndExportManager.monthlyPnlReport(snapshot)) }
                )
                DividerLine()
                ExportQuickRow(
                    label = "Stock Register",
                    onCsv = { onExportCsv(BackupAndExportManager.stockRegisterReport(snapshot)) },
                    onPdf = { onExportPdf(BackupAndExportManager.stockRegisterReport(snapshot)) }
                )
                DividerLine()
                ExportQuickRow(
                    label = "GST Summary",
                    onCsv = { onExportCsv(BackupAndExportManager.gstSummaryReport(snapshot)) },
                    onPdf = { onExportPdf(BackupAndExportManager.gstSummaryReport(snapshot)) }
                )
            }
        }

        // Sample Data & Reset Controls
        item {
            LedgerCard {
                Text("Sample Data & Reset Controls", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Sample entries are labeled with a SAMPLE badge. Removing sample data keeps all real business entries you created untouched.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showRemoveSampleDialog = true },
                        enabled = snapshot.hasSampleData,
                        modifier = Modifier.fillMaxWidth().testTag("remove_sample_data_btn")
                    ) {
                        Icon(Icons.Filled.CleaningServices, contentDescription = "Remove sample data")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Remove Sample Data Only (Keep Real Entries)")
                    }
                    OutlinedButton(
                        onClick = { showReseedDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Science, contentDescription = "Load sample data")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Load Test Sample Dataset (5 Cust, 3 Supp, 10 Items…)")
                    }
                    OutlinedButton(
                        onClick = { showFactoryResetDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = "Clear all data")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Erase All Business Data (Factory Reset)")
                    }
                }
            }
        }

        // Built-in User Guide & Accounting Accuracy Rules
        item {
            LedgerCard {
                Text("Quick User Guide & Accounting Principles", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                val tips = listOf(
                    "1. Double-Entry Accuracy: Every sale, purchase, return, receipt, payment, expense, and contra transfer generates balanced internal debit/credit postings.",
                    "2. Zero-Drift Edits & Deletes: Editing or deleting any historical invoice automatically recalculates weighted-average stock, COGS, GST, ledgers, and Cash/Bank books.",
                    "3. Credit vs Cash Separation: Credit sales & credit purchases update Party Outstanding immediately but never inflate Cash or Bank balances until a Receipt or Payment is recorded.",
                    "4. COGS-Based Gross Profit: Gross Profit is Net Sales minus Weighted-Average COGS of items sold — never Net Sales minus total purchases.",
                    "5. Fixed Expenses in Daily P&L: Monthly fixed expenses are prorated cleanly by calendar days in that month so expenses are never double-counted.",
                    "6. Contra Transfers: Use Cash ↔ Bank Transfer inside Cash Book or Bank Book. Transfers adjust liquidity without distorting Profit & Loss.",
                    "7. Regular Backups: Tap 'Export JSON' regularly and save to your device's Downloads or external storage. Use 'Restore JSON' anytime to migrate or recover."
                )
                tips.forEach { tip ->
                    Text(tip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showRemoveSampleDialog) {
        ConfirmActionDialog(
            title = "Remove Sample Data Only?",
            message = "All records tagged SAMPLE will be deleted while preserving any real customers, items, invoices, and expenses you added.",
            confirmLabel = "Remove Sample Data",
            isDestructive = false,
            onConfirm = {
                onRemoveSampleData()
                showRemoveSampleDialog = false
            },
            onDismiss = { showRemoveSampleDialog = false }
        )
    }

    if (showReseedDialog) {
        ConfirmActionDialog(
            title = "Load Sample Dataset?",
            message = "This will load 5 customers, 3 suppliers, 10 items, 5 sales, 3 purchases, returns, receipts, payments, and 10 expenses tagged as SAMPLE.",
            confirmLabel = "Load Sample Data",
            isDestructive = false,
            onConfirm = {
                onReseedSampleData()
                showReseedDialog = false
            },
            onDismiss = { showReseedDialog = false }
        )
    }

    if (showFactoryResetDialog) {
        ConfirmActionDialog(
            title = "Erase ALL Business Data?",
            message = "This permanently deletes ALL parties, items, invoices, ledgers, and expenses from this device. Export a JSON backup first!",
            confirmLabel = "Erase Everything",
            isDestructive = true,
            onConfirm = {
                onFactoryReset()
                showFactoryResetDialog = false
            },
            onDismiss = { showFactoryResetDialog = false }
        )
    }
}

@Composable
private fun ExportQuickRow(label: String, onCsv: () -> Unit, onPdf: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        ExportActionButtons(onExportCsv = onCsv, onExportPdf = onPdf)
    }
}
