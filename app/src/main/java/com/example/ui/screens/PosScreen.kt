package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingCartCheckout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CartItem
import com.example.data.Invoice
import com.example.data.Product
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
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SurfaceNavy
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.utils.ExportManager
import com.example.utils.formatDate
import com.example.utils.formatInr

@Composable
fun PosScreen(
    tenant: Tenant,
    products: List<Product>,
    cart: List<CartItem>,
    invoices: List<Invoice>,
    lastInvoice: Invoice?,
    onClearLastInvoice: () -> Unit,
    onAddToCart: (Product) -> Unit,
    onUpdateCartQty: (String, Int) -> Unit,
    onClearCart: () -> Unit,
    onBarcodeSubmit: (String) -> Product?,
    onOpenScanner: () -> Unit,
    onCheckout: (
        customerName: String, customerPhone: String, customerGstin: String,
        paymentMode: String, discountAmount: Double, amountPaid: Double, interState: Boolean
    ) -> Unit,
    onDeleteInvoice: (Invoice) -> Unit
) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var barcodeInput by remember { mutableStateOf("") }
    var customerName by remember { mutableStateOf("Walk-in Customer") }
    var customerPhone by remember { mutableStateOf("") }
    var discountStr by remember { mutableStateOf("0") }
    var paymentMode by remember { mutableStateOf("UPI") }
    var interState by remember { mutableStateOf(false) }
    var paidInput by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf<Invoice?>(null) }

    val subtotal = cart.sumOf { it.lineSubtotal }
    val discount = (discountStr.toDoubleOrNull() ?: 0.0).coerceIn(0.0, subtotal)
    val taxFactor = if (subtotal > 0.0) (subtotal - discount) / subtotal else 1.0
    val taxTotal = cart.sumOf { it.lineTax * taxFactor }
    val grandTotal = (subtotal - discount + taxTotal).coerceAtLeast(0.0)

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab, containerColor = SurfaceNavy) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("POS Billing (${cart.sumOf { it.quantity }})") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Invoices (${invoices.size})") })
        }

        if (tab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Scanner-ready barcode input
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = barcodeInput,
                            onValueChange = { barcodeInput = it },
                            placeholder = { Text("Scan barcode / SKU...") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).testTag("pos_barcode_input")
                        )
                        OutlinedButton(
                            onClick = {
                                val hit = onBarcodeSubmit(barcodeInput)
                                if (hit != null) {
                                    onAddToCart(hit)
                                    barcodeInput = ""
                                }
                            },
                            modifier = Modifier.height(52.dp)
                        ) { Text("Add") }
                        IconButton(
                            onClick = onOpenScanner,
                            modifier = Modifier
                                .size(50.dp)
                                .background(ElectricBlue.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
                                .border(1.dp, ElectricBlue.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        ) {
                            Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Open Camera Scanner", tint = CyanGlow)
                        }
                    }
                }

                // Quick product picker strip
                if (products.isNotEmpty()) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(products.take(15), key = { it.id }) { prod ->
                                val disabled = prod.currentStock <= 0L
                                ClayGlassCard(
                                    modifier = Modifier.width(156.dp),
                                    accentGlow = if (disabled) CrimsonError else ElectricBlue,
                                    contentPadding = PaddingValues(10.dp),
                                    onClick = if (!disabled) ({ onAddToCart(prod) }) else null
                                ) {
                                    Text(prod.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(formatInr(prod.sellingPrice), style = MaterialTheme.typography.labelLarge, color = CyanGlow)
                                    Text(
                                        "${prod.currentStock} ${prod.unit} left",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (prod.currentStock <= prod.minStock) AmberWarning else TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Cart items
                if (cart.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.PointOfSale,
                            title = "POS Cart is Empty",
                            description = "Tap a product above, enter a SKU/barcode, or launch the live camera scanner to bill fast."
                        )
                    }
                } else {
                    items(cart, key = { it.product.id }) { item ->
                        ClayGlassCard(contentPadding = PaddingValues(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.product.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${formatInr(item.unitPrice)} + ${item.product.gstRate.toInt()}% GST", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { onUpdateCartQty(item.product.id, -1) }) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity", tint = AmberWarning)
                                    }
                                    Text("${item.quantity}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    IconButton(onClick = { onUpdateCartQty(item.product.id, 1) }) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Increase quantity", tint = EmeraldSuccess)
                                    }
                                }
                                Text(formatInr(item.lineTotal), style = MaterialTheme.typography.labelLarge, color = CyanGlow)
                            }
                        }
                    }

                    // Checkout summary card
                    item {
                        ClayGlassCard(accentGlow = RoyalViolet) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(customerName, { customerName = it }, label = { Text("Customer") }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(customerPhone, { customerPhone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.weight(0.8f))
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(discountStr, { discountStr = it }, label = { Text("Discount ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(paidInput, { paidInput = it }, label = { Text("Paid ₹ (blank=full)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(listOf("UPI", "CASH", "CARD", "BANK", "CREDIT")) { mode ->
                                    FilterChip(
                                        selected = paymentMode == mode,
                                        onClick = {
                                            paymentMode = mode
                                            if (mode == "CREDIT") paidInput = "0" else if (paidInput == "0") paidInput = ""
                                        },
                                        label = { Text(mode) }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Inter-state IGST (off = CGST + SGST)", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                Switch(checked = interState, onCheckedChange = { interState = it })
                            }
                            HorizontalDivider(color = GlassBorder, modifier = Modifier.padding(vertical = 8.dp))
                            SummaryRow("Subtotal", formatInr(subtotal))
                            if (discount > 0) SummaryRow("Discount", "- ${formatInr(discount)}")
                            if (interState) SummaryRow("IGST", formatInr(taxTotal))
                            else {
                                SummaryRow("CGST", formatInr(taxTotal / 2))
                                SummaryRow("SGST", formatInr(taxTotal / 2))
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Grand Total", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                                Text(formatInr(grandTotal), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = EmeraldSuccess)
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = onClearCart, modifier = Modifier.height(50.dp)) { Text("Clear") }
                                PrimaryGradientButton(
                                    text = "Bill & Deduct Stock",
                                    icon = Icons.Rounded.ShoppingCartCheckout,
                                    tag = "pos_checkout_button",
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val paid = if (paymentMode == "CREDIT" && paidInput.isBlank()) 0.0
                                        else paidInput.toDoubleOrNull() ?: grandTotal
                                        onCheckout(customerName, customerPhone, "", paymentMode, discount, paid, interState)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            if (invoices.isEmpty()) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyStatePanel(
                        icon = Icons.Rounded.ReceiptLong,
                        title = "No Invoices Yet",
                        description = "Complete a POS checkout to generate GST-ready invoices with automatic ledger postings and audit logs."
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(invoices, key = { it.id }) { inv ->
                        val color = when (inv.paymentStatus) {
                            "PAID" -> EmeraldSuccess
                            "PARTIAL" -> AmberWarning
                            else -> CrimsonError
                        }
                        ClayGlassCard(accentGlow = if (inv.paymentStatus != "PAID") color else null, contentPadding = PaddingValues(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(inv.invoiceNumber, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = CyanGlow)
                                    Text("${inv.customerName} • ${formatDate(inv.createdAt)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                                StatusPill(inv.paymentStatus, color)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(inv.itemsSummary, style = MaterialTheme.typography.bodySmall, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Total: ${formatInr(inv.grandTotal)}" + if (inv.balanceDue > 0) " (Due ${formatInr(inv.balanceDue)})" else "",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary
                                )
                                Row {
                                    IconButton(onClick = { ExportManager.exportInvoicePdf(context, tenant, inv) }) {
                                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Export PDF Invoice", tint = ElectricBlue)
                                    }
                                    IconButton(onClick = { confirmDelete = inv }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Invoice", tint = CrimsonError)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    lastInvoice?.let { inv ->
        AlertDialog(
            onDismissRequest = onClearLastInvoice,
            containerColor = SurfaceNavy,
            title = { Text("Invoice ${inv.invoiceNumber} Saved", color = EmeraldSuccess) },
            text = {
                Text(
                    "Total ${formatInr(inv.grandTotal)} billed to ${inv.customerName}. Stock deducted atomically, double-entry journal posted, and audit trail logged.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                PrimaryGradientButton(
                    text = "Share PDF",
                    icon = Icons.Rounded.PictureAsPdf,
                    onClick = {
                        ExportManager.exportInvoicePdf(context, tenant, inv)
                        onClearLastInvoice()
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = onClearLastInvoice) { Text("Close", color = TextSecondary) }
            }
        )
    }

    confirmDelete?.let { inv ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            containerColor = SurfaceNavy,
            title = { Text("Delete ${inv.invoiceNumber}?", color = CrimsonError) },
            text = {
                Text(
                    "This sensitive action will permanently delete the invoice and record a CRITICAL INVOICE_DELETED entry in the immutable audit trail.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                PrimaryGradientButton(
                    text = "Delete & Audit",
                    onClick = {
                        onDeleteInvoice(inv)
                        confirmDelete = null
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
    }
}
