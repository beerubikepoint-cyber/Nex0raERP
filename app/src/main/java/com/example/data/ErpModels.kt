package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String) : AiUiState
    data class Success(val text: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

@Keep
@IgnoreExtraProperties
data class Tenant(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val businessType: String = "Retail",
    val ownerName: String = "",
    val ownerEmail: String = "",
    val phone: String = "",
    val address: String = "",
    val city: String = "",
    val state: String = "",
    val pinCode: String = "",
    val gstin: String = "",
    val currency: String = "INR",
    val invoicePrefix: String = "NX",
    val defaultGstRate: Double = 18.0,
    val nextInvoiceSeq: Long = 1L,
    val plan: String = "PRO",
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Branch(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val tenantId: String = "",
    val name: String = "",
    val code: String = "",
    val locationType: String = "BRANCH",
    val address: String = "",
    val managerName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val tenantId: String = "",
    val name: String = "",
    val sku: String = "",
    val barcode: String = "",
    val qrPayload: String = "",
    val category: String = "General",
    val brand: String = "",
    val hsnCode: String = "",
    val purchasePrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val mrp: Double = 0.0,
    val gstRate: Double = 18.0,
    val unit: String = "pcs",
    val currentStock: Long = 0L,
    val reservedStock: Long = 0L,
    val minStock: Long = 5L,
    val maxStock: Long = 200L,
    val rack: String = "",
    val shelf: String = "",
    val warehouseId: String = "",
    val branchId: String = "",
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val availableStock: Long get() = (currentStock - reservedStock).coerceAtLeast(0L)
    val lowStockFlag: Boolean get() = currentStock in 1..minStock
    val outOfStockFlag: Boolean get() = currentStock <= 0L
}

@Keep
@IgnoreExtraProperties
data class StockTransaction(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val tenantId: String = "",
    val productId: String = "",
    val productName: String = "",
    val sku: String = "",
    val warehouseId: String = "",
    val branchId: String = "",
    val txType: String = "ADJUSTMENT",
    val previousQty: Long = 0L,
    val addedQty: Long = 0L,
    val reducedQty: Long = 0L,
    val newQty: Long = 0L,
    val referenceId: String = "",
    val notes: String = "",
    val userId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Invoice(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val tenantId: String = "",
    val invoiceNumber: String = "",
    val customerId: String = "",
    val customerName: String = "Walk-in Customer",
    val customerPhone: String = "",
    val customerGstin: String = "",
    val branchId: String = "",
    val paymentMode: String = "UPI",
    val paymentStatus: String = "PAID",
    val interState: Boolean = false,
    val subtotal: Double = 0.0,
    val discountAmount: Double = 0.0,
    val taxAmount: Double = 0.0,
    val cgstAmount: Double = 0.0,
    val sgstAmount: Double = 0.0,
    val igstAmount: Double = 0.0,
    val grandTotal: Double = 0.0,
    val amountPaid: Double = 0.0,
    val balanceDue: Double = 0.0,
    val itemsSummary: String = "",
    val itemCount: Long = 0L,
    val userId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Purchase(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val tenantId: String = "",
    val poNumber: String = "",
    val supplierName: String = "",
    val productId: String = "",
    val productName: String = "",
    val warehouseId: String = "",
    val quantity: Long = 0L,
    val unitCost: Double = 0.0,
    val gstRate: Double = 18.0,
    val freight: Double = 0.0,
    val totalAmount: Double = 0.0,
    val amountPaid: Double = 0.0,
    val status: String = "ORDERED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Party(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val tenantId: String = "",
    val partyType: String = "CUSTOMER",
    val name: String = "",
    val company: String = "",
    val phone: String = "",
    val email: String = "",
    val gstin: String = "",
    val address: String = "",
    val balance: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LedgerEntry(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val tenantId: String = "",
    val entryNumber: String = "",
    val accountDebit: String = "",
    val accountCredit: String = "",
    val amount: Double = 0.0,
    val referenceType: String = "JOURNAL",
    val referenceId: String = "",
    val narration: String = "",
    val userId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val tenantId: String = "",
    val category: String = "Operations",
    val description: String = "",
    val amount: Double = 0.0,
    val paymentMethod: String = "UPI",
    val branchId: String = "",
    val status: String = "DRAFT",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StaffMember(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val tenantId: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = "CASHIER",
    val permissions: String = "VIEW,CREATE,PRINT",
    val active: Boolean = true,
    val branchId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val tenantId: String = "",
    val alertType: String = "LOW_STOCK",
    val severity: String = "WARNING",
    val title: String = "",
    val message: String = "",
    val productId: String = "",
    val productName: String = "",
    val currentStock: Long = 0L,
    val minStock: Long = 0L,
    val readStatus: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val tenantId: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val actorRole: String = "BUSINESS_OWNER",
    val action: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val severity: String = "INFO",
    val summary: String = "",
    val details: String = "",
    @ServerTimestamp val timestamp: Timestamp? = null
)

data class CartItem(
    val product: Product,
    val quantity: Int = 1,
    val unitPrice: Double = product.sellingPrice,
    val discountPercent: Double = 0.0
) {
    val lineSubtotal: Double get() = (unitPrice * quantity) * (1.0 - discountPercent / 100.0)
    val lineTax: Double get() = lineSubtotal * (product.gstRate / 100.0)
    val lineTotal: Double get() = lineSubtotal + lineTax
}

enum class AppRole(val label: String) {
    BUSINESS_OWNER("Business Owner"),
    BRANCH_MANAGER("Branch Manager"),
    INVENTORY_MANAGER("Inventory Manager"),
    CASHIER("Cashier"),
    ACCOUNTANT("Accountant"),
    WAREHOUSE_STAFF("Warehouse Staff"),
    PURCHASE_MANAGER("Purchase Manager"),
    SALES_STAFF("Sales Staff")
}

val ALL_PERMISSIONS = listOf(
    "VIEW", "CREATE", "EDIT", "DELETE", "APPROVE", "EXPORT", "PRINT", "PAYMENTS"
)
