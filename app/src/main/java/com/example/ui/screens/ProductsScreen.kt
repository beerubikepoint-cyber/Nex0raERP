package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Branch
import com.example.data.Product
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
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.utils.BarcodeGenerator
import com.example.utils.formatInr

@Composable
fun ProductsScreen(
    products: List<Product>,
    branches: List<Branch>,
    onCreateProduct: (
        name: String, sku: String, category: String, brand: String, hsnCode: String,
        purchasePrice: Double, sellingPrice: Double, mrp: Double, gstRate: Double,
        unit: String, openingStock: Long, minStock: Long, rack: String, shelf: String,
        warehouseId: String
    ) -> Unit,
    onAdjustStock: (productId: String, txType: String, deltaQty: Long, notes: String) -> Unit,
    onDeleteProduct: (Product) -> Unit,
    onAddToCart: (Product) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") } // ALL, LOW, OUT
    var showAddDialog by remember { mutableStateOf(false) }
    var adjustTarget by remember { mutableStateOf<Product?>(null) }
    var labelTarget by remember { mutableStateOf<Product?>(null) }

    val filtered = remember(products, query, filter) {
        products.filter { p ->
            val matchText = query.isBlank() ||
                p.name.contains(query, ignoreCase = true) ||
                p.sku.contains(query, ignoreCase = true) ||
                p.barcode.contains(query, ignoreCase = true) ||
                p.category.contains(query, ignoreCase = true)
            val matchFilter = when (filter) {
                "LOW" -> p.lowStockFlag
                "OUT" -> p.outOfStockFlag
                else -> true
            }
            matchText && matchFilter
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search name, SKU, barcode...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("product_search_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = filter == "ALL",
                        onClick = { filter = "ALL" },
                        label = { Text("All (${products.size})") }
                    )
                    FilterChip(
                        selected = filter == "LOW",
                        onClick = { filter = "LOW" },
                        label = { Text("Low (${products.count { it.lowStockFlag }})") }
                    )
                    FilterChip(
                        selected = filter == "OUT",
                        onClick = { filter = "OUT" },
                        label = { Text("Out (${products.count { it.outOfStockFlag }})") }
                    )
                }
            }

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Inventory2,
                        title = if (products.isEmpty()) "No Products Yet" else "No Matches Found",
                        description = if (products.isEmpty())
                            "Add your first SKU to auto-generate Code 128 barcodes, QR labels, and real-time low-stock monitoring."
                        else "Try clearing your search or filter.",
                        actionLabel = if (products.isEmpty()) "Add First Product" else null,
                        onAction = { showAddDialog = true }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { prod ->
                        val statusColor = when {
                            prod.outOfStockFlag -> CrimsonError
                            prod.lowStockFlag -> AmberWarning
                            else -> EmeraldSuccess
                        }
                        val statusText = when {
                            prod.outOfStockFlag -> "OUT OF STOCK"
                            prod.lowStockFlag -> "LOW STOCK"
                            else -> "IN STOCK"
                        }
                        ClayGlassCard(
                            accentGlow = if (prod.currentStock <= prod.minStock) statusColor else null,
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        prod.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "SKU: ${prod.sku} • ${prod.category}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CyanGlow
                                    )
                                }
                                StatusPill(statusText, statusColor)
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Sell", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    Text(formatInr(prod.sellingPrice), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                                }
                                Column {
                                    Text("Stock / Min", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    Text("${prod.currentStock} / ${prod.minStock} ${prod.unit}", style = MaterialTheme.typography.titleSmall, color = statusColor)
                                }
                                Column {
                                    Text("GST", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    Text("${prod.gstRate.toInt()}%", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { adjustTarget = prod }) {
                                        Icon(Icons.Rounded.SwapVert, contentDescription = "Adjust Stock", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Adjust")
                                    }
                                    OutlinedButton(onClick = { labelTarget = prod }) {
                                        Icon(Icons.Rounded.QrCode2, contentDescription = "Barcode Label", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Labels")
                                    }
                                }
                                Row {
                                    IconButton(onClick = { onAddToCart(prod) }) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Add to POS Cart", tint = ElectricBlue)
                                    }
                                    IconButton(onClick = { onDeleteProduct(prod) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Product", tint = CrimsonError)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = ElectricBlue,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("add_product_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add Product")
        }
    }

    if (showAddDialog) {
        AddProductDialog(
            branches = branches,
            onDismiss = { showAddDialog = false },
            onSave = { name, sku, cat, brand, hsn, buy, sell, mrp, gst, unit, open, min, rack, shelf, whId ->
                onCreateProduct(name, sku, cat, brand, hsn, buy, sell, mrp, gst, unit, open, min, rack, shelf, whId)
                showAddDialog = false
            }
        )
    }

    adjustTarget?.let { target ->
        AdjustStockDialog(
            product = target,
            onDismiss = { adjustTarget = null },
            onSubmit = { type, delta, notes ->
                onAdjustStock(target.id, type, delta, notes)
                adjustTarget = null
            }
        )
    }

    labelTarget?.let { target ->
        BarcodeLabelStudioDialog(product = target, onDismiss = { labelTarget = null })
    }
}

@Composable
private fun AddProductDialog(
    branches: List<Branch>,
    onDismiss: () -> Unit,
    onSave: (
        String, String, String, String, String, Double, Double, Double, Double,
        String, Long, Long, String, String, String
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var sku by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Electronics") }
    var brand by remember { mutableStateOf("") }
    var hsn by remember { mutableStateOf("") }
    var buyPrice by remember { mutableStateOf("") }
    var sellPrice by remember { mutableStateOf("") }
    var gstRate by remember { mutableStateOf("18") }
    var unit by remember { mutableStateOf("pcs") }
    var openingStock by remember { mutableStateOf("20") }
    var minStock by remember { mutableStateOf("5") }
    var rack by remember { mutableStateOf("") }
    var shelf by remember { mutableStateOf("") }
    val defaultWh = branches.firstOrNull { it.locationType == "WAREHOUSE" }?.id.orEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceNavy,
        title = { Text("Add New Product", color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(name, { name = it }, label = { Text("Product Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("prod_name_input"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(sku, { sku = it }, label = { Text("SKU (auto)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(category, { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(brand, { brand = it }, label = { Text("Brand") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(hsn, { hsn = it }, label = { Text("HSN Code") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(buyPrice, { buyPrice = it }, label = { Text("Buy ₹ *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(sellPrice, { sellPrice = it }, label = { Text("Sell ₹ *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(gstRate, { gstRate = it }, label = { Text("GST %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(unit, { unit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(openingStock, { openingStock = it }, label = { Text("Opening Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(minStock, { minStock = it }, label = { Text("Min Alert Limit") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(rack, { rack = it }, label = { Text("Rack") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(shelf, { shelf = it }, label = { Text("Shelf") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Text("Code 128 Barcode & QR payload are auto-generated on save.", style = MaterialTheme.typography.labelSmall, color = CyanGlow)
            }
        },
        confirmButton = {
            PrimaryGradientButton(
                text = "Save Product",
                onClick = {
                    val sell = sellPrice.toDoubleOrNull() ?: 0.0
                    val buy = buyPrice.toDoubleOrNull() ?: 0.0
                    if (name.isNotBlank()) {
                        onSave(
                            name, sku, category, brand, hsn, buy, sell, sell,
                            gstRate.toDoubleOrNull() ?: 18.0, unit,
                            openingStock.toLongOrNull() ?: 0L, minStock.toLongOrNull() ?: 5L,
                            rack, shelf, defaultWh
                        )
                    }
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
private fun AdjustStockDialog(
    product: Product,
    onDismiss: () -> Unit,
    onSubmit: (txType: String, deltaQty: Long, notes: String) -> Unit
) {
    val types = listOf("STOCK_IN" to true, "STOCK_OUT" to false, "DAMAGED" to false, "EXPIRED" to false)
    var selectedType by remember { mutableStateOf("STOCK_OUT") }
    var isAddition by remember { mutableStateOf(false) }
    var qtyStr by remember { mutableStateOf("1") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceNavy,
        title = { Text("Adjust Stock — ${product.sku}", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Current: ${product.currentStock} ${product.unit} • Min Alert Limit: ${product.minStock}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberWarning
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    types.take(2).forEach { (type, add) ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type; isAddition = add },
                            label = { Text(if (add) "Stock In" else "Stock Out") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    types.drop(2).forEach { (type, add) ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type; isAddition = add },
                            label = { Text(type.lowercase().replaceFirstChar { it.uppercase() }) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedTextField(
                    value = qtyStr,
                    onValueChange = { qtyStr = it },
                    label = { Text("Quantity (${product.unit})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Reason / Audit Notes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val qty = qtyStr.toLongOrNull() ?: 0L
                val projected = if (isAddition) product.currentStock + qty else product.currentStock - qty
                if (!isAddition && projected <= product.minStock && qty > 0) {
                    StatusPill(
                        text = if (projected <= 0) "WILL TRIGGER CRITICAL OUT-OF-STOCK ALERT" else "WILL TRIGGER LOW-STOCK ALERT ($projected left)",
                        color = if (projected <= 0) CrimsonError else AmberWarning
                    )
                }
            }
        },
        confirmButton = {
            PrimaryGradientButton(
                text = "Commit & Audit",
                onClick = {
                    val qty = qtyStr.toLongOrNull() ?: 0L
                    if (qty > 0L) {
                        onSubmit(selectedType, if (isAddition) qty else -qty, notes)
                    }
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
private fun BarcodeLabelStudioDialog(product: Product, onDismiss: () -> Unit) {
    val barcodeBmp = remember(product.barcode) { BarcodeGenerator.createBarcodeBitmap(product.barcode) }
    val qrBmp = remember(product.qrPayload) {
        BarcodeGenerator.createQrBitmap(product.qrPayload.ifBlank { "NXR:${product.sku}" })
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceNavy,
        title = { Text("Barcode & QR Label Studio", color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White, RoundedCornerShape(16.dp))
                    .border(2.dp, RoyalViolet, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(product.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color(0xFF0A1020))
                Text("SKU: ${product.sku}  •  MRP: ${formatInr(product.sellingPrice)}", style = MaterialTheme.typography.labelMedium, color = Color(0xFF334155))
                barcodeBmp?.let {
                    Image(
                        bitmap = it.asImageBitmap(),
                        contentDescription = "Code 128 Barcode",
                        modifier = Modifier.fillMaxWidth().height(74.dp)
                    )
                }
                Text(product.barcode, style = MaterialTheme.typography.labelMedium, color = Color.Black)
                qrBmp?.let {
                    Image(
                        bitmap = it.asImageBitmap(),
                        contentDescription = "Product QR Code",
                        modifier = Modifier.size(130.dp)
                    )
                }
                Text(product.qrPayload.ifBlank { "NXR:${product.sku}" }, style = MaterialTheme.typography.labelSmall, color = Color(0xFF475569))
            }
        },
        confirmButton = {
            PrimaryGradientButton(text = "Done", onClick = onDismiss)
        }
    )
}
