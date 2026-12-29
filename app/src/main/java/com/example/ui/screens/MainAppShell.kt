package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.rounded.AddBusiness
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.UiState
import com.example.ui.components.NexoraBackdrop
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SurfaceNavy
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.ErpViewModel

private data class NavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val ERP_TABS = listOf(
    NavTab("Home", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "nav_home"),
    NavTab("Stock", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2, "nav_stock"),
    NavTab("POS", Icons.Rounded.PointOfSale, Icons.Outlined.PointOfSale, "nav_pos"),
    NavTab("Scan", Icons.Rounded.QrCodeScanner, Icons.Outlined.QrCodeScanner, "nav_scan"),
    NavTab("More", Icons.Rounded.Menu, Icons.Outlined.Menu, "nav_more")
)

@Composable
fun MainAppShell(
    viewModel: ErpViewModel,
    onSignOut: () -> Unit
) {
    val tenantsState by viewModel.tenantsState.collectAsStateWithLifecycle()
    val tenants by viewModel.tenants.collectAsStateWithLifecycle()
    val activeTenant by viewModel.activeTenant.collectAsStateWithLifecycle()
    val branches by viewModel.branches.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val stockTxs by viewModel.stockTransactions.collectAsStateWithLifecycle()
    val invoices by viewModel.invoices.collectAsStateWithLifecycle()
    val purchases by viewModel.purchases.collectAsStateWithLifecycle()
    val parties by viewModel.parties.collectAsStateWithLifecycle()
    val ledger by viewModel.ledgerEntries.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val staff by viewModel.staff.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val cart by viewModel.cart.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val scanHistory by viewModel.scanHistory.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val lastInvoice by viewModel.lastCreatedInvoice.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var overlayAlertsTab by remember { mutableStateOf<Int?>(null) } // 0 = alerts, 1 = audit
    var showCreateBusiness by remember { mutableStateOf(false) }
    var showSwitcherMenu by remember { mutableStateOf(false) }

    val unreadAlerts = notifications.count { !it.readStatus }

    NexoraBackdrop(modifier = Modifier.fillMaxSize()) {
        when (val state = tenantsState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(color = ElectricBlue)
                        Text("Connecting Nexora ERP workspace...", color = TextSecondary)
                    }
                }
            }
            is UiState.Error -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(state.message, color = CrimsonError, style = MaterialTheme.typography.bodyLarge)
                }
            }
            is UiState.Success -> {
                val tenant = activeTenant
                if (tenant == null) {
                    BusinessOnboardingDialog(
                        dismissible = false,
                        isBusy = isBusy,
                        onDismiss = {},
                        onCreate = { name, type, city, st, phone, gstin, prefix, gst ->
                            viewModel.createTenant(name, type, city, st, phone, gstin, prefix, gst)
                        }
                    )
                } else {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useRail = maxWidth >= 600.dp

                        Scaffold(
                            containerColor = Color.Transparent,
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            contentWindowInsets = WindowInsets.safeDrawing,
                            topBar = {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(DeepNavy.copy(alpha = 0.94f))
                                        .border(0.5.dp, GlassBorder)
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Box {
                                        Row(
                                            modifier = Modifier
                                                .clickable { showSwitcherMenu = true }
                                                .padding(vertical = 4.dp, horizontal = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .background(
                                                        Brush.linearGradient(listOf(ElectricBlue, RoyalViolet)),
                                                        RoundedCornerShape(10.dp)
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    tenant.name.take(1).uppercase(),
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Column {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        tenant.name,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = TextPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Icon(Icons.Rounded.ExpandMore, contentDescription = "Switch Business", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                                }
                                                Text(
                                                    "${tenant.plan} • ${tenant.currency} • ${branches.size} loc",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = CyanGlow
                                                )
                                            }
                                        }
                                        DropdownMenu(
                                            expanded = showSwitcherMenu,
                                            onDismissRequest = { showSwitcherMenu = false },
                                            modifier = Modifier.background(SurfaceNavy)
                                        ) {
                                            tenants.forEach { t ->
                                                DropdownMenuItem(
                                                    text = { Text(t.name, color = if (t.id == tenant.id) CyanGlow else TextPrimary) },
                                                    onClick = {
                                                        viewModel.selectTenant(t.id)
                                                        showSwitcherMenu = false
                                                    }
                                                )
                                            }
                                            DropdownMenuItem(
                                                leadingIcon = { Icon(Icons.Rounded.AddBusiness, contentDescription = null, tint = EmeraldSuccess) },
                                                text = { Text("New Business Tenant", color = EmeraldSuccess) },
                                                onClick = {
                                                    showSwitcherMenu = false
                                                    showCreateBusiness = true
                                                }
                                            )
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { overlayAlertsTab = 1 },
                                            modifier = Modifier.testTag("top_audit_button")
                                        ) {
                                            Icon(
                                                Icons.Rounded.VerifiedUser,
                                                contentDescription = "Open Immutable Audit Trail",
                                                tint = EmeraldSuccess
                                            )
                                        }
                                        IconButton(
                                            onClick = { overlayAlertsTab = 0 },
                                            modifier = Modifier.testTag("top_alerts_button")
                                        ) {
                                            BadgedBox(
                                                badge = {
                                                    if (unreadAlerts > 0) {
                                                        Badge(containerColor = CrimsonError) {
                                                            Text(if (unreadAlerts > 9) "9+" else "$unreadAlerts")
                                                        }
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    Icons.Outlined.NotificationsActive,
                                                    contentDescription = "Stock Alerts & Notifications",
                                                    tint = if (unreadAlerts > 0) CyanGlow else TextSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                            },
                            bottomBar = {
                                if (!useRail) {
                                    NavigationBar(
                                        containerColor = DeepNavy.copy(alpha = 0.96f),
                                        windowInsets = WindowInsets.navigationBars
                                    ) {
                                        ERP_TABS.forEachIndexed { idx, tab ->
                                            val active = overlayAlertsTab == null && selectedTab == idx
                                            NavigationBarItem(
                                                selected = active,
                                                onClick = {
                                                    overlayAlertsTab = null
                                                    selectedTab = idx
                                                },
                                                modifier = Modifier.testTag(tab.tag),
                                                icon = {
                                                    Icon(
                                                        if (active) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tab.label
                                                    )
                                                },
                                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                                colors = NavigationBarItemDefaults.colors(
                                                    selectedIconColor = Color.White,
                                                    selectedTextColor = CyanGlow,
                                                    indicatorColor = ElectricBlue,
                                                    unselectedIconColor = TextSecondary,
                                                    unselectedTextColor = TextSecondary
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                if (useRail) {
                                    NavigationRail(
                                        containerColor = DeepNavy.copy(alpha = 0.94f),
                                        modifier = Modifier.fillMaxHeight()
                                    ) {
                                        ERP_TABS.forEachIndexed { idx, tab ->
                                            val active = overlayAlertsTab == null && selectedTab == idx
                                            NavigationRailItem(
                                                selected = active,
                                                onClick = {
                                                    overlayAlertsTab = null
                                                    selectedTab = idx
                                                },
                                                icon = { Icon(if (active) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                                                label = { Text(tab.label) }
                                            )
                                        }
                                    }
                                }

                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    val alertTab = overlayAlertsTab
                                    if (alertTab != null) {
                                        AlertsAuditScreen(
                                            initialTab = alertTab,
                                            tenant = tenant,
                                            notifications = notifications,
                                            auditLogs = auditLogs,
                                            onMarkRead = viewModel::markNotificationRead,
                                            onMarkAllRead = viewModel::markAllNotificationsRead,
                                            onRunThresholdScan = viewModel::runLowStockThresholdScan
                                        )
                                    } else {
                                        when (selectedTab) {
                                            0 -> DashboardScreen(
                                                tenant = tenant,
                                                products = products,
                                                invoices = invoices,
                                                notifications = notifications,
                                                auditLogs = auditLogs,
                                                aiState = aiState,
                                                onNavigatePos = { selectedTab = 2 },
                                                onNavigateProducts = { selectedTab = 1 },
                                                onNavigateScanner = { selectedTab = 3 },
                                                onNavigateAlerts = { overlayAlertsTab = 0 },
                                                onNavigateAudit = { overlayAlertsTab = 1 },
                                                onRunAiInsight = { viewModel.generateAiInsight() },
                                                onScanLowStock = viewModel::runLowStockThresholdScan
                                            )
                                            1 -> ProductsScreen(
                                                products = products,
                                                branches = branches,
                                                onCreateProduct = viewModel::createProduct,
                                                onAdjustStock = viewModel::adjustStock,
                                                onDeleteProduct = viewModel::deleteProduct,
                                                onAddToCart = {
                                                    viewModel.addToCart(it)
                                                    selectedTab = 2
                                                }
                                            )
                                            2 -> PosScreen(
                                                tenant = tenant,
                                                products = products,
                                                cart = cart,
                                                invoices = invoices,
                                                lastInvoice = lastInvoice,
                                                onClearLastInvoice = viewModel::clearLastInvoice,
                                                onAddToCart = viewModel::addToCart,
                                                onUpdateCartQty = viewModel::updateCartQty,
                                                onClearCart = viewModel::clearCart,
                                                onBarcodeSubmit = viewModel::recordScanCode,
                                                onOpenScanner = { selectedTab = 3 },
                                                onCheckout = viewModel::checkoutPos,
                                                onDeleteInvoice = viewModel::deleteInvoice
                                            )
                                            3 -> ScannerScreen(
                                                scanHistory = scanHistory,
                                                onLookupCode = viewModel::recordScanCode,
                                                onAddToCart = {
                                                    viewModel.addToCart(it)
                                                    selectedTab = 2
                                                },
                                                onQuickStockAdjust = viewModel::adjustStock
                                            )
                                            4 -> OperationsHubScreen(
                                                tenant = tenant,
                                                tenants = tenants,
                                                branches = branches,
                                                products = products,
                                                stockTxs = stockTxs,
                                                invoices = invoices,
                                                purchases = purchases,
                                                parties = parties,
                                                ledger = ledger,
                                                expenses = expenses,
                                                staff = staff,
                                                auditLogs = auditLogs,
                                                onCreateBranch = viewModel::createBranch,
                                                onCreatePurchase = viewModel::createPurchase,
                                                onCreateParty = viewModel::createParty,
                                                onPostLedger = viewModel::postLedgerEntry,
                                                onCreateExpense = viewModel::createExpense,
                                                onApproveExpense = viewModel::approveExpense,
                                                onCreateStaff = viewModel::createStaff,
                                                onUpdateStaff = viewModel::updateStaffPermissions,
                                                onNewTenantClick = { showCreateBusiness = true },
                                                onSwitchTenant = viewModel::selectTenant,
                                                onSignOut = onSignOut
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (showCreateBusiness) {
                            BusinessOnboardingDialog(
                                dismissible = true,
                                isBusy = isBusy,
                                onDismiss = { showCreateBusiness = false },
                                onCreate = { name, type, city, st, phone, gstin, prefix, gst ->
                                    viewModel.createTenant(name, type, city, st, phone, gstin, prefix, gst) {
                                        showCreateBusiness = false
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
