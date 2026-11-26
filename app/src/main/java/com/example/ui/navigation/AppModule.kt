package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.StackedBarChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Undo
import androidx.compose.ui.graphics.vector.ImageVector

enum class ModuleSection(val title: String) {
    OVERVIEW("Overview"),
    MASTERS("Masters"),
    VOUCHERS("Sales & Purchase"),
    CASH_EXPENSES("Receipts, Payments & Expenses"),
    PNL_REPORTS("Profit & Loss and Reports"),
    INVENTORY_BOOKS("Inventory, Books & GST"),
    SYSTEM("System & Backup")
}

/** All 25 interconnected accounting modules. */
enum class AppModule(
    val number: Int,
    val title: String,
    val shortTitle: String,
    val section: ModuleSection,
    val icon: ImageVector,
    val testTag: String
) {
    DASHBOARD(1, "Dashboard", "Home", ModuleSection.OVERVIEW, Icons.Filled.Dashboard, "nav_dashboard"),
    COMPANY_MASTER(2, "Company Master", "Company", ModuleSection.MASTERS, Icons.Filled.Business, "nav_company"),
    PARTY_MASTER(3, "Party Master", "Parties", ModuleSection.MASTERS, Icons.Filled.Group, "nav_party"),
    ITEM_MASTER(4, "Item Master", "Items", ModuleSection.MASTERS, Icons.Filled.Inventory2, "nav_item"),
    SALES_ENTRY(5, "Sales Entry", "Sales", ModuleSection.VOUCHERS, Icons.Filled.PointOfSale, "nav_sales"),
    PURCHASE_ENTRY(6, "Purchase Entry", "Purchase", ModuleSection.VOUCHERS, Icons.Filled.ShoppingCart, "nav_purchase"),
    SALES_RETURN(7, "Sales Return", "Sales Ret", ModuleSection.VOUCHERS, Icons.AutoMirrored.Filled.AssignmentReturn, "nav_sales_return"),
    PURCHASE_RETURN(8, "Purchase Return", "Pur Ret", ModuleSection.VOUCHERS, Icons.Filled.Undo, "nav_purchase_return"),
    RECEIPT_REGISTER(9, "Receipt Register", "Receipts", ModuleSection.CASH_EXPENSES, Icons.Filled.Savings, "nav_receipts"),
    PAYMENT_REGISTER(10, "Payment Register", "Payments", ModuleSection.CASH_EXPENSES, Icons.Filled.Payments, "nav_payments"),
    FIXED_EXPENSES(11, "Fixed Expenses", "Fixed Exp", ModuleSection.CASH_EXPENSES, Icons.Filled.Receipt, "nav_fixed_exp"),
    VARIABLE_EXPENSES(12, "Variable Expenses", "Var Exp", ModuleSection.CASH_EXPENSES, Icons.Filled.ShoppingBag, "nav_var_exp"),
    DAILY_PNL(13, "Daily Profit & Loss", "Daily P&L", ModuleSection.PNL_REPORTS, Icons.AutoMirrored.Filled.TrendingUp, "nav_daily_pnl"),
    MONTHLY_PNL(14, "Monthly Profit & Loss", "Monthly P&L", ModuleSection.PNL_REPORTS, Icons.Filled.StackedBarChart, "nav_monthly_pnl"),
    PARTY_LEDGER(15, "Party Ledger", "Ledger", ModuleSection.PNL_REPORTS, Icons.Filled.MenuBook, "nav_party_ledger"),
    ITEM_SALES_REPORT(16, "Item-wise Sales", "Item Sales", ModuleSection.PNL_REPORTS, Icons.Filled.Analytics, "nav_item_sales"),
    PARTY_SALES_REPORT(17, "Party-wise Sales", "Party Sales", ModuleSection.PNL_REPORTS, Icons.Filled.Assessment, "nav_party_sales"),
    STOCK_REGISTER(18, "Stock Register", "Stock", ModuleSection.INVENTORY_BOOKS, Icons.Filled.Inventory2, "nav_stock_register"),
    STOCK_ADJUSTMENT(19, "Stock Adjustment", "Stock Adj", ModuleSection.INVENTORY_BOOKS, Icons.Filled.Tune, "nav_stock_adj"),
    CASH_BOOK(20, "Cash Book", "Cash Book", ModuleSection.INVENTORY_BOOKS, Icons.Filled.AccountBalanceWallet, "nav_cash_book"),
    BANK_BOOK(21, "Bank Book", "Bank Book", ModuleSection.INVENTORY_BOOKS, Icons.Filled.AccountBalance, "nav_bank_book"),
    OUTSTANDING_REPORT(22, "Outstanding Report", "Outstanding", ModuleSection.INVENTORY_BOOKS, Icons.Filled.PendingActions, "nav_outstanding"),
    GST_SUMMARY(23, "GST Summary", "GST", ModuleSection.INVENTORY_BOOKS, Icons.Filled.RequestQuote, "nav_gst"),
    SETTINGS(24, "Settings", "Settings", ModuleSection.SYSTEM, Icons.Filled.Settings, "nav_settings"),
    INSTRUCTIONS_BACKUP(25, "Instructions & Backup", "Backup", ModuleSection.SYSTEM, Icons.Filled.Backup, "nav_backup")
}
