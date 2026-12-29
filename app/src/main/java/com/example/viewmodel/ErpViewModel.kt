package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiUiState
import com.example.data.AppNotification
import com.example.data.AuditLog
import com.example.data.Branch
import com.example.data.CartItem
import com.example.data.ErpRepository
import com.example.data.Expense
import com.example.data.GeminiAiService
import com.example.data.Invoice
import com.example.data.LedgerEntry
import com.example.data.Party
import com.example.data.Product
import com.example.data.Purchase
import com.example.data.StaffMember
import com.example.data.StockTransaction
import com.example.data.Tenant
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ErpViewModel(
    private val repository: ErpRepository,
    private val aiService: GeminiAiService = GeminiAiService()
) : ViewModel() {

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _selectedTenantId = MutableStateFlow<String?>(null)
    val selectedTenantId: StateFlow<String?> = _selectedTenantId.asStateFlow()

    private val _selectedBranchId = MutableStateFlow<String>("")
    val selectedBranchId: StateFlow<String> = _selectedBranchId.asStateFlow()

    private val _cart = MutableStateFlow<List<CartItem>>(emptyList())
    val cart: StateFlow<List<CartItem>> = _cart.asStateFlow()

    private val _aiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    private val _scanHistory = MutableStateFlow<List<String>>(emptyList())
    val scanHistory: StateFlow<List<String>> = _scanHistory.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _lastCreatedInvoice = MutableStateFlow<Invoice?>(null)
    val lastCreatedInvoice: StateFlow<Invoice?> = _lastCreatedInvoice.asStateFlow()

    // Two-tier safe Flow error unwrapping
    private fun <T> Flow<List<T>>.toSafeListState(fallbackMsg: String): StateFlow<UiState<List<T>>> =
        this.map<List<T>, UiState<List<T>>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(UiState.Error((fsErr ?: error).message ?: fallbackMsg))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private fun <T> Flow<List<T>>.toSafeList(default: List<T> = emptyList()): StateFlow<List<T>> =
        this.catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(default)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = default
        )

    val tenantsState: StateFlow<UiState<List<Tenant>>> =
        repository.observeTenants()
            .map { list ->
                if (_selectedTenantId.value == null && list.isNotEmpty()) {
                    _selectedTenantId.value = list.first().id
                } else if (_selectedTenantId.value != null && list.none { it.id == _selectedTenantId.value }) {
                    _selectedTenantId.value = list.firstOrNull()?.id
                }
                list
            }
            .toSafeListState("Failed to load businesses.")

    val tenants: StateFlow<List<Tenant>> =
        tenantsState.map { (it as? UiState.Success)?.data.orEmpty() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeTenant: StateFlow<Tenant?> =
        selectedTenantId.flatMapLatest { id ->
            tenants.map { list -> list.firstOrNull { it.id == id } ?: list.firstOrNull() }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private fun <T> tenantStream(block: (String) -> Flow<List<T>>): StateFlow<List<T>> =
        selectedTenantId.flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList()) else block(id)
        }.toSafeList()

    val branches: StateFlow<List<Branch>> = tenantStream { repository.observeBranches(it) }
    val products: StateFlow<List<Product>> = tenantStream { repository.observeProducts(it) }
    val stockTransactions: StateFlow<List<StockTransaction>> =
        tenantStream { repository.observeStockTransactions(it) }
            .map { list -> list.sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val invoices: StateFlow<List<Invoice>> =
        tenantStream { repository.observeInvoices(it) }
            .map { list -> list.sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val purchases: StateFlow<List<Purchase>> =
        tenantStream { repository.observePurchases(it) }
            .map { list -> list.sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val parties: StateFlow<List<Party>> = tenantStream { repository.observeParties(it) }

    val ledgerEntries: StateFlow<List<LedgerEntry>> =
        tenantStream { repository.observeLedgerEntries(it) }
            .map { list -> list.sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val expenses: StateFlow<List<Expense>> =
        tenantStream { repository.observeExpenses(it) }
            .map { list -> list.sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val staff: StateFlow<List<StaffMember>> = tenantStream { repository.observeStaff(it) }

    val notifications: StateFlow<List<AppNotification>> =
        tenantStream { repository.observeNotifications(it) }
            .map { list -> list.sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val auditLogs: StateFlow<List<AuditLog>> =
        tenantStream { repository.observeAuditLogs(it) }
            .map { list -> list.sortedByDescending { it.timestamp?.seconds ?: Long.MAX_VALUE } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private fun emitMsg(msg: String) {
        _messages.tryEmit(msg)
    }

    fun selectTenant(tenantId: String) {
        _selectedTenantId.value = tenantId
        _cart.value = emptyList()
        _selectedBranchId.value = ""
        _aiState.value = AiUiState.Idle
    }

    fun selectBranch(branchId: String) {
        _selectedBranchId.value = branchId
    }

    fun clearLastInvoice() {
        _lastCreatedInvoice.value = null
    }

    // --- TENANT / BRANCH ---
    fun createTenant(
        name: String,
        businessType: String,
        city: String,
        state: String,
        phone: String,
        gstin: String,
        invoicePrefix: String,
        defaultGstRate: Double,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createTenant(
                name, businessType, city, state, phone, gstin, invoicePrefix, defaultGstRate
            )
            _isBusy.value = false
            res.onSuccess { newId ->
                _selectedTenantId.value = newId
                emitMsg("Business \"$name\" created and secured.")
                onDone()
            }.onFailure { emitMsg(it.localizedMessage ?: "Failed to create business.") }
        }
    }

    fun createBranch(
        name: String,
        code: String,
        locationType: String,
        address: String,
        managerName: String
    ) {
        val tid = activeTenant.value?.id ?: return
        viewModelScope.launch {
            repository.createBranch(tid, name, code, locationType, address, managerName)
                .onSuccess { emitMsg("$locationType \"$name\" added & audited.") }
                .onFailure { emitMsg(it.localizedMessage ?: "Failed to add location.") }
        }
    }

    // --- PRODUCTS & STOCK ---
    fun createProduct(
        name: String,
        sku: String,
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
        warehouseId: String
    ) {
        val tid = activeTenant.value?.id ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createProduct(
                tid, name, sku, category, brand, hsnCode,
                purchasePrice, sellingPrice, mrp, gstRate, unit,
                openingStock, minStock, rack, shelf, warehouseId, _selectedBranchId.value
            )
            _isBusy.value = false
            res.onSuccess {
                val alertHint = if (openingStock <= minStock) " (Low-stock alert triggered!)" else ""
                emitMsg("Product \"$name\" saved with barcode & QR$alertHint")
            }.onFailure { emitMsg(it.localizedMessage ?: "Failed to save product.") }
        }
    }

    fun deleteProduct(product: Product) {
        val tid = activeTenant.value?.id ?: return
        viewModelScope.launch {
            repository.deleteProduct(tid, product)
                .onSuccess { emitMsg("Deleted ${product.sku} (recorded in Audit Trail).") }
                .onFailure { emitMsg(it.localizedMessage ?: "Failed to delete product.") }
        }
    }

    fun adjustStock(productId: String, txType: String, deltaQty: Long, notes: String) {
        val tid = activeTenant.value?.id ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adjustStock(tid, productId, txType, deltaQty, notes)
            _isBusy.value = false
            res.onSuccess { alertTitle ->
                if (alertTitle != null) {
                    emitMsg("Stock updated • ALERT: $alertTitle")
                } else {
                    emitMsg("Stock updated & logged in immutable Audit Trail.")
                }
            }.onFailure { emitMsg(it.localizedMessage ?: "Stock adjustment failed.") }
        }
    }

    // --- SCANNER ---
    fun recordScanCode(code: String): Product? {
        val clean = code.trim()
        if (clean.isEmpty()) return null
        _scanHistory.value = (listOf(clean) + _scanHistory.value).distinct().take(12)
        val normalizedQr = clean.removePrefix("NXR:").trim()
        return products.value.firstOrNull {
            it.barcode.equals(clean, ignoreCase = true) ||
                it.sku.equals(clean, ignoreCase = true) ||
                it.sku.equals(normalizedQr, ignoreCase = true) ||
                it.qrPayload.equals(clean, ignoreCase = true)
        }
    }

    // --- POS CART ---
    fun addToCart(product: Product) {
        val current = _cart.value.toMutableList()
        val idx = current.indexOfFirst { it.product.id == product.id }
        if (idx >= 0) {
            val nextQty = current[idx].quantity + 1
            if (nextQty > product.currentStock) {
                emitMsg("Only ${product.currentStock} ${product.unit} available for ${product.name}.")
                return
            }
            current[idx] = current[idx].copy(quantity = nextQty)
        } else {
            if (product.currentStock <= 0L) {
                emitMsg("${product.name} is out of stock!")
                return
            }
            current.add(CartItem(product = product, quantity = 1))
        }
        _cart.value = current
        emitMsg("Added ${product.name} to POS cart.")
    }

    fun updateCartQty(productId: String, delta: Int) {
        val current = _cart.value.toMutableList()
        val idx = current.indexOfFirst { it.product.id == productId }
        if (idx < 0) return
        val item = current[idx]
        val newQty = item.quantity + delta
        when {
            newQty <= 0 -> current.removeAt(idx)
            newQty > item.product.currentStock -> {
                emitMsg("Max stock reached (${item.product.currentStock}).")
                return
            }
            else -> current[idx] = item.copy(quantity = newQty)
        }
        _cart.value = current
    }

    fun clearCart() {
        _cart.value = emptyList()
    }

    fun checkoutPos(
        customerName: String,
        customerPhone: String,
        customerGstin: String,
        paymentMode: String,
        discountAmount: Double,
        amountPaid: Double,
        interState: Boolean
    ) {
        val tenant = activeTenant.value ?: return
        val items = _cart.value
        if (items.isEmpty()) {
            emitMsg("Add items to the cart first.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.completePosSale(
                tenant, items, customerName, customerPhone, customerGstin,
                paymentMode, discountAmount, amountPaid, interState, _selectedBranchId.value
            )
            _isBusy.value = false
            res.onSuccess { (invoice, alerts) ->
                _cart.value = emptyList()
                _lastCreatedInvoice.value = invoice
                val suffix = if (alerts.isNotEmpty()) " • ${alerts.size} low-stock alert(s) triggered!" else ""
                emitMsg("Invoice ${invoice.invoiceNumber} saved$suffix")
            }.onFailure { emitMsg(it.localizedMessage ?: "Checkout failed.") }
        }
    }

    fun deleteInvoice(invoice: Invoice) {
        val tid = activeTenant.value?.id ?: return
        viewModelScope.launch {
            repository.deleteInvoice(tid, invoice)
                .onSuccess { emitMsg("Invoice ${invoice.invoiceNumber} deleted & logged in Audit Trail.") }
                .onFailure { emitMsg(it.localizedMessage ?: "Failed to delete invoice.") }
        }
    }

    // --- PURCHASES / PARTIES / ACCOUNTING / EXPENSES / STAFF ---
    fun createPurchase(
        supplierName: String,
        product: Product,
        quantity: Long,
        unitCost: Double,
        gstRate: Double,
        freight: Double,
        receiveNow: Boolean
    ) {
        val tid = activeTenant.value?.id ?: return
        viewModelScope.launch {
            repository.createAndReceivePurchase(
                tid, supplierName, product, quantity, unitCost, gstRate, freight, receiveNow
            ).onSuccess {
                emitMsg(if (receiveNow) "Purchase received & stock incremented." else "Purchase order created.")
            }.onFailure { emitMsg(it.localizedMessage ?: "Purchase failed.") }
        }
    }

    fun createParty(
        partyType: String,
        name: String,
        company: String,
        phone: String,
        email: String,
        gstin: String,
        balance: Double
    ) {
        val tid = activeTenant.value?.id ?: return
        viewModelScope.launch {
            repository.createParty(tid, partyType, name, company, phone, email, gstin, balance)
                .onSuccess { emitMsg("$partyType \"$name\" added.") }
                .onFailure { emitMsg(it.localizedMessage ?: "Failed to save contact.") }
        }
    }

    fun postLedgerEntry(debit: String, credit: String, amount: Double, narration: String) {
        val tid = activeTenant.value?.id ?: return
        viewModelScope.launch {
            repository.postLedgerEntry(tid, debit, credit, amount, narration)
                .onSuccess { emitMsg("Journal posted & recorded in immutable Audit Trail.") }
                .onFailure { emitMsg(it.localizedMessage ?: "Journal posting failed.") }
        }
    }

    fun createExpense(category: String, description: String, amount: Double, method: String) {
        val tid = activeTenant.value?.id ?: return
        viewModelScope.launch {
            repository.createExpense(tid, category, description, amount, method)
                .onSuccess { emitMsg("Draft expense saved.") }
                .onFailure { emitMsg(it.localizedMessage ?: "Failed to save expense.") }
        }
    }

    fun approveExpense(expense: Expense) {
        val tid = activeTenant.value?.id ?: return
        viewModelScope.launch {
            repository.approveExpense(tid, expense)
                .onSuccess { emitMsg("Expense approved, ledger posted & audited.") }
                .onFailure { emitMsg(it.localizedMessage ?: "Approval failed.") }
        }
    }

    fun createStaff(name: String, email: String, role: String, permissions: List<String>) {
        val tid = activeTenant.value?.id ?: return
        viewModelScope.launch {
            repository.createStaff(tid, name, email, role, permissions)
                .onSuccess { emitMsg("Staff \"$name\" added with $role permissions (audited).") }
                .onFailure { emitMsg(it.localizedMessage ?: "Failed to add staff.") }
        }
    }

    fun updateStaffPermissions(
        member: StaffMember,
        newRole: String,
        newPermissions: List<String>,
        newActive: Boolean
    ) {
        val tid = activeTenant.value?.id ?: return
        viewModelScope.launch {
            repository.updateStaffPermissions(tid, member, newRole, newPermissions, newActive)
                .onSuccess { emitMsg("Permissions updated for ${member.name} (critical audit logged).") }
                .onFailure { emitMsg(it.localizedMessage ?: "Permission update failed.") }
        }
    }

    // --- NOTIFICATIONS / LOW-STOCK ALERTS ---
    fun markNotificationRead(id: String) {
        val tid = activeTenant.value?.id ?: return
        viewModelScope.launch { repository.markNotificationRead(tid, id) }
    }

    fun markAllNotificationsRead() {
        val tid = activeTenant.value?.id ?: return
        val ids = notifications.value.filter { !it.readStatus }.map { it.id }
        viewModelScope.launch {
            repository.markAllNotificationsRead(tid, ids)
                .onSuccess { if (ids.isNotEmpty()) emitMsg("Marked ${ids.size} notifications as read.") }
        }
    }

    fun runLowStockThresholdScan() {
        val tid = activeTenant.value?.id ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.runLowStockThresholdScan(tid, products.value)
            _isBusy.value = false
            res.onSuccess { count ->
                emitMsg("Threshold scan complete: $count low/out-of-stock alert(s) triggered.")
            }.onFailure { emitMsg(it.localizedMessage ?: "Threshold scan failed.") }
        }
    }

    // --- GEMINI 3.5 FLASH-LITE LOW-LATENCY AI INSIGHTS ---
    fun generateAiInsight(customQuestion: String? = null) {
        val tenant = activeTenant.value ?: return
        val prompt = aiService.buildOperationalPrompt(
            tenantName = tenant.name,
            products = products.value,
            invoices = invoices.value,
            alerts = notifications.value,
            auditLogs = auditLogs.value,
            question = customQuestion
        )
        viewModelScope.launch {
            _aiState.value = AiUiState.Loading
            try {
                var final = ""
                aiService.streamInsight(prompt).collect { text ->
                    final = text
                    _aiState.value = AiUiState.Streaming(text)
                }
                _aiState.value = if (final.isNotBlank()) AiUiState.Success(final)
                else AiUiState.Error("Empty AI response.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiState.value = AiUiState.Error(e.localizedMessage ?: "Gemini AI failed.")
            }
        }
    }
}
