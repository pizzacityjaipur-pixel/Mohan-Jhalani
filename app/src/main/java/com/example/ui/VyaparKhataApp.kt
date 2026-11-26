package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.db.AccountTypes
import com.example.data.db.CashFlowTypes
import com.example.data.db.ExpenseTypes
import com.example.data.db.VoucherTypes
import com.example.domain.AccountingSnapshot
import com.example.domain.BackupAndExportManager
import com.example.domain.ExportReportSpec
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.navigation.AppModule
import com.example.ui.navigation.ModuleSection
import com.example.ui.screens.CashBankBookScreen
import com.example.ui.screens.CashFlowRegisterScreen
import com.example.ui.screens.CompanyMasterScreen
import com.example.ui.screens.DailyPnlScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExpenseRegisterScreen
import com.example.ui.screens.GstSummaryScreen
import com.example.ui.screens.InstructionsAndBackupScreen
import com.example.ui.screens.ItemMasterScreen
import com.example.ui.screens.ItemSalesReportScreen
import com.example.ui.screens.MonthlyPnlScreen
import com.example.ui.screens.OutstandingReportScreen
import com.example.ui.screens.PartyLedgerScreen
import com.example.ui.screens.PartyMasterScreen
import com.example.ui.screens.PartySalesReportScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StockAdjustmentScreen
import com.example.ui.screens.StockRegisterScreen
import com.example.ui.screens.TradeVoucherScreen
import com.example.ui.theme.LocalAccountingColors
import com.example.viewmodel.AccountingViewModel
import com.example.viewmodel.UiEvent
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VyaparKhataApp(viewModel: AccountingViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    // Pending SAF export buffers
    var pendingJsonBackup by remember { mutableStateOf<String?>(null) }
    var pendingCsvContent by remember { mutableStateOf<String?>(null) }
    var pendingPdfSpec by remember { mutableStateOf<ExportReportSpec?>(null) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }

    // SAF Launchers (Zero Storage Permissions — Google Play Policy Compliant!)
    val createJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val content = pendingJsonBackup
        pendingJsonBackup = null
        if (uri != null && content != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                viewModel.notifyMessage("Full JSON backup saved to selected folder!")
            }.onFailure {
                viewModel.notifyMessage("Could not write backup: ${it.message}", isError = true)
            }
        }
    }

    val openJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.onSuccess { jsonText ->
                if (!jsonText.isNullOrBlank()) {
                    pendingRestoreJson = jsonText
                } else {
                    viewModel.notifyMessage("Selected backup file is empty.", isError = true)
                }
            }.onFailure {
                viewModel.notifyMessage("Failed to read backup file: ${it.message}", isError = true)
            }
        }
    }

    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val csv = pendingCsvContent
        pendingCsvContent = null
        if (uri != null && csv != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                viewModel.notifyMessage("Excel-compatible CSV exported successfully!")
            }.onFailure {
                viewModel.notifyMessage("CSV export failed: ${it.message}", isError = true)
            }
        }
    }

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val spec = pendingPdfSpec
        val company = state.snapshot?.company
        pendingPdfSpec = null
        if (uri != null && spec != null && company != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    BackupAndExportManager.writePdfReport(company, spec, out)
                }
            }.onSuccess {
                viewModel.notifyMessage("Printable A4 PDF report saved!")
            }.onFailure {
                viewModel.notifyMessage("PDF export failed: ${it.message}", isError = true)
            }
        }
    }

    // Collect ViewModel events
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.RequestJsonBackupExport -> {
                    pendingJsonBackup = event.jsonContent
                    createJsonLauncher.launch(event.suggestedFileName)
                }
                is UiEvent.RequestCsvExport -> {
                    pendingCsvContent = event.csvContent
                    createCsvLauncher.launch(event.suggestedFileName)
                }
                is UiEvent.RequestPdfExport -> {
                    pendingPdfSpec = event.spec
                    createPdfLauncher.launch(event.suggestedFileName)
                }
            }
        }
    }

    // Return to Dashboard on system Back press from any secondary module
    BackHandler(enabled = state.currentModule != AppModule.DASHBOARD) {
        viewModel.selectModule(AppModule.DASHBOARD)
    }

    if (pendingRestoreJson != null) {
        ConfirmActionDialog(
            title = "Restore Backup?",
            message = "Restoring this JSON backup will replace the current local database with the backed-up records. Proceed?",
            confirmLabel = "Restore Now",
            isDestructive = false,
            onConfirm = {
                val json = pendingRestoreJson!!
                pendingRestoreJson = null
                viewModel.restoreBackupFromJson(json)
            },
            onDismiss = { pendingRestoreJson = null }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        val mainContent: @Composable (Boolean) -> Unit = { showHamburger ->
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        Snackbar(snackbarData = data)
                    }
                },
                topBar = {
                    TopHeaderBar(
                        snapshot = state.snapshot,
                        currentModule = state.currentModule,
                        isSaving = state.isSaving,
                        showHamburger = showHamburger,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onSelectFy = { viewModel.selectFinancialYear(it) }
                    )
                },
                bottomBar = {
                    if (!isExpanded) {
                        CompactBottomBar(
                            currentModule = state.currentModule,
                            onSelectModule = { viewModel.selectModule(it) },
                            onOpenAllModules = { scope.launch { drawerState.open() } }
                        )
                    }
                }
            ) { innerPadding ->
                val snapshot = state.snapshot
                if (state.isLoading || snapshot == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator()
                            Text("Loading local accounting ledger…", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                } else {
                    ModuleContentRouter(
                        module = state.currentModule,
                        snapshot = snapshot,
                        viewModel = viewModel,
                        onRequestRestoreJson = { openJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    )
                }
            }
        }

        if (isExpanded) {
            PermanentNavigationDrawer(
                drawerContent = {
                    PermanentDrawerSheet(
                        modifier = Modifier.width(276.dp),
                        drawerContainerColor = LocalAccountingColors.current.sidebarBg
                    ) {
                        SidebarNavigationContent(
                            companyName = state.snapshot?.company?.companyName ?: stringResource(R.string.app_name),
                            activeFy = state.selectedFyFilter.ifBlank { "2026-27" },
                            currentModule = state.currentModule,
                            onSelectModule = { viewModel.selectModule(it) }
                        )
                    }
                }
            ) {
                mainContent(false)
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        modifier = Modifier.width(292.dp),
                        drawerContainerColor = LocalAccountingColors.current.sidebarBg
                    ) {
                        SidebarNavigationContent(
                            companyName = state.snapshot?.company?.companyName ?: stringResource(R.string.app_name),
                            activeFy = state.selectedFyFilter.ifBlank { "2026-27" },
                            currentModule = state.currentModule,
                            onSelectModule = { module ->
                                viewModel.selectModule(module)
                                scope.launch { drawerState.close() }
                            }
                        )
                    }
                }
            ) {
                mainContent(true)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopHeaderBar(
    snapshot: AccountingSnapshot?,
    currentModule: AppModule,
    isSaving: Boolean,
    showHamburger: Boolean,
    onOpenDrawer: () -> Unit,
    onSelectFy: (String) -> Unit
) {
    val ext = LocalAccountingColors.current
    var fyMenuExpanded by remember { mutableStateOf(false) }
    val fyList = remember(snapshot?.settings?.financialYearsCsv) {
        val list = snapshot?.settings?.financialYearsCsv
            ?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }
            .orEmpty()
            .ifEmpty { listOf("2024-25", "2025-26", "2026-27") }
        list + "ALL"
    }

    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface
        ),
        navigationIcon = {
            if (showHamburger) {
                IconButton(onClick = onOpenDrawer, modifier = Modifier.testTag("open_sidebar_button")) {
                    Icon(Icons.Filled.Menu, contentDescription = "Open 25-module navigation menu")
                }
            }
        },
        title = {
            Column {
                Text(
                    text = currentModule.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = snapshot?.company?.companyName ?: stringResource(R.string.app_name),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        actions = {
            // Financial Year Quick Switcher
            Box {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .clickable { fyMenuExpanded = true }
                        .testTag("fy_switcher_pill")
                ) {
                    Text(
                        text = if (snapshot?.activeFinancialYear == "ALL") "All FY" else "FY ${snapshot?.activeFinancialYear ?: "2026-27"}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
                DropdownMenu(expanded = fyMenuExpanded, onDismissRequest = { fyMenuExpanded = false }) {
                    fyList.forEach { fy ->
                        DropdownMenuItem(
                            text = { Text(if (fy == "ALL") "All Financial Years" else "FY $fy") },
                            onClick = {
                                fyMenuExpanded = false
                                onSelectFy(fy)
                            }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            // Saved / Saving Offline Status Indicator
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isSaving) ext.warningContainer else ext.profitContainer,
                modifier = Modifier.padding(end = 10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isSaving) Icons.Filled.Sync else Icons.Filled.CloudDone,
                        contentDescription = if (isSaving) "Saving" else "Saved offline",
                        tint = if (isSaving) ext.warning else ext.profit,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = stringResource(if (isSaving) R.string.status_saving else R.string.status_saved),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isSaving) ext.warning else ext.profit
                    )
                }
            }
        }
    )
}

@Composable
private fun SidebarNavigationContent(
    companyName: String,
    activeFy: String,
    currentModule: AppModule,
    onSelectModule: (AppModule) -> Unit
) {
    val ext = LocalAccountingColors.current
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .background(ext.sidebarBg)
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // Brand Header inside Navy Sidebar
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(ext.goldAccent),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "₹",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF0F2544)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium,
                        color = ext.sidebarText
                    )
                    Text(
                        text = "$companyName • FY $activeFy",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.sidebarMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // All 25 Interconnected Modules Grouped by Section
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            ModuleSection.entries.forEach { section ->
                item(key = "sec_${section.name}") {
                    Text(
                        text = section.title.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ext.goldAccent,
                        modifier = Modifier.padding(start = 10.dp, top = 12.dp, bottom = 4.dp)
                    )
                }
                val modules = AppModule.entries.filter { it.section == section }
                modules.forEach { module ->
                    item(key = module.name) {
                        val selected = module == currentModule
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) ext.sidebarSelected else Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectModule(module) }
                                .testTag(module.testTag)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = module.icon,
                                    contentDescription = module.title,
                                    tint = if (selected) ext.goldAccent else ext.sidebarMuted,
                                    modifier = Modifier.size(19.dp)
                                )
                                Text(
                                    text = "${module.number}. ${module.title}",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = if (selected) Color.White else ext.sidebarText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun CompactBottomBar(
    currentModule: AppModule,
    onSelectModule: (AppModule) -> Unit,
    onOpenAllModules: () -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        windowInsets = WindowInsets.navigationBars
    ) {
        NavigationBarItem(
            selected = currentModule == AppModule.DASHBOARD,
            onClick = { onSelectModule(AppModule.DASHBOARD) },
            icon = { Icon(Icons.Filled.Dashboard, contentDescription = "Dashboard") },
            label = { Text("Home") }
        )
        NavigationBarItem(
            selected = currentModule == AppModule.SALES_ENTRY,
            onClick = { onSelectModule(AppModule.SALES_ENTRY) },
            icon = { Icon(Icons.Filled.PointOfSale, contentDescription = "Sales") },
            label = { Text("Sales") }
        )
        NavigationBarItem(
            selected = currentModule == AppModule.PURCHASE_ENTRY,
            onClick = { onSelectModule(AppModule.PURCHASE_ENTRY) },
            icon = { Icon(Icons.Filled.ShoppingCart, contentDescription = "Purchase") },
            label = { Text("Purchase") }
        )
        NavigationBarItem(
            selected = currentModule == AppModule.STOCK_REGISTER,
            onClick = { onSelectModule(AppModule.STOCK_REGISTER) },
            icon = { Icon(Icons.Filled.Inventory2, contentDescription = "Stock") },
            label = { Text("Stock") }
        )
        NavigationBarItem(
            selected = currentModule !in setOf(
                AppModule.DASHBOARD, AppModule.SALES_ENTRY, AppModule.PURCHASE_ENTRY, AppModule.STOCK_REGISTER
            ),
            onClick = onOpenAllModules,
            icon = { Icon(Icons.Filled.Menu, contentDescription = "All 25 Modules") },
            label = { Text("Modules") }
        )
    }
}

@Composable
private fun ModuleContentRouter(
    module: AppModule,
    snapshot: AccountingSnapshot,
    viewModel: AccountingViewModel,
    onRequestRestoreJson: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (module) {
        AppModule.DASHBOARD -> DashboardScreen(
            snapshot = snapshot,
            onNavigate = { viewModel.selectModule(it) },
            onQuickBackup = { viewModel.triggerJsonBackupExport() },
            modifier = modifier
        )
        AppModule.COMPANY_MASTER -> CompanyMasterScreen(
            snapshot = snapshot,
            onSaveCompany = { viewModel.saveCompany(it) },
            modifier = modifier
        )
        AppModule.PARTY_MASTER -> PartyMasterScreen(
            snapshot = snapshot,
            onSaveParty = { viewModel.saveParty(it) },
            onDeleteParty = { viewModel.deleteParty(it) },
            modifier = modifier
        )
        AppModule.ITEM_MASTER -> ItemMasterScreen(
            snapshot = snapshot,
            onSaveItem = { viewModel.saveItem(it) },
            onDeleteItem = { viewModel.deleteItem(it) },
            modifier = modifier
        )
        AppModule.SALES_ENTRY -> TradeVoucherScreen(
            voucherType = VoucherTypes.SALES,
            snapshot = snapshot,
            onSaveVoucher = viewModel::saveTradeVoucher,
            onDeleteVoucher = viewModel::deleteTradeVoucher,
            modifier = modifier
        )
        AppModule.PURCHASE_ENTRY -> TradeVoucherScreen(
            voucherType = VoucherTypes.PURCHASE,
            snapshot = snapshot,
            onSaveVoucher = viewModel::saveTradeVoucher,
            onDeleteVoucher = viewModel::deleteTradeVoucher,
            modifier = modifier
        )
        AppModule.SALES_RETURN -> TradeVoucherScreen(
            voucherType = VoucherTypes.SALES_RETURN,
            snapshot = snapshot,
            onSaveVoucher = viewModel::saveTradeVoucher,
            onDeleteVoucher = viewModel::deleteTradeVoucher,
            modifier = modifier
        )
        AppModule.PURCHASE_RETURN -> TradeVoucherScreen(
            voucherType = VoucherTypes.PURCHASE_RETURN,
            snapshot = snapshot,
            onSaveVoucher = viewModel::saveTradeVoucher,
            onDeleteVoucher = viewModel::deleteTradeVoucher,
            modifier = modifier
        )
        AppModule.RECEIPT_REGISTER -> CashFlowRegisterScreen(
            isReceipt = true,
            snapshot = snapshot,
            onSaveCashFlow = viewModel::saveCashFlowVoucher,
            onDeleteCashFlow = viewModel::deleteCashFlowVoucher,
            modifier = modifier
        )
        AppModule.PAYMENT_REGISTER -> CashFlowRegisterScreen(
            isReceipt = false,
            snapshot = snapshot,
            onSaveCashFlow = viewModel::saveCashFlowVoucher,
            onDeleteCashFlow = viewModel::deleteCashFlowVoucher,
            modifier = modifier
        )
        AppModule.FIXED_EXPENSES -> ExpenseRegisterScreen(
            expenseType = ExpenseTypes.FIXED,
            snapshot = snapshot,
            onSaveExpense = viewModel::saveExpense,
            onDeleteExpense = viewModel::deleteExpense,
            modifier = modifier
        )
        AppModule.VARIABLE_EXPENSES -> ExpenseRegisterScreen(
            expenseType = ExpenseTypes.VARIABLE,
            snapshot = snapshot,
            onSaveExpense = viewModel::saveExpense,
            onDeleteExpense = viewModel::deleteExpense,
            modifier = modifier
        )
        AppModule.DAILY_PNL -> DailyPnlScreen(
            snapshot = snapshot,
            onExportCsv = viewModel::triggerCsvExport,
            onExportPdf = viewModel::triggerPdfExport,
            modifier = modifier
        )
        AppModule.MONTHLY_PNL -> MonthlyPnlScreen(
            snapshot = snapshot,
            onExportCsv = viewModel::triggerCsvExport,
            onExportPdf = viewModel::triggerPdfExport,
            modifier = modifier
        )
        AppModule.PARTY_LEDGER -> PartyLedgerScreen(
            snapshot = snapshot,
            onExportCsv = viewModel::triggerCsvExport,
            onExportPdf = viewModel::triggerPdfExport,
            modifier = modifier
        )
        AppModule.ITEM_SALES_REPORT -> ItemSalesReportScreen(
            snapshot = snapshot,
            onExportCsv = viewModel::triggerCsvExport,
            onExportPdf = viewModel::triggerPdfExport,
            modifier = modifier
        )
        AppModule.PARTY_SALES_REPORT -> PartySalesReportScreen(
            snapshot = snapshot,
            onExportCsv = viewModel::triggerCsvExport,
            onExportPdf = viewModel::triggerPdfExport,
            modifier = modifier
        )
        AppModule.STOCK_REGISTER -> StockRegisterScreen(
            snapshot = snapshot,
            onExportCsv = viewModel::triggerCsvExport,
            onExportPdf = viewModel::triggerPdfExport,
            modifier = modifier
        )
        AppModule.STOCK_ADJUSTMENT -> StockAdjustmentScreen(
            snapshot = snapshot,
            onSaveAdjustment = viewModel::saveStockAdjustment,
            onDeleteAdjustment = viewModel::deleteStockAdjustment,
            modifier = modifier
        )
        AppModule.CASH_BOOK -> CashBankBookScreen(
            isCash = true,
            snapshot = snapshot,
            onRecordTransfer = { dateIso, cashToBank, amount, refNo, remarks ->
                viewModel.saveCashFlowVoucher(
                    existingId = 0L,
                    existingNumber = "",
                    voucherType = if (cashToBank) CashFlowTypes.CONTRA_CASH_TO_BANK else CashFlowTypes.CONTRA_BANK_TO_CASH,
                    dateIso = dateIso,
                    partyId = null,
                    referenceVoucherId = null,
                    amount = amount,
                    paymentMode = "Contra",
                    cashBankAccount = if (cashToBank) AccountTypes.CASH else AccountTypes.BANK,
                    referenceNumber = refNo,
                    remarks = remarks
                )
            },
            onExportCsv = viewModel::triggerCsvExport,
            onExportPdf = viewModel::triggerPdfExport,
            modifier = modifier
        )
        AppModule.BANK_BOOK -> CashBankBookScreen(
            isCash = false,
            snapshot = snapshot,
            onRecordTransfer = { dateIso, cashToBank, amount, refNo, remarks ->
                viewModel.saveCashFlowVoucher(
                    existingId = 0L,
                    existingNumber = "",
                    voucherType = if (cashToBank) CashFlowTypes.CONTRA_CASH_TO_BANK else CashFlowTypes.CONTRA_BANK_TO_CASH,
                    dateIso = dateIso,
                    partyId = null,
                    referenceVoucherId = null,
                    amount = amount,
                    paymentMode = "Contra",
                    cashBankAccount = if (cashToBank) AccountTypes.CASH else AccountTypes.BANK,
                    referenceNumber = refNo,
                    remarks = remarks
                )
            },
            onExportCsv = viewModel::triggerCsvExport,
            onExportPdf = viewModel::triggerPdfExport,
            modifier = modifier
        )
        AppModule.OUTSTANDING_REPORT -> OutstandingReportScreen(
            snapshot = snapshot,
            onExportCsv = viewModel::triggerCsvExport,
            onExportPdf = viewModel::triggerPdfExport,
            modifier = modifier
        )
        AppModule.GST_SUMMARY -> GstSummaryScreen(
            snapshot = snapshot,
            onExportCsv = viewModel::triggerCsvExport,
            onExportPdf = viewModel::triggerPdfExport,
            modifier = modifier
        )
        AppModule.SETTINGS -> SettingsScreen(
            snapshot = snapshot,
            onSaveSettings = viewModel::saveSettings,
            modifier = modifier
        )
        AppModule.INSTRUCTIONS_BACKUP -> InstructionsAndBackupScreen(
            snapshot = snapshot,
            onExportBackupJson = viewModel::triggerJsonBackupExport,
            onRequestRestoreJson = onRequestRestoreJson,
            onExportCsv = viewModel::triggerCsvExport,
            onExportPdf = viewModel::triggerPdfExport,
            onRemoveSampleData = viewModel::removeSampleDataOnly,
            onReseedSampleData = viewModel::reseedSampleData,
            onFactoryReset = viewModel::factoryResetAllData,
            modifier = modifier
        )
    }
}
