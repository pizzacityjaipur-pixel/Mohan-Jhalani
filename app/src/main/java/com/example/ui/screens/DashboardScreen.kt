package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AccountingSnapshot
import com.example.ui.components.DividerLine
import com.example.ui.components.DualSeriesBarChart
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.LedgerCard
import com.example.ui.components.SampleTagBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.SignedPnlBarChart
import com.example.ui.components.StatusPill
import com.example.ui.navigation.AppModule
import com.example.ui.theme.LocalAccountingColors
import com.example.ui.theme.MonoKpiStyle
import com.example.ui.theme.MonoNumberStyle
import com.example.util.IndianFormatters

@Composable
fun DashboardScreen(
    snapshot: AccountingSnapshot,
    onNavigate: (AppModule) -> Unit,
    onQuickBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dash = snapshot.dashboard
    val ext = LocalAccountingColors.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Business Overview Banner
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF0F2544), Color(0xFF1A3C6E))
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = snapshot.company.companyName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "FY ${snapshot.activeFinancialYear} • Today ${IndianFormatters.isoToDisplay(dash.referenceDateIso)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCBD5E1)
                                )
                            }
                            if (snapshot.hasSampleData) {
                                SampleTagBadge()
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            HeroStatTile(
                                label = "Total Business P&L",
                                value = IndianFormatters.formatInr(dash.totalProfitLossTillDate),
                                valueColor = if (dash.totalProfitLossTillDate >= 0) Color(0xFF4ADE80) else Color(0xFFFCA5A5),
                                modifier = Modifier.weight(1f)
                            )
                            HeroStatTile(
                                label = "Cash + Bank Liquidity",
                                value = IndianFormatters.formatInr(dash.cashBalance + dash.bankBalance),
                                valueColor = Color(0xFFFDE68A),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Quick Voucher Launch Row
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                QuickActionChip("New Sale", Icons.Filled.PointOfSale) {
                                    onNavigate(AppModule.SALES_ENTRY)
                                }
                            }
                            item {
                                QuickActionChip("Purchase", Icons.Filled.ShoppingCart) {
                                    onNavigate(AppModule.PURCHASE_ENTRY)
                                }
                            }
                            item {
                                QuickActionChip("Receipt", Icons.Filled.Savings) {
                                    onNavigate(AppModule.RECEIPT_REGISTER)
                                }
                            }
                            item {
                                QuickActionChip("Payment", Icons.Filled.Payments) {
                                    onNavigate(AppModule.PAYMENT_REGISTER)
                                }
                            }
                            item {
                                QuickActionChip("Expense", Icons.Filled.Receipt) {
                                    onNavigate(AppModule.VARIABLE_EXPENSES)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Daily Backup Reminder Banner
        if (dash.backupReminderDue) {
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = ext.warningContainer),
                    border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.Backup, contentDescription = "Backup reminder", tint = ext.warning)
                            Column {
                                Text(
                                    "Daily Offline Backup Recommended",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ext.warning
                                )
                                Text(
                                    "Export a JSON backup today to keep your local books safe.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onQuickBackup,
                            colors = ButtonDefaults.buttonColors(containerColor = ext.warning),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("dashboard_backup_btn")
                        ) {
                            Text("Backup", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Today's Activity KPIs (5 metrics)
        item {
            SectionHeader("Today's Snapshot", "Auto-updated from all vouchers for ${IndianFormatters.isoToDisplay(dash.referenceDateIso)}")
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiMetricCard(
                        "Today's Sales", dash.todaysSales, Icons.Filled.PointOfSale,
                        ext.profit, ext.profitContainer, Modifier.weight(1f),
                        onClick = { onNavigate(AppModule.SALES_ENTRY) }
                    )
                    KpiMetricCard(
                        "Today's Purchases", dash.todaysPurchases, Icons.Filled.ShoppingCart,
                        secondary, MaterialTheme.colorScheme.secondaryContainer, Modifier.weight(1f),
                        onClick = { onNavigate(AppModule.PURCHASE_ENTRY) }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiMetricCard(
                        "Today's Receipts", dash.todaysReceipts, Icons.Filled.Savings,
                        ext.profit, ext.profitContainer, Modifier.weight(1f),
                        onClick = { onNavigate(AppModule.RECEIPT_REGISTER) }
                    )
                    KpiMetricCard(
                        "Today's Payments", dash.todaysPayments, Icons.Filled.Payments,
                        ext.warning, ext.warningContainer, Modifier.weight(1f),
                        onClick = { onNavigate(AppModule.PAYMENT_REGISTER) }
                    )
                }
                KpiMetricCard(
                    "Today's Expenses", dash.todaysExpenses, Icons.Filled.Receipt,
                    ext.loss, ext.lossContainer, Modifier.fillMaxWidth(),
                    subtitle = "Includes fixed & variable expenses paid today",
                    onClick = { onNavigate(AppModule.VARIABLE_EXPENSES) }
                )
            }
        }

        // Financial Position & Profitability KPIs (10 metrics)
        item {
            SectionHeader("Financial Position & Profitability", "Weighted-average COGS • Double-entry reconciled")
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiMetricCard(
                        "Gross Profit", dash.grossProfit, Icons.AutoMirrored.Filled.TrendingUp,
                        if (dash.grossProfit >= 0) ext.profit else ext.loss,
                        if (dash.grossProfit >= 0) ext.profitContainer else ext.lossContainer,
                        Modifier.weight(1f),
                        onClick = { onNavigate(AppModule.MONTHLY_PNL) }
                    )
                    KpiMetricCard(
                        "Net Profit", dash.netProfit, Icons.Filled.ShowChart,
                        if (dash.netProfit >= 0) ext.profit else ext.loss,
                        if (dash.netProfit >= 0) ext.profitContainer else ext.lossContainer,
                        Modifier.weight(1f),
                        onClick = { onNavigate(AppModule.MONTHLY_PNL) }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiMetricCard(
                        "Cash Balance", dash.cashBalance, Icons.Filled.AccountBalanceWallet,
                        primary, MaterialTheme.colorScheme.primaryContainer, Modifier.weight(1f),
                        onClick = { onNavigate(AppModule.CASH_BOOK) }
                    )
                    KpiMetricCard(
                        "Bank Balance", dash.bankBalance, Icons.Filled.AccountBalance,
                        secondary, MaterialTheme.colorScheme.secondaryContainer, Modifier.weight(1f),
                        onClick = { onNavigate(AppModule.BANK_BOOK) }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiMetricCard(
                        "Customer Outstanding", dash.customerOutstanding, Icons.Filled.PendingActions,
                        ext.warning, ext.warningContainer, Modifier.weight(1f),
                        onClick = { onNavigate(AppModule.OUTSTANDING_REPORT) }
                    )
                    KpiMetricCard(
                        "Supplier Outstanding", dash.supplierOutstanding, Icons.Filled.PendingActions,
                        ext.loss, ext.lossContainer, Modifier.weight(1f),
                        onClick = { onNavigate(AppModule.OUTSTANDING_REPORT) }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiMetricCard(
                        "Current Stock Value", dash.currentStockValue, Icons.Filled.Inventory2,
                        primary, MaterialTheme.colorScheme.primaryContainer, Modifier.weight(1f),
                        subtitle = "${snapshot.items.size} items tracked",
                        onClick = { onNavigate(AppModule.STOCK_REGISTER) }
                    )
                    KpiMetricCard(
                        "MTD Sales", dash.mtdSales, Icons.Filled.CalendarMonth,
                        ext.profit, ext.profitContainer, Modifier.weight(1f),
                        subtitle = "Month-to-date gross",
                        onClick = { onNavigate(AppModule.SALES_ENTRY) }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiMetricCard(
                        "MTD Net Profit", dash.mtdProfit, Icons.AutoMirrored.Filled.TrendingUp,
                        if (dash.mtdProfit >= 0) ext.profit else ext.loss,
                        if (dash.mtdProfit >= 0) ext.profitContainer else ext.lossContainer,
                        Modifier.weight(1f),
                        onClick = { onNavigate(AppModule.DAILY_PNL) }
                    )
                    KpiMetricCard(
                        "Total Profit Till Date", dash.totalProfitLossTillDate, Icons.Filled.ShowChart,
                        if (dash.totalProfitLossTillDate >= 0) ext.profit else ext.loss,
                        if (dash.totalProfitLossTillDate >= 0) ext.profitContainer else ext.lossContainer,
                        Modifier.weight(1f),
                        onClick = { onNavigate(AppModule.MONTHLY_PNL) }
                    )
                }
            }
        }

        // Charts Section (Sales vs Purchase, Monthly P&L, Cash Flow)
        item {
            DualSeriesBarChart(
                title = "Sales vs Purchases (Monthly)",
                primaryLabel = "Sales",
                secondaryLabel = "Purchases",
                primaryColor = ext.profit,
                secondaryColor = secondary,
                points = dash.salesPurchaseChart
            )
        }

        item {
            SignedPnlBarChart(
                title = "Monthly Net Profit / Loss",
                points = dash.monthlyPnlChart
            )
        }

        item {
            DualSeriesBarChart(
                title = "Cash & Bank Flow (Inflow vs Outflow)",
                primaryLabel = "Inflow",
                secondaryLabel = "Outflow",
                primaryColor = primary,
                secondaryColor = ext.loss,
                points = dash.cashFlowChart
            )
        }

        // Low-Stock Alerts & Overdue Payment Alerts
        item {
            LedgerCard {
                SectionHeader(
                    title = "Low-Stock Alerts (${dash.lowStockItems.size})",
                    subtitle = "Items at or below minimum stock threshold",
                    trailing = {
                        FilledTonalButton(onClick = { onNavigate(AppModule.STOCK_REGISTER) }) {
                            Text("View Stock")
                        }
                    }
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (dash.lowStockItems.isEmpty()) {
                    Text(
                        "All active items are above minimum alert levels.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.profit
                    )
                } else {
                    dash.lowStockItems.forEachIndexed { index, row ->
                        if (index > 0) DividerLine()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(row.item.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${row.item.itemCode} • Min Alert: ${IndianFormatters.formatQty(row.item.minStockAlert)} ${row.item.unit}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = "${IndianFormatters.formatQty(row.closingStock)} ${row.item.unit}",
                                textColor = if (row.closingStock <= 0) ext.loss else ext.warning,
                                bgColor = if (row.closingStock <= 0) ext.lossContainer else ext.warningContainer
                            )
                        }
                    }
                }
            }
        }

        item {
            val overdueCount = dash.overdueCustomers.size + dash.overdueSuppliers.size
            LedgerCard {
                SectionHeader(
                    title = "Overdue Payment Alerts ($overdueCount)",
                    subtitle = "Invoices unpaid for 15+ days",
                    trailing = {
                        FilledTonalButton(onClick = { onNavigate(AppModule.OUTSTANDING_REPORT) }) {
                            Text("Outstanding")
                        }
                    }
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (overdueCount == 0) {
                    Text(
                        "No overdue customer or supplier invoices right now.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.profit
                    )
                } else {
                    dash.overdueCustomers.take(4).forEach { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Warning, contentDescription = "Overdue", tint = ext.warning, modifier = Modifier.size(18.dp))
                                Column {
                                    Text("${row.partyName} (${row.voucherNumber})", style = MaterialTheme.typography.titleSmall)
                                    Text("Customer Receivable • ${row.dueDays} days overdue", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(IndianFormatters.formatInr(row.balanceAmount), style = MonoNumberStyle, color = ext.warning)
                        }
                        DividerLine()
                    }
                    dash.overdueSuppliers.take(4).forEach { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Warning, contentDescription = "Overdue payable", tint = ext.loss, modifier = Modifier.size(18.dp))
                                Column {
                                    Text("${row.partyName} (${row.voucherNumber})", style = MaterialTheme.typography.titleSmall)
                                    Text("Supplier Payable • ${row.dueDays} days overdue", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(IndianFormatters.formatInr(row.balanceAmount), style = MonoNumberStyle, color = ext.loss)
                        }
                    }
                }
            }
        }

        // Top-Selling Items & Top Customers
        item {
            LedgerCard {
                SectionHeader("Top-Selling Items", "Ranked by net sales value")
                Spacer(modifier = Modifier.height(6.dp))
                if (dash.topSellingItems.isEmpty()) {
                    Text("No sales recorded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    dash.topSellingItems.forEachIndexed { idx, row ->
                        if (idx > 0) DividerLine()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${idx + 1}. ${row.itemName}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Qty: ${IndianFormatters.formatQty(row.netQty)} ${row.unit} • Margin: ${row.marginPercent}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(IndianFormatters.formatInr(row.netSalesWithTax), style = MonoNumberStyle, color = ext.profit)
                        }
                    }
                }
            }
        }

        item {
            LedgerCard {
                SectionHeader("Top Customers", "Ranked by net invoiced revenue")
                Spacer(modifier = Modifier.height(6.dp))
                if (dash.topCustomers.isEmpty()) {
                    Text("No customer sales recorded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    dash.topCustomers.forEachIndexed { idx, row ->
                        if (idx > 0) DividerLine()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${idx + 1}. ${row.partyName}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${row.invoiceCount} invoices • Due: ${IndianFormatters.formatInr(row.outstandingBalance)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(IndianFormatters.formatInr(row.netSales), style = MonoNumberStyle, color = primary)
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun HeroStatTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.09f)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = Color(0xFFCBD5E1))
            Text(value, style = MonoKpiStyle, color = valueColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun QuickActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White.copy(alpha = 0.14f),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = Color.White)
        }
    }
}
