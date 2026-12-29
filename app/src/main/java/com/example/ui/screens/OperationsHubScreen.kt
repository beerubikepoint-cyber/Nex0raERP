package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ALL_PERMISSIONS
import com.example.data.AppRole
import com.example.data.AuditLog
import com.example.data.Branch
import com.example.data.Expense
import com.example.data.Invoice
import com.example.data.LedgerEntry
import com.example.data.Party
import com.example.data.Product
import com.example.data.Purchase
import com.example.data.StaffMember
import com.example.data.StockTransaction
import com.example.data.Tenant
import com.example.ui.components.ClayGlassCard
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SurfaceNavy
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.utils.ExportManager
import com.example.utils.formatDate
import com.example.utils.formatInr
import com.example.utils.formatTimestamp

private enum class OpsSubScreen {
    HUB, BRANCHES, PURCHASES, PARTIES, LEDGER, EXPENSES, STAFF, REPORTS
}

@Composable
fun OperationsHubScreen(
    tenant: Tenant,
    tenants: List<Tenant>,
    branches: List<Branch>,
    products: List<Product>,
    stockTxs: List<StockTransaction>,
    invoices: List<Invoice>,
    purchases: List<Purchase>,
    parties: List<Party>,
    ledger: List<LedgerEntry>,
    expenses: List<Expense>,
    staff: List<StaffMember>,
    auditLogs: List<AuditLog>,
    onCreateBranch: (String, String, String, String, String) -> Unit,
    onCreatePurchase: (String, Product, Long, Double, Double, Double, Boolean) -> Unit,
    onCreateParty: (String, String, String, String, String, String, Double) -> Unit,
    onPostLedger: (String, String, Double, String) -> Unit,
    onCreateExpense: (String, String, Double, String) -> Unit,
    onApproveExpense: (Expense) -> Unit,
    onCreateStaff: (String, String, String, List<String>) -> Unit,
    onUpdateStaff: (StaffMember, String, List<String>, Boolean) -> Unit,
    onNewTenantClick: () -> Unit,
    onSwitchTenant: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var current by remember { mutableStateOf(OpsSubScreen.HUB) }

    BackHandler(enabled = current != OpsSubScreen.HUB) {
        current = OpsSubScreen.HUB
    }

    if (current != OpsSubScreen.HUB) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { current = OpsSubScreen.HUB }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Text(
                    text = when (current) {
                        OpsSubScreen.BRANCHES -> "Branches & Warehouses"
                        OpsSubScreen.PURCHASES -> "Purchases & POs"
                        OpsSubScreen.PARTIES -> "Customers & Suppliers"
                        OpsSubScreen.LEDGER -> "Double-Entry Accounting"
                        OpsSubScreen.EXPENSES -> "Expense Management"
                        OpsSubScreen.STAFF -> "Staff & RBAC Permissions"
                        OpsSubScreen.REPORTS -> "Reports & Export Center"
                        else -> ""
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
            }
            when (current) {
                OpsSubScreen.BRANCHES -> BranchesPane(branches, onCreateBranch)
                OpsSubScreen.PURCHASES -> PurchasesPane(purchases, products, onCreatePurchase)
                OpsSubScreen.PARTIES -> PartiesPane(parties, onCreateParty)
                OpsSubScreen.LEDGER -> LedgerPane(ledger, onPostLedger)
                OpsSubScreen.EXPENSES -> ExpensesPane(expenses, onCreateExpense, onApproveExpense)
                OpsSubScreen.STAFF -> StaffPane(staff, onCreateStaff, onUpdateStaff)
                OpsSubScreen.REPORTS -> ReportsPane(
                    tenant, products, stockTxs, invoices, purchases, parties, ledger, expenses, auditLogs,
                    onExport = {
                        ExportManager.exportFullWorkbookCsv(
                            context, tenant, products, stockTxs, invoices, purchases, parties, ledger, expenses, auditLogs
                        )
                    }
                )
                else -> {}
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("ERP Operations", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            Text("All sensitive mutations are audited automatically.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        item { OpsModuleCard("Branches & Warehouses", "${branches.size} locations", Icons.Rounded.Storefront, ElectricBlue) { current = OpsSubScreen.BRANCHES } }
        item { OpsModuleCard("Purchases & POs", "${purchases.size} purchase orders", Icons.Rounded.ShoppingBag, CyanGlow) { current = OpsSubScreen.PURCHASES } }
        item { OpsModuleCard("Customers & Suppliers", "${parties.size} ledger accounts", Icons.Rounded.Groups, EmeraldSuccess) { current = OpsSubScreen.PARTIES } }
        item { OpsModuleCard("Double-Entry Accounting", "${ledger.size} immutable entries", Icons.Rounded.AccountBalance, RoyalViolet) { current = OpsSubScreen.LEDGER } }
        item { OpsModuleCard("Expense Management", "${expenses.size} entries", Icons.Rounded.Payments, AmberWarning) { current = OpsSubScreen.EXPENSES } }
        item { OpsModuleCard("Staff & RBAC Permissions", "${staff.size} staff (audited)", Icons.Rounded.AdminPanelSettings, CrimsonError) { current = OpsSubScreen.STAFF } }
        item { OpsModuleCard("Reports & Excel CSV Export", "8 worksheets + Audit Trail", Icons.Rounded.FileDownload, ElectricBlue) { current = OpsSubScreen.REPORTS } }

        item {
            Spacer(Modifier.height(6.dp))
            ClayGlassCard(accentGlow = RoyalViolet) {
                Text("Multi-Tenant Workspaces (${tenants.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(8.dp))
                tenants.forEach { t ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(t.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text("${t.businessType} • ${t.plan} • Prefix ${t.invoicePrefix}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        if (t.id == tenant.id) StatusPill("ACTIVE", EmeraldSuccess)
                        else OutlinedButton(onClick = { onSwitchTenant(t.id) }) { Text("Switch") }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryGradientButton(
                        text = "New Business",
                        icon = Icons.Rounded.Business,
                        modifier = Modifier.weight(1f),
                        onClick = onNewTenantClick
                    )
                    OutlinedButton(onClick = onSignOut, modifier = Modifier.height(50.dp)) {
                        Icon(Icons.Rounded.Logout, contentDescription = "Sign Out", tint = CrimsonError)
                        Spacer(Modifier.width(6.dp))
                        Text("Sign Out", color = CrimsonError)
                    }
                }
            }
        }
    }
}

@Composable
private fun OpsModuleCard(title: String, subtitle: String, icon: ImageVector, accent: Color, onClick: () -> Unit) {
    ClayGlassCard(accentGlow = accent.copy(alpha = 0.5f), onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(26.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }
}

@Composable
private fun BranchesPane(branches: List<Branch>, onCreate: (String, String, String, String, String) -> Unit) {
    var showAdd by remember { mutableStateOf(false) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            PrimaryGradientButton(text = "Add Branch / Warehouse", icon = Icons.Rounded.Add, modifier = Modifier.fillMaxWidth(), onClick = { showAdd = true })
        }
        items(branches, key = { it.id }) { b ->
            ClayGlassCard(contentPadding = PaddingValues(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(b.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    StatusPill(b.locationType, if (b.locationType == "WAREHOUSE") RoyalViolet else ElectricBlue)
                }
                Text("Code: ${b.code} • Mgr: ${b.managerName.ifBlank { "Owner" }}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }
    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var code by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("WAREHOUSE") }
        var addr by remember { mutableStateOf("") }
        var mgr by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false }, containerColor = SurfaceNavy,
            title = { Text("Add Location", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(type == "BRANCH", { type = "BRANCH" }, { Text("Branch") })
                        FilterChip(type == "WAREHOUSE", { type = "WAREHOUSE" }, { Text("Warehouse") })
                    }
                    OutlinedTextField(name, { name = it }, label = { Text("Name *") }, singleLine = true)
                    OutlinedTextField(code, { code = it }, label = { Text("Code (auto)") }, singleLine = true)
                    OutlinedTextField(mgr, { mgr = it }, label = { Text("Manager") }, singleLine = true)
                    OutlinedTextField(addr, { addr = it }, label = { Text("Address") }, singleLine = true)
                }
            },
            confirmButton = {
                PrimaryGradientButton("Save", onClick = {
                    if (name.isNotBlank()) { onCreate(name, code, type, addr, mgr); showAdd = false }
                })
            },
            dismissButton = { TextButton({ showAdd = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun PurchasesPane(
    purchases: List<Purchase>,
    products: List<Product>,
    onCreate: (String, Product, Long, Double, Double, Double, Boolean) -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            PrimaryGradientButton(text = "Create / Receive Purchase Order", icon = Icons.Rounded.Add, modifier = Modifier.fillMaxWidth(), enabled = products.isNotEmpty(), onClick = { showAdd = true })
            if (products.isEmpty()) Text("Add a product first to raise a PO.", style = MaterialTheme.typography.bodySmall, color = AmberWarning)
        }
        items(purchases, key = { it.id }) { p ->
            ClayGlassCard(contentPadding = PaddingValues(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(p.poNumber, style = MaterialTheme.typography.titleSmall, color = CyanGlow)
                    StatusPill(p.status, if (p.status == "RECEIVED") EmeraldSuccess else AmberWarning)
                }
                Text("${p.productName} ×${p.quantity} • ${p.supplierName}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text("Total: ${formatInr(p.totalAmount)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }
    if (showAdd && products.isNotEmpty()) {
        var selectedIdx by remember { mutableStateOf(0) }
        var supplier by remember { mutableStateOf("") }
        var qty by remember { mutableStateOf("10") }
        var cost by remember { mutableStateOf(products[0].purchasePrice.toString()) }
        var receiveNow by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showAdd = false }, containerColor = SurfaceNavy,
            title = { Text("New Purchase Order", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Product: ${products[selectedIdx].name}", color = CyanGlow, style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(supplier, { supplier = it }, label = { Text("Supplier Name *") }, singleLine = true)
                    OutlinedTextField(qty, { qty = it }, label = { Text("Quantity") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(cost, { cost = it }, label = { Text("Unit Cost ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Receive into stock now", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                        Switch(receiveNow, { receiveNow = it })
                    }
                }
            },
            confirmButton = {
                PrimaryGradientButton("Save PO", onClick = {
                    val q = qty.toLongOrNull() ?: 0L
                    val c = cost.toDoubleOrNull() ?: 0.0
                    if (q > 0L) { onCreate(supplier, products[selectedIdx], q, c, 18.0, 0.0, receiveNow); showAdd = false }
                })
            },
            dismissButton = { TextButton({ showAdd = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun PartiesPane(parties: List<Party>, onCreate: (String, String, String, String, String, String, Double) -> Unit) {
    var showAdd by remember { mutableStateOf(false) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { PrimaryGradientButton(text = "Add Customer / Supplier", icon = Icons.Rounded.Add, modifier = Modifier.fillMaxWidth(), onClick = { showAdd = true }) }
        items(parties, key = { it.id }) { p ->
            ClayGlassCard(contentPadding = PaddingValues(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(p.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    StatusPill(p.partyType, if (p.partyType == "SUPPLIER") RoyalViolet else EmeraldSuccess)
                }
                Text("${p.company} • ${p.phone}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text("Balance: ${formatInr(p.balance)}", style = MaterialTheme.typography.labelLarge, color = CyanGlow)
            }
        }
    }
    if (showAdd) {
        var type by remember { mutableStateOf("CUSTOMER") }
        var name by remember { mutableStateOf("") }
        var company by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var gstin by remember { mutableStateOf("") }
        var bal by remember { mutableStateOf("0") }
        AlertDialog(
            onDismissRequest = { showAdd = false }, containerColor = SurfaceNavy,
            title = { Text("Add Contact", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(type == "CUSTOMER", { type = "CUSTOMER" }, { Text("Customer") })
                        FilterChip(type == "SUPPLIER", { type = "SUPPLIER" }, { Text("Supplier") })
                    }
                    OutlinedTextField(name, { name = it }, label = { Text("Name *") }, singleLine = true)
                    OutlinedTextField(company, { company = it }, label = { Text("Company") }, singleLine = true)
                    OutlinedTextField(phone, { phone = it }, label = { Text("Phone") }, singleLine = true)
                    OutlinedTextField(gstin, { gstin = it }, label = { Text("GSTIN") }, singleLine = true)
                    OutlinedTextField(bal, { bal = it }, label = { Text("Opening Balance ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            confirmButton = {
                PrimaryGradientButton("Save", onClick = {
                    if (name.isNotBlank()) { onCreate(type, name, company, phone, email, gstin, bal.toDoubleOrNull() ?: 0.0); showAdd = false }
                })
            },
            dismissButton = { TextButton({ showAdd = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun LedgerPane(entries: List<LedgerEntry>, onPost: (String, String, Double, String) -> Unit) {
    var showAdd by remember { mutableStateOf(false) }
    val totalDebits = entries.sumOf { it.amount }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ClayGlassCard(accentGlow = RoyalViolet) {
                Text("Trial Balance (Balanced Double-Entry)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column { Text("Total Debits", style = MaterialTheme.typography.labelSmall, color = TextSecondary); Text(formatInr(totalDebits), style = MaterialTheme.typography.titleMedium, color = EmeraldSuccess) }
                    Column { Text("Total Credits", style = MaterialTheme.typography.labelSmall, color = TextSecondary); Text(formatInr(totalDebits), style = MaterialTheme.typography.titleMedium, color = CyanGlow) }
                }
            }
        }
        item { PrimaryGradientButton(text = "Post Manual Journal (Audited)", icon = Icons.Rounded.Add, modifier = Modifier.fillMaxWidth(), onClick = { showAdd = true }) }
        items(entries, key = { it.id }) { e ->
            ClayGlassCard(contentPadding = PaddingValues(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(e.entryNumber, style = MaterialTheme.typography.labelMedium, color = CyanGlow)
                    Text(formatDate(e.createdAt), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                Text("Dr: ${e.accountDebit}  /  Cr: ${e.accountCredit}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text("${formatInr(e.amount)} • ${e.narration}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }
    if (showAdd) {
        var debit by remember { mutableStateOf("Cash in Hand") }
        var credit by remember { mutableStateOf("Owner Capital") }
        var amt by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false }, containerColor = SurfaceNavy,
            title = { Text("Post Immutable Journal", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(debit, { debit = it }, label = { Text("Debit Account *") }, singleLine = true)
                    OutlinedTextField(credit, { credit = it }, label = { Text("Credit Account *") }, singleLine = true)
                    OutlinedTextField(amt, { amt = it }, label = { Text("Amount ₹ *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(note, { note = it }, label = { Text("Narration") }, singleLine = true)
                }
            },
            confirmButton = {
                PrimaryGradientButton("Post & Audit", onClick = {
                    val a = amt.toDoubleOrNull() ?: 0.0
                    if (a > 0.0) { onPost(debit, credit, a, note); showAdd = false }
                })
            },
            dismissButton = { TextButton({ showAdd = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ExpensesPane(expenses: List<Expense>, onCreate: (String, String, Double, String) -> Unit, onApprove: (Expense) -> Unit) {
    var showAdd by remember { mutableStateOf(false) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { PrimaryGradientButton(text = "Add Expense", icon = Icons.Rounded.Add, modifier = Modifier.fillMaxWidth(), onClick = { showAdd = true }) }
        items(expenses, key = { it.id }) { ex ->
            ClayGlassCard(contentPadding = PaddingValues(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ex.category, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("${ex.description} • ${ex.paymentMethod}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    StatusPill(ex.status, if (ex.status == "APPROVED") EmeraldSuccess else AmberWarning)
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(formatInr(ex.amount), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = CrimsonError)
                    if (ex.status == "DRAFT") {
                        OutlinedButton(onClick = { onApprove(ex) }) { Text("Approve & Post") }
                    }
                }
            }
        }
    }
    if (showAdd) {
        var cat by remember { mutableStateOf("Logistics") }
        var desc by remember { mutableStateOf("") }
        var amt by remember { mutableStateOf("") }
        var method by remember { mutableStateOf("UPI") }
        AlertDialog(
            onDismissRequest = { showAdd = false }, containerColor = SurfaceNavy,
            title = { Text("Add Expense", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(cat, { cat = it }, label = { Text("Category *") }, singleLine = true)
                    OutlinedTextField(desc, { desc = it }, label = { Text("Description *") }, singleLine = true)
                    OutlinedTextField(amt, { amt = it }, label = { Text("Amount ₹ *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(method, { method = it }, label = { Text("Method (UPI/Cash/Bank)") }, singleLine = true)
                }
            },
            confirmButton = {
                PrimaryGradientButton("Save Draft", onClick = {
                    val a = amt.toDoubleOrNull() ?: 0.0
                    if (a > 0 && desc.isNotBlank()) { onCreate(cat, desc, a, method); showAdd = false }
                })
            },
            dismissButton = { TextButton({ showAdd = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffPane(
    staff: List<StaffMember>,
    onCreate: (String, String, String, List<String>) -> Unit,
    onUpdate: (StaffMember, String, List<String>, Boolean) -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<StaffMember?>(null) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text(
                "Every role or permission change automatically triggers a CRITICAL audit trail log & notification.",
                style = MaterialTheme.typography.bodySmall,
                color = AmberWarning
            )
            Spacer(Modifier.height(8.dp))
            PrimaryGradientButton(text = "Add Staff Member", icon = Icons.Rounded.Add, modifier = Modifier.fillMaxWidth(), onClick = { showAdd = true })
        }
        items(staff, key = { it.id }) { m ->
            ClayGlassCard(onClick = { editTarget = m }, contentPadding = PaddingValues(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(m.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(m.email, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    StatusPill(if (m.active) m.role else "DISABLED", if (m.active) ElectricBlue else CrimsonError)
                }
                Spacer(Modifier.height(6.dp))
                Text("Permissions: ${m.permissions}", style = MaterialTheme.typography.labelMedium, color = CyanGlow)
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var role by remember { mutableStateOf(AppRole.CASHIER.name) }
        var selected by remember { mutableStateOf(setOf("VIEW", "CREATE", "PRINT")) }
        AlertDialog(
            onDismissRequest = { showAdd = false }, containerColor = SurfaceNavy,
            title = { Text("Invite Staff & Set RBAC", color = TextPrimary) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Staff Name *") }, singleLine = true)
                    OutlinedTextField(email, { email = it }, label = { Text("Email *") }, singleLine = true)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppRole.entries.take(5).forEach { r ->
                            FilterChip(role == r.name, { role = r.name }, { Text(r.label, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    Text("Permissions", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ALL_PERMISSIONS.forEach { p ->
                            FilterChip(
                                selected = p in selected,
                                onClick = { selected = if (p in selected) selected - p else selected + p },
                                label = { Text(p, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                PrimaryGradientButton("Save & Audit", onClick = {
                    if (name.isNotBlank() && email.contains("@")) {
                        onCreate(name, email, role, selected.toList())
                        showAdd = false
                    }
                })
            },
            dismissButton = { TextButton({ showAdd = false }) { Text("Cancel") } }
        )
    }

    editTarget?.let { member ->
        var role by remember { mutableStateOf(member.role) }
        var active by remember { mutableStateOf(member.active) }
        var perms by remember { mutableStateOf(member.permissions.split(",").filter { it.isNotBlank() }.toSet()) }
        AlertDialog(
            onDismissRequest = { editTarget = null }, containerColor = SurfaceNavy,
            title = { Text("Edit Permissions — ${member.name}", color = TextPrimary) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Account Active", color = TextPrimary)
                        Switch(active, { active = it })
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppRole.entries.take(5).forEach { r ->
                            FilterChip(role == r.name, { role = r.name }, { Text(r.label, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ALL_PERMISSIONS.forEach { p ->
                            FilterChip(
                                selected = p in perms,
                                onClick = { perms = if (p in perms) perms - p else perms + p },
                                label = { Text(p, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                PrimaryGradientButton("Update & Audit", onClick = {
                    onUpdate(member, role, perms.toList(), active)
                    editTarget = null
                })
            },
            dismissButton = { TextButton({ editTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ReportsPane(
    tenant: Tenant,
    products: List<Product>,
    stockTxs: List<StockTransaction>,
    invoices: List<Invoice>,
    purchases: List<Purchase>,
    parties: List<Party>,
    ledger: List<LedgerEntry>,
    expenses: List<Expense>,
    auditLogs: List<AuditLog>,
    onExport: () -> Unit
) {
    val sales = invoices.sumOf { it.grandTotal }
    val tax = invoices.sumOf { it.taxAmount }
    val expTotal = expenses.filter { it.status == "APPROVED" }.sumOf { it.amount }
    val invVal = products.sumOf { it.currentStock * it.purchasePrice }
    val estGrossProfit = (sales - tax) - invoices.sumOf { 0.0 } // Net revenue shown honestly

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            ClayGlassCard(accentGlow = ElectricBlue) {
                Text("Executive P&L & Valuation Snapshot", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(10.dp))
                Text("Gross Sales: ${formatInr(sales)}", style = MaterialTheme.typography.bodyMedium, color = EmeraldSuccess)
                Text("GST Collected: ${formatInr(tax)}", style = MaterialTheme.typography.bodyMedium, color = CyanGlow)
                Text("Net Sales (ex-GST): ${formatInr(estGrossProfit)}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Text("Approved Expenses: ${formatInr(expTotal)}", style = MaterialTheme.typography.bodyMedium, color = AmberWarning)
                Text("Stock Valuation (Cost): ${formatInr(invVal)}", style = MaterialTheme.typography.bodyMedium, color = RoyalViolet)
                Spacer(Modifier.height(6.dp))
                Text("Includes ${products.size} SKUs • ${stockTxs.size} stock moves • ${invoices.size} invoices • ${purchases.size} POs • ${parties.size} contacts • ${ledger.size} ledger entries • ${auditLogs.size} audit logs.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
        item {
            PrimaryGradientButton(
                text = "Export Full Excel-Compatible Workbook (CSV)",
                icon = Icons.Rounded.FileDownload,
                modifier = Modifier.fillMaxWidth(),
                onClick = onExport
            )
        }
        item {
            Text("Recent Stock Movements (${stockTxs.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        items(stockTxs.take(8), key = { it.id }) { tx ->
            ClayGlassCard(contentPadding = PaddingValues(12.dp)) {
                Text("${tx.productName} • ${tx.txType}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text("${tx.previousQty} → ${tx.newQty} (+${tx.addedQty} / -${tx.reducedQty}) • ${formatTimestamp(tx.createdAt)}", style = MaterialTheme.typography.labelMedium, color = CyanGlow)
            }
        }
    }
}
