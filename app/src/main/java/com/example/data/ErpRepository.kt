package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.WriteBatch
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class ErpRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to access Nexora ERP.")

    private fun currentUserEmail(): String =
        auth.currentUser?.email.orEmpty().take(120)

    private fun tenantRef(tenantId: String) = db.collection("tenants").document(tenantId)

    private fun <T> observeTenantCollection(
        tenantId: String,
        collectionName: String,
        clazz: Class<T>,
        orderByField: String? = null
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "tenants/$tenantId/$collectionName"
        var query: Query = tenantRef(tenantId)
            .collection(collectionName)
            .whereEqualTo("ownerId", uid)
        if (orderByField != null) {
            query = query.orderBy(orderByField, Query.Direction.DESCENDING)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- REALTIME STREAMS ---
    fun observeTenants(): Flow<List<Tenant>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("tenants")
                .whereEqualTo("ownerId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Tenant::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, "tenants")
                    }
                    throw error
                }
        )
    }

    fun observeBranches(tenantId: String): Flow<List<Branch>> =
        observeTenantCollection(tenantId, "branches", Branch::class.java)

    fun observeProducts(tenantId: String): Flow<List<Product>> =
        observeTenantCollection(tenantId, "products", Product::class.java)

    fun observeStockTransactions(tenantId: String): Flow<List<StockTransaction>> =
        observeTenantCollection(tenantId, "stock_transactions", StockTransaction::class.java)

    fun observeInvoices(tenantId: String): Flow<List<Invoice>> =
        observeTenantCollection(tenantId, "invoices", Invoice::class.java)

    fun observePurchases(tenantId: String): Flow<List<Purchase>> =
        observeTenantCollection(tenantId, "purchases", Purchase::class.java)

    fun observeParties(tenantId: String): Flow<List<Party>> =
        observeTenantCollection(tenantId, "parties", Party::class.java)

    fun observeLedgerEntries(tenantId: String): Flow<List<LedgerEntry>> =
        observeTenantCollection(tenantId, "ledger_entries", LedgerEntry::class.java)

    fun observeExpenses(tenantId: String): Flow<List<Expense>> =
        observeTenantCollection(tenantId, "expenses", Expense::class.java)

    fun observeStaff(tenantId: String): Flow<List<StaffMember>> =
        observeTenantCollection(tenantId, "staff", StaffMember::class.java)

    fun observeNotifications(tenantId: String): Flow<List<AppNotification>> =
        observeTenantCollection(tenantId, "notifications", AppNotification::class.java)

    fun observeAuditLogs(tenantId: String): Flow<List<AuditLog>> =
        observeTenantCollection(tenantId, "audit_logs", AuditLog::class.java)

    // --- AUDIT LOG HELPER (APPEND-ONLY) ---
    private fun auditPayload(
        uid: String,
        tenantId: String,
        action: String,
        entityType: String,
        entityId: String,
        severity: String,
        summary: String,
        details: String = "",
        actorRole: String = "BUSINESS_OWNER"
    ): Map<String, Any> = mapOf(
        "ownerId" to uid,
        "tenantId" to tenantId,
        "userId" to uid,
        "userEmail" to currentUserEmail(),
        "actorRole" to actorRole.take(40),
        "action" to action.take(60),
        "entityType" to entityType.take(40),
        "entityId" to entityId.take(128).ifBlank { "system" },
        "severity" to severity.take(16),
        "summary" to summary.take(240),
        "details" to details.take(800),
        "timestamp" to FieldValue.serverTimestamp()
    )

    private fun notificationPayload(
        uid: String,
        tenantId: String,
        alertType: String,
        severity: String,
        title: String,
        message: String,
        productId: String? = null,
        productName: String? = null,
        currentStock: Long? = null,
        minStock: Long? = null
    ): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "ownerId" to uid,
            "tenantId" to tenantId,
            "alertType" to alertType.take(40),
            "severity" to severity.take(16),
            "title" to title.take(100),
            "message" to message.take(400),
            "productId" to productId?.take(128),
            "productName" to productName?.take(120),
            "currentStock" to currentStock,
            "minStock" to minStock,
            "readStatus" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    private fun WriteBatch.addAudit(
        uid: String,
        tenantId: String,
        action: String,
        entityType: String,
        entityId: String,
        severity: String,
        summary: String,
        details: String = ""
    ) {
        val ref = tenantRef(tenantId).collection("audit_logs").document()
        set(ref, auditPayload(uid, tenantId, action, entityType, entityId, severity, summary, details))
    }

    // --- TENANT ONBOARDING ---
    suspend fun createTenant(
        name: String,
        businessType: String,
        city: String,
        state: String,
        phone: String,
        gstin: String,
        invoicePrefix: String,
        defaultGstRate: Double
    ): Result<String> {
        var path = "tenants"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(100)
            require(cleanName.length >= 2) { "Business name must be at least 2 characters." }
            val prefix = invoicePrefix.trim().uppercase().take(10).ifBlank { "NX" }
            val docRef = db.collection("tenants").document()
            val tenantId = docRef.id
            path = docRef.path

            val batch = db.batch()
            val payload = mapOf(
                "ownerId" to uid,
                "name" to cleanName,
                "businessType" to businessType.trim().ifBlank { "Retail" }.take(60),
                "ownerName" to (auth.currentUser?.displayName ?: "Owner").take(80),
                "ownerEmail" to currentUserEmail(),
                "phone" to phone.trim().take(30),
                "city" to city.trim().take(60),
                "state" to state.trim().take(60),
                "gstin" to gstin.trim().uppercase().take(20),
                "currency" to "INR",
                "invoicePrefix" to prefix,
                "defaultGstRate" to defaultGstRate.coerceIn(0.0, 28.0),
                "nextInvoiceSeq" to 1L,
                "plan" to "PRO",
                "status" to "ACTIVE",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(docRef, payload)

            // Default HQ Branch + Main Warehouse
            val hqRef = docRef.collection("branches").document()
            batch.set(
                hqRef,
                mapOf(
                    "ownerId" to uid,
                    "tenantId" to tenantId,
                    "name" to "Headquarters Branch",
                    "code" to "HQ-01",
                    "locationType" to "BRANCH",
                    "address" to listOf(city, state).filter { it.isNotBlank() }.joinToString(", ").take(200),
                    "managerName" to (auth.currentUser?.displayName ?: "Owner").take(80),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val whRef = docRef.collection("branches").document()
            batch.set(
                whRef,
                mapOf(
                    "ownerId" to uid,
                    "tenantId" to tenantId,
                    "name" to "Main Warehouse",
                    "code" to "WH-01",
                    "locationType" to "WAREHOUSE",
                    "address" to listOf(city, state).filter { it.isNotBlank() }.joinToString(", ").take(200),
                    "managerName" to (auth.currentUser?.displayName ?: "Owner").take(80),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.addAudit(
                uid = uid,
                tenantId = tenantId,
                action = "BUSINESS_CREATED",
                entityType = "TENANT",
                entityId = tenantId,
                severity = "INFO",
                summary = "Created business tenant: $cleanName",
                details = "Type=$businessType, Prefix=$prefix, GST=${gstin.ifBlank { "Unregistered" }}"
            )

            batch.commit().await()
            Result.success(tenantId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- BRANCH / WAREHOUSE ---
    suspend fun createBranch(
        tenantId: String,
        name: String,
        code: String,
        locationType: String,
        address: String,
        managerName: String
    ): Result<Unit> {
        val path = "tenants/$tenantId/branches"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.length >= 2) { "Name must be at least 2 characters." }
            val ref = tenantRef(tenantId).collection("branches").document()
            val cleanType = if (locationType == "WAREHOUSE") "WAREHOUSE" else "BRANCH"
            val cleanCode = code.trim().uppercase().ifBlank {
                "${if (cleanType == "WAREHOUSE") "WH" else "BR"}-${(10..99).random()}"
            }.take(24)

            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "ownerId" to uid,
                    "tenantId" to tenantId,
                    "name" to cleanName,
                    "code" to cleanCode,
                    "locationType" to cleanType,
                    "address" to address.trim().take(200),
                    "managerName" to managerName.trim().take(80),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.addAudit(
                uid, tenantId, "${cleanType}_CREATED", cleanType, ref.id, "INFO",
                "Added $cleanType: $cleanName ($cleanCode)", "Manager=$managerName"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- PRODUCT MANAGEMENT ---
    suspend fun createProduct(
        tenantId: String,
        name: String,
        skuInput: String,
        category: String,
        brand: String,
        hsnCode: String,
        purchasePrice: Double,
        sellingPrice: Double,
        mrp: Double,
        gstRate: Double,
        unit: String,
        openingStock: Long,
        minStock: Long,
        rack: String,
        shelf: String,
        warehouseId: String,
        branchId: String
    ): Result<String> {
        val path = "tenants/$tenantId/products"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(120)
            require(cleanName.isNotEmpty()) { "Product name is required." }
            val safeOpening = openingStock.coerceAtLeast(0L)
            val safeMin = minStock.coerceAtLeast(0L)
            val sku = skuInput.trim().uppercase().ifBlank {
                val tag = cleanName.replace(Regex("[^A-Za-z0-9]"), "").uppercase().take(4).ifBlank { "PRD" }
                "$tag-${UUID.randomUUID().toString().take(4).uppercase()}"
            }.take(48)
            val barcode = "890${System.currentTimeMillis().toString().takeLast(9)}"
            val qrPayload = "NXR:$sku"

            val ref = tenantRef(tenantId).collection("products").document()
            val batch = db.batch()
            val payload = mapOf(
                "ownerId" to uid,
                "tenantId" to tenantId,
                "name" to cleanName,
                "sku" to sku,
                "barcode" to barcode,
                "qrPayload" to qrPayload,
                "category" to category.trim().ifBlank { "General" }.take(60),
                "brand" to brand.trim().take(60),
                "hsnCode" to hsnCode.trim().take(20),
                "purchasePrice" to purchasePrice.coerceAtLeast(0.0),
                "sellingPrice" to sellingPrice.coerceAtLeast(0.0),
                "mrp" to mrp.coerceAtLeast(sellingPrice),
                "gstRate" to gstRate.coerceIn(0.0, 28.0),
                "unit" to unit.trim().ifBlank { "pcs" }.take(20),
                "currentStock" to safeOpening,
                "reservedStock" to 0L,
                "minStock" to safeMin,
                "maxStock" to (safeMin * 20).coerceAtLeast(100L),
                "rack" to rack.trim().take(24),
                "shelf" to shelf.trim().take(24),
                "warehouseId" to warehouseId.take(128),
                "branchId" to branchId.take(128),
                "status" to "ACTIVE",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(ref, payload)

            if (safeOpening > 0L) {
                val txRef = tenantRef(tenantId).collection("stock_transactions").document()
                batch.set(
                    txRef,
                    mapOf(
                        "ownerId" to uid,
                        "tenantId" to tenantId,
                        "productId" to ref.id,
                        "productName" to cleanName,
                        "sku" to sku,
                        "warehouseId" to warehouseId.take(128),
                        "branchId" to branchId.take(128),
                        "txType" to "OPENING_STOCK",
                        "previousQty" to 0L,
                        "addedQty" to safeOpening,
                        "reducedQty" to 0L,
                        "newQty" to safeOpening,
                        "referenceId" to "OPENING",
                        "notes" to "Initial opening stock",
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // Trigger immediate alert if created at or below min limit
            if (safeOpening <= safeMin) {
                val isOos = safeOpening == 0L
                val nRef = tenantRef(tenantId).collection("notifications").document()
                batch.set(
                    nRef,
                    notificationPayload(
                        uid = uid,
                        tenantId = tenantId,
                        alertType = if (isOos) "OUT_OF_STOCK" else "LOW_STOCK",
                        severity = if (isOos) "CRITICAL" else "WARNING",
                        title = if (isOos) "Out of Stock: $cleanName" else "Low Stock: $cleanName",
                        message = "Opening stock is $safeOpening ${unit.ifBlank { "pcs" }} (min limit: $safeMin).",
                        productId = ref.id,
                        productName = cleanName,
                        currentStock = safeOpening,
                        minStock = safeMin
                    )
                )
            }

            batch.addAudit(
                uid, tenantId, "PRODUCT_CREATED", "PRODUCT", ref.id, "INFO",
                "Created SKU $sku — $cleanName",
                "Opening=$safeOpening, Min=$safeMin, Buy=₹$purchasePrice, Sell=₹$sellingPrice, Barcode=$barcode"
            )
            batch.commit().await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(tenantId: String, product: Product): Result<Unit> {
        val path = "tenants/$tenantId/products/${product.id}"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            batch.delete(tenantRef(tenantId).collection("products").document(product.id))
            batch.addAudit(
                uid, tenantId, "PRODUCT_DELETED", "PRODUCT", product.id, "CRITICAL",
                "Deleted product ${product.sku} (${product.name})",
                "Previous stock=${product.currentStock}, Sell=₹${product.sellingPrice}"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- ATOMIC STOCK ADJUSTMENT + AUTOMATED LOW-STOCK ALERT + AUDIT LOG ---
    suspend fun adjustStock(
        tenantId: String,
        productId: String,
        txType: String,
        deltaQty: Long,
        notes: String
    ): Result<String?> {
        val path = "tenants/$tenantId/products/$productId"
        return try {
            val uid = requireUserId()
            require(deltaQty != 0L) { "Adjustment quantity must not be zero." }
            val prodRef = tenantRef(tenantId).collection("products").document(productId)
            val txRef = tenantRef(tenantId).collection("stock_transactions").document()
            val auditRef = tenantRef(tenantId).collection("audit_logs").document()
            val notifRef = tenantRef(tenantId).collection("notifications").document()

            val alertMessage: String? = db.runTransaction { txn ->
                val snap = txn.get(prodRef)
                val prevQty = snap.getLong("currentStock") ?: 0L
                val minStock = snap.getLong("minStock") ?: 0L
                val productName = snap.getString("name").orEmpty()
                val sku = snap.getString("sku").orEmpty()
                val unit = snap.getString("unit") ?: "pcs"
                val whId = snap.getString("warehouseId").orEmpty()
                val brId = snap.getString("branchId").orEmpty()

                val newQty = prevQty + deltaQty
                if (newQty < 0L) {
                    throw IllegalStateException("Insufficient stock ($prevQty $unit available).")
                }

                txn.update(
                    prodRef,
                    mapOf(
                        "currentStock" to newQty,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val added = if (deltaQty > 0L) deltaQty else 0L
                val reduced = if (deltaQty < 0L) -deltaQty else 0L

                txn.set(
                    txRef,
                    mapOf(
                        "ownerId" to uid,
                        "tenantId" to tenantId,
                        "productId" to productId,
                        "productName" to productName,
                        "sku" to sku,
                        "warehouseId" to whId,
                        "branchId" to brId,
                        "txType" to txType.take(40),
                        "previousQty" to prevQty,
                        "addedQty" to added,
                        "reducedQty" to reduced,
                        "newQty" to newQty,
                        "referenceId" to txType.take(40),
                        "notes" to notes.trim().take(300),
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                val sev = when {
                    newQty == 0L -> "CRITICAL"
                    newQty <= minStock -> "WARNING"
                    else -> "INFO"
                }

                txn.set(
                    auditRef,
                    auditPayload(
                        uid = uid,
                        tenantId = tenantId,
                        action = "STOCK_ADJUSTMENT",
                        entityType = "PRODUCT",
                        entityId = productId,
                        severity = sev,
                        summary = "$txType on $sku: $prevQty → $newQty $unit",
                        details = "Delta=$deltaQty, MinLimit=$minStock, Notes=${notes.trim().ifBlank { "Manual adjustment" }}"
                    )
                )

                // Automated stock alert trigger on deductions reaching min stock limit
                if (deltaQty < 0L && newQty <= minStock) {
                    val isOos = newQty == 0L
                    val title = if (isOos) "Out of Stock: $productName" else "Low Stock: $productName"
                    val msg = "Stock reached $newQty $unit (min limit: $minStock) after $txType."
                    txn.set(
                        notifRef,
                        notificationPayload(
                            uid = uid,
                            tenantId = tenantId,
                            alertType = if (isOos) "OUT_OF_STOCK" else "LOW_STOCK",
                            severity = if (isOos) "CRITICAL" else "WARNING",
                            title = title,
                            message = msg,
                            productId = productId,
                            productName = productName,
                            currentStock = newQty,
                            minStock = minStock
                        )
                    )
                    title
                } else {
                    null
                }
            }.await()

            Result.success(alertMessage)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- ATOMIC POS SALE CHECKOUT (DEDUCT STOCK + AUTO ALERTS + LEDGER + AUDIT) ---
    suspend fun completePosSale(
        tenant: Tenant,
        cart: List<CartItem>,
        customerName: String,
        customerPhone: String,
        customerGstin: String,
        paymentMode: String,
        discountAmount: Double,
        amountPaid: Double,
        interState: Boolean,
        branchId: String
    ): Result<Pair<Invoice, List<String>>> {
        val path = "tenants/${tenant.id}/invoices"
        return try {
            val uid = requireUserId()
            require(cart.isNotEmpty()) { "Cart is empty." }

            val subtotal = cart.sumOf { it.lineSubtotal }
            val safeDiscount = discountAmount.coerceIn(0.0, subtotal)
            val taxableFactor = if (subtotal > 0.0) (subtotal - safeDiscount) / subtotal else 1.0
            val taxAmount = cart.sumOf { it.lineTax * taxableFactor }
            val cgst = if (interState) 0.0 else taxAmount / 2.0
            val sgst = if (interState) 0.0 else taxAmount / 2.0
            val igst = if (interState) taxAmount else 0.0
            val grandTotal = (subtotal - safeDiscount + taxAmount).coerceAtLeast(0.0)
            val paid = amountPaid.coerceIn(0.0, grandTotal)
            val balance = (grandTotal - paid).coerceAtLeast(0.0)
            val paymentStatus = when {
                balance <= 0.01 -> "PAID"
                paid > 0.0 -> "PARTIAL"
                else -> "UNPAID"
            }

            val itemsSummary = cart.joinToString(", ") {
                "${it.product.name} ×${it.quantity}"
            }.take(600)

            val tRef = tenantRef(tenant.id)
            val invRef = tRef.collection("invoices").document()
            val ledgerRef = tRef.collection("ledger_entries").document()
            val saleAuditRef = tRef.collection("audit_logs").document()
            val finAuditRef = tRef.collection("audit_logs").document()

            val result = db.runTransaction { txn ->
                val tenantSnap = txn.get(tRef)
                val seq = tenantSnap.getLong("nextInvoiceSeq") ?: 1L
                val prefix = tenantSnap.getString("invoicePrefix") ?: "NX"
                val invoiceNumber = "$prefix-${seq.toString().padStart(5, '0')}"

                // First read ALL product snapshots before any writes (Firestore transaction rule)
                val productSnaps = cart.map { item ->
                    item to txn.get(tRef.collection("products").document(item.product.id))
                }

                val triggeredAlerts = mutableListOf<String>()

                txn.update(
                    tRef,
                    mapOf(
                        "nextInvoiceSeq" to seq + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                // Deduct each SKU atomically and emit automated low-stock alerts
                productSnaps.forEach { (item, snap) ->
                    val prevQty = snap.getLong("currentStock") ?: 0L
                    val minStock = snap.getLong("minStock") ?: 0L
                    val unit = snap.getString("unit") ?: "pcs"
                    val newQty = prevQty - item.quantity
                    if (newQty < 0L) {
                        throw IllegalStateException("Insufficient stock for ${item.product.name} ($prevQty left).")
                    }
                    txn.update(
                        snap.reference,
                        mapOf(
                            "currentStock" to newQty,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    val txRef = tRef.collection("stock_transactions").document()
                    txn.set(
                        txRef,
                        mapOf(
                            "ownerId" to uid,
                            "tenantId" to tenant.id,
                            "productId" to item.product.id,
                            "productName" to item.product.name,
                            "sku" to item.product.sku,
                            "warehouseId" to item.product.warehouseId,
                            "branchId" to branchId,
                            "txType" to "SALE_DEDUCTION",
                            "previousQty" to prevQty,
                            "addedQty" to 0L,
                            "reducedQty" to item.quantity.toLong(),
                            "newQty" to newQty,
                            "referenceId" to invoiceNumber,
                            "notes" to "POS sale to $customerName",
                            "userId" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )

                    if (newQty <= minStock) {
                        val isOos = newQty == 0L
                        val alertTitle = if (isOos) "Out of Stock: ${item.product.name}" else "Low Stock: ${item.product.name}"
                        val nRef = tRef.collection("notifications").document()
                        txn.set(
                            nRef,
                            notificationPayload(
                                uid = uid,
                                tenantId = tenant.id,
                                alertType = if (isOos) "OUT_OF_STOCK" else "LOW_STOCK",
                                severity = if (isOos) "CRITICAL" else "WARNING",
                                title = alertTitle,
                                message = "Reached $newQty $unit (min: $minStock) after invoice $invoiceNumber.",
                                productId = item.product.id,
                                productName = item.product.name,
                                currentStock = newQty,
                                minStock = minStock
                            )
                        )
                        triggeredAlerts.add(alertTitle)
                    }
                }

                // Save invoice
                val invPayload = mapOf(
                    "ownerId" to uid,
                    "tenantId" to tenant.id,
                    "invoiceNumber" to invoiceNumber,
                    "customerName" to customerName.trim().ifBlank { "Walk-in Customer" }.take(100),
                    "customerPhone" to customerPhone.trim().take(30),
                    "customerGstin" to customerGstin.trim().uppercase().take(20),
                    "branchId" to branchId.take(128),
                    "paymentMode" to paymentMode.take(30),
                    "paymentStatus" to paymentStatus,
                    "interState" to interState,
                    "subtotal" to subtotal,
                    "discountAmount" to safeDiscount,
                    "taxAmount" to taxAmount,
                    "cgstAmount" to cgst,
                    "sgstAmount" to sgst,
                    "igstAmount" to igst,
                    "grandTotal" to grandTotal,
                    "amountPaid" to paid,
                    "balanceDue" to balance,
                    "itemsSummary" to itemsSummary,
                    "itemCount" to cart.sumOf { it.quantity.toLong() },
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                txn.set(invRef, invPayload)

                // Double-entry accounting posting
                if (grandTotal > 0.0) {
                    val debitAccount = when (paymentStatus) {
                        "UNPAID" -> "Accounts Receivable"
                        else -> if (paymentMode == "CASH") "Cash in Hand" else "Bank / $paymentMode"
                    }
                    txn.set(
                        ledgerRef,
                        mapOf(
                            "ownerId" to uid,
                            "tenantId" to tenant.id,
                            "entryNumber" to "JRN-$invoiceNumber",
                            "accountDebit" to debitAccount,
                            "accountCredit" to "Sales Revenue",
                            "amount" to grandTotal,
                            "referenceType" to "SALE",
                            "referenceId" to invoiceNumber,
                            "narration" to "Invoice $invoiceNumber ($customerName)",
                            "userId" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    txn.set(
                        finAuditRef,
                        auditPayload(
                            uid, tenant.id, "FINANCIAL_POSTING", "LEDGER", ledgerRef.id, "INFO",
                            "Posted $debitAccount Dr / Sales Cr ₹${"%.2f".format(grandTotal)}",
                            "Ref=$invoiceNumber, Mode=$paymentMode"
                        )
                    )
                }

                // Audit log for POS sale
                txn.set(
                    saleAuditRef,
                    auditPayload(
                        uid, tenant.id, "SALE_CREATED", "INVOICE", invRef.id, "INFO",
                        "Invoice $invoiceNumber billed ₹${"%.2f".format(grandTotal)} ($paymentStatus)",
                        "Customer=$customerName, Items=${cart.size}, AlertsTriggered=${triggeredAlerts.size}"
                    )
                )

                val savedInvoice = Invoice(
                    id = invRef.id,
                    ownerId = uid,
                    tenantId = tenant.id,
                    invoiceNumber = invoiceNumber,
                    customerName = customerName.ifBlank { "Walk-in Customer" },
                    customerPhone = customerPhone,
                    customerGstin = customerGstin,
                    branchId = branchId,
                    paymentMode = paymentMode,
                    paymentStatus = paymentStatus,
                    interState = interState,
                    subtotal = subtotal,
                    discountAmount = safeDiscount,
                    taxAmount = taxAmount,
                    cgstAmount = cgst,
                    sgstAmount = sgst,
                    igstAmount = igst,
                    grandTotal = grandTotal,
                    amountPaid = paid,
                    balanceDue = balance,
                    itemsSummary = itemsSummary,
                    itemCount = cart.sumOf { it.quantity.toLong() },
                    userId = uid
                )
                savedInvoice to triggeredAlerts
            }.await()

            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- DELETE INVOICE (AUDITED) ---
    suspend fun deleteInvoice(tenantId: String, invoice: Invoice): Result<Unit> {
        val path = "tenants/$tenantId/invoices/${invoice.id}"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            batch.delete(tenantRef(tenantId).collection("invoices").document(invoice.id))
            val nRef = tenantRef(tenantId).collection("notifications").document()
            batch.set(
                nRef,
                notificationPayload(
                    uid, tenantId, "INVOICE_DELETED", "CRITICAL",
                    "Invoice Deleted: ${invoice.invoiceNumber}",
                    "Invoice for ${invoice.customerName} (₹${"%.2f".format(invoice.grandTotal)}) was deleted."
                )
            )
            batch.addAudit(
                uid, tenantId, "INVOICE_DELETED", "INVOICE", invoice.id, "CRITICAL",
                "Deleted invoice ${invoice.invoiceNumber} (₹${"%.2f".format(invoice.grandTotal)})",
                "Customer=${invoice.customerName}, Status=${invoice.paymentStatus}, Items=${invoice.itemsSummary}"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- PURCHASES ---
    suspend fun createAndReceivePurchase(
        tenantId: String,
        supplierName: String,
        product: Product,
        quantity: Long,
        unitCost: Double,
        gstRate: Double,
        freight: Double,
        receiveImmediately: Boolean
    ): Result<Unit> {
        val path = "tenants/$tenantId/purchases"
        return try {
            val uid = requireUserId()
            require(quantity > 0L) { "Quantity must be greater than zero." }
            val poNumber = "PO-${System.currentTimeMillis().toString().takeLast(6)}"
            val baseTotal = quantity * unitCost
            val totalAmount = baseTotal + (baseTotal * gstRate / 100.0) + freight
            val tRef = tenantRef(tenantId)
            val poRef = tRef.collection("purchases").document()
            val auditRef = tRef.collection("audit_logs").document()

            db.runTransaction { txn ->
                val prodRef = tRef.collection("products").document(product.id)
                val prodSnap = if (receiveImmediately) txn.get(prodRef) else null

                txn.set(
                    poRef,
                    mapOf(
                        "ownerId" to uid,
                        "tenantId" to tenantId,
                        "poNumber" to poNumber,
                        "supplierName" to supplierName.trim().ifBlank { "Supplier" }.take(100),
                        "productId" to product.id,
                        "productName" to product.name,
                        "warehouseId" to product.warehouseId,
                        "quantity" to quantity,
                        "unitCost" to unitCost.coerceAtLeast(0.0),
                        "gstRate" to gstRate.coerceIn(0.0, 28.0),
                        "freight" to freight.coerceAtLeast(0.0),
                        "totalAmount" to totalAmount,
                        "amountPaid" to if (receiveImmediately) totalAmount else 0.0,
                        "status" to if (receiveImmediately) "RECEIVED" else "ORDERED",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                if (receiveImmediately && prodSnap != null) {
                    val prevQty = prodSnap.getLong("currentStock") ?: 0L
                    val newQty = prevQty + quantity
                    txn.update(
                        prodRef,
                        mapOf("currentStock" to newQty, "updatedAt" to FieldValue.serverTimestamp())
                    )
                    val txRef = tRef.collection("stock_transactions").document()
                    txn.set(
                        txRef,
                        mapOf(
                            "ownerId" to uid,
                            "tenantId" to tenantId,
                            "productId" to product.id,
                            "productName" to product.name,
                            "sku" to product.sku,
                            "warehouseId" to product.warehouseId,
                            "branchId" to product.branchId,
                            "txType" to "PURCHASE_RECEIVING",
                            "previousQty" to prevQty,
                            "addedQty" to quantity,
                            "reducedQty" to 0L,
                            "newQty" to newQty,
                            "referenceId" to poNumber,
                            "notes" to "Received from $supplierName",
                            "userId" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    val ledRef = tRef.collection("ledger_entries").document()
                    txn.set(
                        ledRef,
                        mapOf(
                            "ownerId" to uid,
                            "tenantId" to tenantId,
                            "entryNumber" to "JRN-$poNumber",
                            "accountDebit" to "Inventory Asset",
                            "accountCredit" to "Accounts Payable / Bank",
                            "amount" to totalAmount,
                            "referenceType" to "PURCHASE",
                            "referenceId" to poNumber,
                            "narration" to "Purchase $poNumber — ${product.name}",
                            "userId" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                txn.set(
                    auditRef,
                    auditPayload(
                        uid, tenantId,
                        if (receiveImmediately) "PURCHASE_RECEIVED" else "PURCHASE_ORDERED",
                        "PURCHASE", poRef.id, "INFO",
                        "$poNumber: $quantity × ${product.name} (₹${"%.2f".format(totalAmount)})",
                        "Supplier=$supplierName, Status=${if (receiveImmediately) "RECEIVED" else "ORDERED"}"
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- CUSTOMERS & SUPPLIERS ---
    suspend fun createParty(
        tenantId: String,
        partyType: String,
        name: String,
        company: String,
        phone: String,
        email: String,
        gstin: String,
        balance: Double
    ): Result<Unit> {
        val path = "tenants/$tenantId/parties"
        return try {
            val uid = requireUserId()
            val ref = tenantRef(tenantId).collection("parties").document()
            val type = if (partyType == "SUPPLIER") "SUPPLIER" else "CUSTOMER"
            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "ownerId" to uid,
                    "tenantId" to tenantId,
                    "partyType" to type,
                    "name" to name.trim().take(100),
                    "company" to company.trim().take(100),
                    "phone" to phone.trim().take(30),
                    "email" to email.trim().take(120),
                    "gstin" to gstin.trim().uppercase().take(20),
                    "address" to "",
                    "balance" to balance,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.addAudit(
                uid, tenantId, "${type}_CREATED", "PARTY", ref.id, "INFO",
                "Added $type: ${name.trim()}", "OpeningBalance=₹$balance, Phone=$phone"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- DOUBLE-ENTRY ACCOUNTING JOURNAL POSTING (AUDITED) ---
    suspend fun postLedgerEntry(
        tenantId: String,
        accountDebit: String,
        accountCredit: String,
        amount: Double,
        narration: String
    ): Result<Unit> {
        val path = "tenants/$tenantId/ledger_entries"
        return try {
            val uid = requireUserId()
            require(amount > 0.0) { "Amount must be greater than zero." }
            val entryNumber = "JRN-${System.currentTimeMillis().toString().takeLast(6)}"
            val ref = tenantRef(tenantId).collection("ledger_entries").document()
            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "ownerId" to uid,
                    "tenantId" to tenantId,
                    "entryNumber" to entryNumber,
                    "accountDebit" to accountDebit.trim().take(80),
                    "accountCredit" to accountCredit.trim().take(80),
                    "amount" to amount,
                    "referenceType" to "MANUAL_JOURNAL",
                    "referenceId" to entryNumber,
                    "narration" to narration.trim().take(300),
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.addAudit(
                uid, tenantId, "FINANCIAL_POSTING", "LEDGER", ref.id, "WARNING",
                "Manual journal $entryNumber: $accountDebit Dr / $accountCredit Cr ₹${"%.2f".format(amount)}",
                "Narration=$narration"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- EXPENSES ---
    suspend fun createExpense(
        tenantId: String,
        category: String,
        description: String,
        amount: Double,
        paymentMethod: String
    ): Result<Unit> {
        val path = "tenants/$tenantId/expenses"
        return try {
            val uid = requireUserId()
            require(amount > 0.0) { "Expense amount must be positive." }
            val ref = tenantRef(tenantId).collection("expenses").document()
            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "ownerId" to uid,
                    "tenantId" to tenantId,
                    "category" to category.trim().take(60),
                    "description" to description.trim().take(200),
                    "amount" to amount,
                    "paymentMethod" to paymentMethod.trim().take(30),
                    "status" to "DRAFT",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.addAudit(
                uid, tenantId, "EXPENSE_CREATED", "EXPENSE", ref.id, "INFO",
                "Draft expense: $category ₹${"%.2f".format(amount)}", description
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun approveExpense(tenantId: String, expense: Expense): Result<Unit> {
        val path = "tenants/$tenantId/expenses/${expense.id}"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            batch.update(
                tenantRef(tenantId).collection("expenses").document(expense.id),
                mapOf("status" to "APPROVED", "updatedAt" to FieldValue.serverTimestamp())
            )
            val ledRef = tenantRef(tenantId).collection("ledger_entries").document()
            batch.set(
                ledRef,
                mapOf(
                    "ownerId" to uid,
                    "tenantId" to tenantId,
                    "entryNumber" to "EXP-${System.currentTimeMillis().toString().takeLast(6)}",
                    "accountDebit" to "Expense: ${expense.category}",
                    "accountCredit" to "Cash / ${expense.paymentMethod}",
                    "amount" to expense.amount,
                    "referenceType" to "EXPENSE",
                    "referenceId" to expense.id,
                    "narration" to expense.description,
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.addAudit(
                uid, tenantId, "EXPENSE_APPROVED", "EXPENSE", expense.id, "INFO",
                "Approved expense ₹${"%.2f".format(expense.amount)} (${expense.category})",
                "Posted to double-entry ledger"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- STAFF & PERMISSION CHANGES (STRICTLY AUDITED) ---
    suspend fun createStaff(
        tenantId: String,
        name: String,
        email: String,
        role: String,
        permissions: List<String>
    ): Result<Unit> {
        val path = "tenants/$tenantId/staff"
        return try {
            val uid = requireUserId()
            val ref = tenantRef(tenantId).collection("staff").document()
            val permStr = permissions.distinct().joinToString(",").take(200)
            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "ownerId" to uid,
                    "tenantId" to tenantId,
                    "name" to name.trim().take(80),
                    "email" to email.trim().take(120),
                    "role" to role.trim().take(40),
                    "permissions" to permStr,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.addAudit(
                uid, tenantId, "PERMISSION_CHANGE", "STAFF", ref.id, "WARNING",
                "Invited staff ${name.trim()} as $role",
                "Email=$email, Permissions=[$permStr]"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStaffPermissions(
        tenantId: String,
        staff: StaffMember,
        newRole: String,
        newPermissions: List<String>,
        newActive: Boolean
    ): Result<Unit> {
        val path = "tenants/$tenantId/staff/${staff.id}"
        return try {
            val uid = requireUserId()
            val permStr = newPermissions.distinct().joinToString(",").take(200)
            val batch = db.batch()
            batch.update(
                tenantRef(tenantId).collection("staff").document(staff.id),
                mapOf(
                    "role" to newRole.take(40),
                    "permissions" to permStr,
                    "active" to newActive,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val nRef = tenantRef(tenantId).collection("notifications").document()
            batch.set(
                nRef,
                notificationPayload(
                    uid, tenantId, "PERMISSION_CHANGE", "WARNING",
                    "Permissions Updated: ${staff.name}",
                    "Role: ${staff.role} → $newRole | Active: $newActive"
                )
            )
            batch.addAudit(
                uid, tenantId, "PERMISSION_CHANGE", "STAFF", staff.id, "CRITICAL",
                "Updated permissions for ${staff.name} (${staff.role} → $newRole)",
                "Old=[${staff.permissions}] New=[$permStr], Active=${staff.active}→$newActive"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- AUTOMATED STOCK ALERTS & NOTIFICATIONS ---
    suspend fun markNotificationRead(tenantId: String, notificationId: String): Result<Unit> {
        val path = "tenants/$tenantId/notifications/$notificationId"
        return try {
            requireUserId()
            tenantRef(tenantId).collection("notifications").document(notificationId)
                .update(mapOf("readStatus" to true, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(tenantId: String, unreadIds: List<String>): Result<Unit> {
        val path = "tenants/$tenantId/notifications"
        return try {
            requireUserId()
            if (unreadIds.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            unreadIds.take(400).forEach { id ->
                batch.update(
                    tenantRef(tenantId).collection("notifications").document(id),
                    mapOf("readStatus" to true, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** Scans all products and triggers in-app notifications for every SKU at/below minimum stock. */
    suspend fun runLowStockThresholdScan(tenantId: String, products: List<Product>): Result<Int> {
        val path = "tenants/$tenantId/notifications"
        return try {
            val uid = requireUserId()
            val breached = products.filter { it.currentStock <= it.minStock }
            val batch = db.batch()
            breached.take(200).forEach { p ->
                val isOos = p.currentStock <= 0L
                val nRef = tenantRef(tenantId).collection("notifications").document()
                batch.set(
                    nRef,
                    notificationPayload(
                        uid = uid,
                        tenantId = tenantId,
                        alertType = if (isOos) "OUT_OF_STOCK" else "LOW_STOCK",
                        severity = if (isOos) "CRITICAL" else "WARNING",
                        title = if (isOos) "Out of Stock: ${p.name}" else "Low Stock: ${p.name}",
                        message = "Threshold scan found ${p.currentStock} ${p.unit} remaining (min: ${p.minStock}).",
                        productId = p.id,
                        productName = p.name,
                        currentStock = p.currentStock,
                        minStock = p.minStock
                    )
                )
            }
            batch.addAudit(
                uid, tenantId, "STOCK_ALERT_SCAN", "INVENTORY", "threshold_scan",
                if (breached.isNotEmpty()) "WARNING" else "INFO",
                "Low-stock threshold scan flagged ${breached.size} SKU(s)",
                "Scanned=${products.size}, Breached=${breached.size}"
            )
            batch.commit().await()
            Result.success(breached.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
