package com.example.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.squareup.moshi.JsonClass

object PartyTypes {
    const val CUSTOMER = "CUSTOMER"
    const val SUPPLIER = "SUPPLIER"
    const val BOTH = "BOTH"
}

object BalanceTypes {
    const val DEBIT = "DEBIT"
    const val CREDIT = "CREDIT"
}

object VoucherTypes {
    const val SALES = "SALES"
    const val PURCHASE = "PURCHASE"
    const val SALES_RETURN = "SALES_RETURN"
    const val PURCHASE_RETURN = "PURCHASE_RETURN"
}

object CashFlowTypes {
    const val RECEIPT = "RECEIPT"
    const val PAYMENT = "PAYMENT"
    const val CONTRA_CASH_TO_BANK = "CONTRA_CASH_TO_BANK"
    const val CONTRA_BANK_TO_CASH = "CONTRA_BANK_TO_CASH"
}

object ExpenseTypes {
    const val FIXED = "FIXED"
    const val VARIABLE = "VARIABLE"
}

object AccountTypes {
    const val NONE = "NONE"
    const val CASH = "CASH"
    const val BANK = "BANK"
}

object AdjustmentTypes {
    const val STOCK_IN = "STOCK_IN"
    const val STOCK_OUT = "STOCK_OUT"
    const val DAMAGED = "DAMAGED"
    const val EXPIRED = "EXPIRED"
    const val WASTAGE = "WASTAGE"
    const val PHYSICAL_CORRECTION = "PHYSICAL_CORRECTION"
}

object AdjustmentDirection {
    const val IN = "IN"
    const val OUT = "OUT"
}

@JsonClass(generateAdapter = true)
@Entity(tableName = "company_profile")
data class CompanyProfileEntity(
    @PrimaryKey val id: Int = 1,
    val companyName: String = "Shree Ganesh Traders",
    val businessName: String = "Wholesale & Retail Distribution",
    val address: String = "Plot 42, Johari Bazaar Road, Jaipur, Rajasthan - 302003",
    val mobile: String = "9829012345",
    val gstin: String = "08AABCS1429B1Z5",
    val fssaiNumber: String = "",
    val state: String = "Rajasthan",
    val stateCode: String = "08",
    val activeFinancialYear: String = "2026-27",
    val openingCashBalance: Double = 45000.0,
    val openingBankBalance: Double = 285000.0,
    val updatedAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val invoicePrefix: String = "INV",
    val purchasePrefix: String = "PUR",
    val salesReturnPrefix: String = "SR",
    val purchaseReturnPrefix: String = "PR",
    val receiptPrefix: String = "RCP",
    val paymentPrefix: String = "PAY",
    val fixedExpensePrefix: String = "FEX",
    val variableExpensePrefix: String = "VEX",
    val adjustmentPrefix: String = "ADJ",
    val contraPrefix: String = "CTR",
    val autoNumbering: Boolean = true,
    val gstEnabled: Boolean = true,
    val defaultGstRate: Double = 18.0,
    val defaultSalesTaxInclusive: Boolean = false,
    val stockValuationMethod: String = "Weighted Average",
    val dailyBackupReminder: Boolean = true,
    val lastBackupDateIso: String = "",
    val unitsCsv: String = "PCS,KG,BOX,PACKET,LTR",
    val paymentModesCsv: String = "Cash,UPI,Bank,Credit",
    val fixedExpenseCategoriesCsv: String = "Rent,Salary,Electricity Minimum Charges,Internet,Insurance,Other",
    val variableExpenseCategoriesCsv: String = "Transport,Packaging,Repair,Commission,Loading / Unloading,Other",
    val financialYearsCsv: String = "2024-25,2025-26,2026-27",
    val hasSeededSampleData: Boolean = false
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "parties",
    indices = [Index(value = ["partyCode"], unique = true)]
)
data class PartyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val partyCode: String,
    val name: String,
    val partyType: String, // CUSTOMER, SUPPLIER, BOTH
    val mobile: String = "",
    val gstin: String = "",
    val address: String = "",
    val state: String = "Rajasthan",
    val openingBalance: Double = 0.0,
    val openingBalanceType: String = BalanceTypes.DEBIT, // DEBIT or CREDIT
    val creditLimit: Double = 0.0,
    val notes: String = "",
    val isSample: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "items",
    indices = [Index(value = ["itemCode"], unique = true)]
)
data class ItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemCode: String,
    val name: String,
    val category: String = "General",
    val unit: String = "PCS",
    val hsnCode: String = "",
    val gstRate: Double = 18.0,
    val openingStock: Double = 0.0,
    val openingStockValue: Double = 0.0,
    val purchasePrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val minStockAlert: Double = 5.0,
    val isActive: Boolean = true,
    val isSample: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "vouchers",
    indices = [
        Index(value = ["voucherNumber"], unique = true),
        Index(value = ["dateIso"]),
        Index(value = ["partyId"])
    ]
)
data class VoucherEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val voucherNumber: String,
    val voucherType: String, // SALES, PURCHASE, SALES_RETURN, PURCHASE_RETURN
    val dateIso: String, // YYYY-MM-DD
    val financialYear: String,
    val partyId: Long,
    val referenceVoucherId: Long? = null,
    val referenceVoucherNumber: String = "",
    val isInterState: Boolean = false,
    val taxInclusive: Boolean = false,
    val discountTotal: Double = 0.0,
    val taxableTotal: Double = 0.0,
    val cgstTotal: Double = 0.0,
    val sgstTotal: Double = 0.0,
    val igstTotal: Double = 0.0,
    val grandTotal: Double = 0.0,
    val paidAmount: Double = 0.0,
    val balanceAmount: Double = 0.0,
    val paymentMode: String = "Cash", // Cash, UPI, Bank, Credit, Party Account
    val cashBankAccount: String = AccountTypes.CASH, // NONE, CASH, BANK
    val notes: String = "",
    val isSample: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "voucher_lines",
    foreignKeys = [
        ForeignKey(
            entity = VoucherEntity::class,
            parentColumns = ["id"],
            childColumns = ["voucherId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["voucherId"]), Index(value = ["itemId"])]
)
data class VoucherLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val voucherId: Long = 0,
    val itemId: Long,
    val itemCode: String,
    val itemName: String,
    val hsnCode: String = "",
    val unit: String = "PCS",
    val quantity: Double,
    val rate: Double,
    val discountAmount: Double = 0.0,
    val taxableAmount: Double,
    val gstRate: Double,
    val cgstAmount: Double = 0.0,
    val sgstAmount: Double = 0.0,
    val igstAmount: Double = 0.0,
    val lineTotal: Double
)

data class VoucherWithLines(
    @Embedded val voucher: VoucherEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "voucherId"
    )
    val lines: List<VoucherLineEntity>
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "cash_flow_vouchers",
    indices = [
        Index(value = ["voucherNumber"], unique = true),
        Index(value = ["dateIso"]),
        Index(value = ["partyId"])
    ]
)
data class CashFlowVoucherEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val voucherNumber: String,
    val voucherType: String, // RECEIPT, PAYMENT, CONTRA_CASH_TO_BANK, CONTRA_BANK_TO_CASH
    val dateIso: String,
    val financialYear: String,
    val partyId: Long? = null,
    val referenceVoucherId: Long? = null,
    val amount: Double,
    val paymentMode: String = "Cash",
    val cashBankAccount: String = AccountTypes.CASH, // CASH or BANK
    val referenceNumber: String = "",
    val remarks: String = "",
    val isSample: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "expenses",
    indices = [
        Index(value = ["expenseCode"], unique = true),
        Index(value = ["dateIso"])
    ]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val expenseCode: String,
    val expenseType: String, // FIXED, VARIABLE
    val dateIso: String,
    val financialYear: String,
    val category: String,
    val description: String,
    val baseAmount: Double,
    val gstRate: Double = 0.0,
    val gstAmount: Double = 0.0,
    val totalAmount: Double,
    val paymentMode: String = "Cash",
    val paidFrom: String = AccountTypes.CASH, // CASH or BANK
    val remarks: String = "",
    val isSample: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "stock_adjustments",
    indices = [
        Index(value = ["adjustmentCode"], unique = true),
        Index(value = ["dateIso"]),
        Index(value = ["itemId"])
    ]
)
data class StockAdjustmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val adjustmentCode: String,
    val dateIso: String,
    val financialYear: String,
    val itemId: Long,
    val adjustmentType: String, // STOCK_IN, STOCK_OUT, DAMAGED, EXPIRED, WASTAGE, PHYSICAL_CORRECTION
    val direction: String, // IN or OUT
    val quantity: Double,
    val unitCost: Double = 0.0,
    val reason: String,
    val isSample: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
