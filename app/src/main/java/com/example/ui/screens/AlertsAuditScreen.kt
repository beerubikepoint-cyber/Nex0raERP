package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppNotification
import com.example.data.AuditLog
import com.example.data.Tenant
import com.example.ui.components.ClayGlassCard
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SurfaceNavy
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.utils.ExportManager
import com.example.utils.formatTimestamp

@Composable
fun AlertsAuditScreen(
    initialTab: Int = 0,
    tenant: Tenant,
    notifications: List<AppNotification>,
    auditLogs: List<AuditLog>,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onRunThresholdScan: () -> Unit
) {
    val context = LocalContext.current
    var tab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var actionFilter by remember { mutableStateOf("ALL") }
    var auditSearch by remember { mutableStateOf("") }
    var expandedLogId by remember { mutableStateOf<String?>(null) }

    val unreadCount = notifications.count { !it.readStatus }

    val filteredLogs = remember(auditLogs, actionFilter, auditSearch) {
        auditLogs.filter { log ->
            val matchAction = actionFilter == "ALL" || log.action.contains(actionFilter, ignoreCase = true)
            val matchSearch = auditSearch.isBlank() ||
                log.summary.contains(auditSearch, ignoreCase = true) ||
                log.details.contains(auditSearch, ignoreCase = true) ||
                log.userId.contains(auditSearch, ignoreCase = true) ||
                log.action.contains(auditSearch, ignoreCase = true)
            matchAction && matchSearch
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab, containerColor = SurfaceNavy) {
            Tab(
                selected = tab == 0,
                onClick = { tab = 0 },
                modifier = Modifier.testTag("alerts_tab"),
                text = { Text("Stock Alerts ($unreadCount)") }
            )
            Tab(
                selected = tab == 1,
                onClick = { tab = 1 },
                modifier = Modifier.testTag("audit_tab"),
                text = { Text("Audit Trail (${auditLogs.size})") }
            )
        }

        if (tab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryGradientButton(
                            text = "Run Threshold Scan",
                            icon = Icons.Rounded.Radar,
                            tag = "run_stock_scan_button",
                            modifier = Modifier.weight(1f),
                            onClick = onRunThresholdScan
                        )
                        OutlinedButton(
                            onClick = onMarkAllRead,
                            enabled = unreadCount > 0,
                            modifier = Modifier.height(50.dp)
                        ) {
                            Icon(Icons.Rounded.DoneAll, contentDescription = "Mark All Read", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (notifications.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.NotificationsActive,
                            title = "All Stock Levels Healthy",
                            description = "When a sale or deduction drops any SKU to its minimum stock limit, Nexora automatically triggers an in-app alert here."
                        )
                    }
                } else {
                    items(notifications, key = { it.id }) { notif ->
                        val color = when (notif.severity) {
                            "CRITICAL" -> CrimsonError
                            "WARNING" -> AmberWarning
                            else -> ElectricBlue
                        }
                        ClayGlassCard(
                            accentGlow = if (!notif.readStatus) color else null,
                            onClick = { if (!notif.readStatus) onMarkRead(notif.id) },
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(notif.alertType.replace("_", " "), color)
                                Text(
                                    formatTimestamp(notif.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                notif.title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = if (!notif.readStatus) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = TextPrimary
                            )
                            Text(notif.message, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            if (notif.productId.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Stock: ${notif.currentStock}  •  Min Limit: ${notif.minStock}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = color
                                )
                            }
                            if (!notif.readStatus) {
                                TextButton(
                                    onClick = { onMarkRead(notif.id) },
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text("Acknowledge / Mark Read", color = CyanGlow)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    ClayGlassCard(accentGlow = EmeraldSuccess, contentPadding = PaddingValues(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(18.dp))
                                Column {
                                    Text("Immutable Append-Only Audit Trail", style = MaterialTheme.typography.titleSmall, color = EmeraldSuccess)
                                    Text("Firestore rules block all update & delete mutations.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                            OutlinedButton(
                                onClick = { ExportManager.exportAuditCsv(context, tenant.name, filteredLogs) },
                                enabled = filteredLogs.isNotEmpty()
                            ) {
                                Icon(Icons.Rounded.FileDownload, contentDescription = "Export Audit CSV", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("CSV")
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = auditSearch,
                        onValueChange = { auditSearch = it },
                        placeholder = { Text("Search action, user ID, summary...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("audit_search_input")
                    )
                }

                item {
                    val filters = listOf(
                        "ALL" to "All",
                        "STOCK_ADJUSTMENT" to "Stock",
                        "PERMISSION_CHANGE" to "Roles",
                        "INVOICE_DELETED" to "Deletes",
                        "FINANCIAL_POSTING" to "Ledger",
                        "SALE_CREATED" to "Sales"
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(filters) { (key, label) ->
                            FilterChip(
                                selected = actionFilter == key,
                                onClick = { actionFilter = key },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                if (filteredLogs.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.VerifiedUser,
                            title = "No Audit Entries Match",
                            description = "Sensitive actions (stock adjustments, permission changes, invoice deletions, financial postings) automatically log here."
                        )
                    }
                } else {
                    items(filteredLogs, key = { it.id }) { log ->
                        val color = when (log.severity) {
                            "CRITICAL" -> CrimsonError
                            "WARNING" -> AmberWarning
                            else -> ElectricBlue
                        }
                        val expanded = expandedLogId == log.id
                        ClayGlassCard(
                            accentGlow = if (log.severity == "CRITICAL") CrimsonError else RoyalViolet.copy(alpha = 0.7f),
                            onClick = { expandedLogId = if (expanded) null else log.id },
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(log.action, color)
                                Text(formatTimestamp(log.timestamp), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(log.summary, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(
                                "Actor: ${log.actorRole} • Entity: ${log.entityType}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            AnimatedVisibility(visible = expanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 10.dp)
                                        .background(SurfaceNavy, RoundedCornerShape(10.dp))
                                        .border(1.dp, color.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text("Tenant ID: ${log.tenantId}", style = MaterialTheme.typography.labelMedium, color = CyanGlow)
                                    Text("User ID: ${log.userId}", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                                    if (log.userEmail.isNotBlank()) {
                                        Text("Email: ${log.userEmail}", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                                    }
                                    Text("Entity ID: ${log.entityId}", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                                    if (log.details.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text("Details: ${log.details}", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
