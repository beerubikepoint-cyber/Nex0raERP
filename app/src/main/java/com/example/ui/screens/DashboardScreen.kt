package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AiUiState
import com.example.data.AppNotification
import com.example.data.AuditLog
import com.example.data.Invoice
import com.example.data.Product
import com.example.data.Tenant
import com.example.ui.components.ClayGlassCard
import com.example.ui.components.KpiTile
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.utils.formatInrCompact
import com.example.utils.formatTimestamp

@Composable
fun DashboardScreen(
    tenant: Tenant,
    products: List<Product>,
    invoices: List<Invoice>,
    notifications: List<AppNotification>,
    auditLogs: List<AuditLog>,
    aiState: AiUiState,
    onNavigatePos: () -> Unit,
    onNavigateProducts: () -> Unit,
    onNavigateScanner: () -> Unit,
    onNavigateAlerts: () -> Unit,
    onNavigateAudit: () -> Unit,
    onRunAiInsight: () -> Unit,
    onScanLowStock: () -> Unit
) {
    val grossSales = invoices.sumOf { it.grandTotal }
    val unpaidDue = invoices.sumOf { it.balanceDue }
    val stockValue = products.sumOf { it.currentStock * it.purchasePrice }
    val lowStockProducts = products.filter { it.currentStock <= it.minStock }
    val unreadAlerts = notifications.count { !it.readStatus }

    val cashSales = invoices.filter { it.paymentMode == "CASH" }.sumOf { it.grandTotal }
    val upiSales = invoices.filter { it.paymentMode == "UPI" }.sumOf { it.grandTotal }
    val cardSales = invoices.filter { it.paymentMode == "CARD" }.sumOf { it.grandTotal }
    val creditSales = invoices.filter { it.paymentMode == "CREDIT" || it.paymentStatus == "UNPAID" }.sumOf { it.grandTotal }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Quick Action Row
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    QuickActionPill("Fast POS", Icons.Rounded.PointOfSale, ElectricBlue, "quick_pos", onNavigatePos)
                }
                item {
                    QuickActionPill("Scan Code", Icons.Rounded.QrCodeScanner, CyanGlow, "quick_scan", onNavigateScanner)
                }
                item {
                    QuickActionPill("Stock Check", Icons.Rounded.NotificationsActive, AmberWarning, "quick_scan_stock", onScanLowStock)
                }
                item {
                    QuickActionPill("Audit Trail", Icons.Rounded.VerifiedUser, EmeraldSuccess, "quick_audit", onNavigateAudit)
                }
            }
        }

        // KPI Bento Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiTile(
                        label = "Gross Sales",
                        value = formatInrCompact(grossSales),
                        subtitle = "${invoices.size} invoices • Due ${formatInrCompact(unpaidDue)}",
                        icon = Icons.Rounded.CurrencyRupee,
                        accent = ElectricBlue,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigatePos
                    )
                    KpiTile(
                        label = "Inventory Value",
                        value = formatInrCompact(stockValue),
                        subtitle = "${products.size} active SKUs",
                        icon = Icons.Rounded.Inventory2,
                        accent = RoyalViolet,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateProducts
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiTile(
                        label = "Stock Alerts",
                        value = "${lowStockProducts.size}",
                        subtitle = "$unreadAlerts unread notifications",
                        icon = Icons.Rounded.Warning,
                        accent = if (lowStockProducts.isNotEmpty()) AmberWarning else EmeraldSuccess,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateAlerts
                    )
                    KpiTile(
                        label = "Audit Events",
                        value = "${auditLogs.size}",
                        subtitle = "Append-only • Secured",
                        icon = Icons.Rounded.Security,
                        accent = EmeraldSuccess,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateAudit
                    )
                }
            }
        }

        // Low-Latency Gemini 3.5 Flash-Lite AI Copilot Card
        item {
            ClayGlassCard(accentGlow = RoyalViolet) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(
                                    Brush.linearGradient(listOf(RoyalViolet, ElectricBlue)),
                                    RoundedCornerShape(12.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text("Nexora AI Copilot", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Gemini 3.5 Flash-Lite • Low-Latency", style = MaterialTheme.typography.bodySmall, color = CyanGlow)
                        }
                    }
                    StatusPill("LIVE", EmeraldSuccess)
                }

                Spacer(Modifier.height(12.dp))
                when (aiState) {
                    is AiUiState.Idle -> {
                        Text(
                            text = "Generate instant restock priorities, receivable checks, and audit-risk summaries from ${tenant.name}'s live Firestore data.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    is AiUiState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = CyanGlow)
                            Text("Analyzing inventory & audit trail...", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                    is AiUiState.Streaming -> {
                        Text(text = aiState.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    }
                    is AiUiState.Success -> {
                        Text(text = aiState.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    }
                    is AiUiState.Error -> {
                        Text(text = aiState.message, style = MaterialTheme.typography.bodySmall, color = CrimsonError)
                    }
                }
                Spacer(Modifier.height(14.dp))
                PrimaryGradientButton(
                    text = if (aiState is AiUiState.Success) "Refresh Instant Brief" else "Analyze ERP Now",
                    icon = Icons.Rounded.Refresh,
                    tag = "ai_insight_button",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = aiState !is AiUiState.Loading && aiState !is AiUiState.Streaming,
                    onClick = onRunAiInsight
                )
            }
        }

        // Payment Mix Canvas Chart
        item {
            ClayGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.TrendingUp, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(20.dp))
                        Text("Payment Mode Mix", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Text(formatInrCompact(grossSales), style = MaterialTheme.typography.labelMedium, color = CyanGlow)
                }
                Spacer(Modifier.height(14.dp))
                val total = (cashSales + upiSales + cardSales + creditSales).coerceAtLeast(1.0)
                val bars = listOf(
                    Triple("UPI", upiSales, ElectricBlue),
                    Triple("CASH", cashSales, EmeraldSuccess),
                    Triple("CARD", cardSales, RoyalViolet),
                    Triple("CREDIT", creditSales, AmberWarning)
                )
                bars.forEach { (label, amount, color) ->
                    val ratio = (amount / total).toFloat().coerceIn(0f, 1f)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                            modifier = Modifier.width(62.dp)
                        )
                        Canvas(
                            modifier = Modifier
                                .weight(1f)
                                .height(10.dp)
                        ) {
                            drawRoundRect(
                                color = SurfaceElevated,
                                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                                size = size
                            )
                            if (ratio > 0f) {
                                drawRoundRect(
                                    color = color,
                                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                                    topLeft = Offset.Zero,
                                    size = Size(size.width * ratio, size.height)
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            formatInrCompact(amount),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                            modifier = Modifier.width(74.dp)
                        )
                    }
                }
            }
        }

        // Low-Stock Immediate Attention Section
        if (lowStockProducts.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Low-Stock Threshold Breaches",
                    subtitle = "Automatically flagged during stock deductions",
                    actionLabel = "View Alerts",
                    onAction = onNavigateAlerts
                )
            }
            items(lowStockProducts.take(4), key = { it.id }) { prod ->
                val isOos = prod.currentStock <= 0L
                val color = if (isOos) CrimsonError else AmberWarning
                ClayGlassCard(
                    accentGlow = color,
                    onClick = onNavigateProducts,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(prod.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("SKU: ${prod.sku} • Min limit: ${prod.minStock} ${prod.unit}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Spacer(Modifier.width(8.dp))
                        StatusPill(
                            text = if (isOos) "OUT OF STOCK" else "${prod.currentStock} LEFT",
                            color = color
                        )
                    }
                }
            }
        }

        // Recent Immutable Audit Events
        item {
            SectionHeader(
                title = "Recent Audit Trail",
                subtitle = "Tamper-proof backend activity log",
                actionLabel = "Open Log",
                onAction = onNavigateAudit
            )
        }
        if (auditLogs.isEmpty()) {
            item {
                ClayGlassCard {
                    Text(
                        "No audit events recorded yet. Every stock change, sale, permission update, delete, or ledger posting is recorded here automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        } else {
            items(auditLogs.take(4), key = { it.id }) { log ->
                val accent = when (log.severity) {
                    "CRITICAL" -> CrimsonError
                    "WARNING" -> AmberWarning
                    else -> ElectricBlue
                }
                ClayGlassCard(onClick = onNavigateAudit, contentPadding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(accent, CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(log.summary, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${log.action} • ${formatTimestamp(log.timestamp)}", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.14f),
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .testTag(tag)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
        }
    }
}
