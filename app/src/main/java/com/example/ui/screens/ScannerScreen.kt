package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.Product
import com.example.ui.components.ClayGlassCard
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.utils.BarcodeScannerAnalyzer
import com.example.utils.formatInr
import java.util.concurrent.Executors

@Composable
fun ScannerScreen(
    scanHistory: List<String>,
    onLookupCode: (String) -> Product?,
    onAddToCart: (Product) -> Unit,
    onQuickStockAdjust: (productId: String, txType: String, deltaQty: Long, notes: String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var manualCode by remember { mutableStateOf("") }
    var lastRawCode by remember { mutableStateOf<String?>(null) }
    var matchedProduct by remember { mutableStateOf<Product?>(null) }

    val toneGenerator = remember {
        try { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70) } catch (_: Exception) { null }
    }
    DisposableEffect(Unit) {
        onDispose { toneGenerator?.release() }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    fun handleDetected(code: String) {
        lastRawCode = code
        toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 120)
        matchedProduct = onLookupCode(code)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            if (hasCameraPermission) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(22.dp))
                        .border(2.dp, CyanGlow.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
                ) {
                    val executor = remember { Executors.newSingleThreadExecutor() }
                    DisposableEffect(Unit) { onDispose { executor.shutdown() } }

                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx -> PreviewView(ctx) },
                        update = { previewView ->
                            val providerFuture = ProcessCameraProvider.getInstance(context)
                            providerFuture.addListener({
                                try {
                                    val provider = providerFuture.get()
                                    val preview = Preview.Builder().build().also {
                                        it.setSurfaceProvider(previewView.surfaceProvider)
                                    }
                                    val analysis = ImageAnalysis.Builder()
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()
                                        .also {
                                            it.setAnalyzer(executor, BarcodeScannerAnalyzer { code ->
                                                previewView.post { handleDetected(code) }
                                            })
                                        }
                                    val selector = CameraSelector.Builder()
                                        .requireLensFacing(lensFacing)
                                        .build()
                                    provider.unbindAll()
                                    provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                                } catch (_: Exception) {
                                    // Camera unavailable on some virtual devices
                                }
                            }, ContextCompat.getMainExecutor(context))
                        }
                    )

                    // Viewfinder reticle
                    Box(
                        modifier = Modifier
                            .size(190.dp, 130.dp)
                            .align(Alignment.Center)
                            .border(2.dp, CyanGlow, RoundedCornerShape(14.dp))
                    )
                    IconButton(
                        onClick = {
                            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK)
                                CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
                        },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .background(Color(0xAA0A1020), RoundedCornerShape(12.dp))
                    ) {
                        Icon(Icons.Rounded.Cameraswitch, contentDescription = "Switch Camera", tint = Color.White)
                    }
                    StatusPill(
                        text = "ZXING LIVE SCANNER",
                        color = EmeraldSuccess,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(12.dp)
                    )
                }
            } else {
                ClayGlassCard(accentGlow = CyanGlow) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(44.dp))
                        Text("Camera Access Required", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            "Grant camera permission to scan Code 128 barcodes and QR labels live, or use manual SKU / USB scanner input below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        PrimaryGradientButton(
                            text = "Enable Camera Scanner",
                            icon = Icons.Rounded.QrCodeScanner,
                            tag = "grant_camera_button",
                            onClick = { permLauncher.launch(Manifest.permission.CAMERA) }
                        )
                    }
                }
            }
        }

        // Manual / USB keyboard-wedge input
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = manualCode,
                    onValueChange = { manualCode = it },
                    placeholder = { Text("Enter barcode / SKU / QR...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).testTag("manual_scan_input")
                )
                Button(
                    onClick = {
                        if (manualCode.isNotBlank()) {
                            handleDetected(manualCode)
                            manualCode = ""
                        }
                    },
                    modifier = Modifier.height(52.dp)
                ) { Text("Lookup") }
            }
        }

        // Lookup result card
        lastRawCode?.let { raw ->
            item {
                val prod = matchedProduct
                if (prod != null) {
                    val stockColor = when {
                        prod.outOfStockFlag -> CrimsonError
                        prod.lowStockFlag -> AmberWarning
                        else -> EmeraldSuccess
                    }
                    ClayGlassCard(accentGlow = stockColor) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(prod.name, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                                Text("SKU: ${prod.sku} • Barcode: ${prod.barcode}", style = MaterialTheme.typography.labelMedium, color = CyanGlow)
                            }
                            StatusPill("${prod.currentStock} ${prod.unit}", stockColor)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Buy: ${formatInr(prod.purchasePrice)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Text("Sell: ${formatInr(prod.sellingPrice)}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                            Text("Min: ${prod.minStock}", style = MaterialTheme.typography.bodySmall, color = AmberWarning)
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryGradientButton(
                                text = "Add to Cart",
                                icon = Icons.Rounded.AddShoppingCart,
                                modifier = Modifier.weight(1f),
                                onClick = { onAddToCart(prod) }
                            )
                            OutlinedButton(
                                onClick = { onQuickStockAdjust(prod.id, "STOCK_IN", 1L, "Scanner Stock In") },
                                modifier = Modifier.height(50.dp)
                            ) { Text("+1 In") }
                            OutlinedButton(
                                onClick = { onQuickStockAdjust(prod.id, "STOCK_OUT", -1L, "Scanner Stock Out") },
                                modifier = Modifier.height(50.dp)
                            ) { Text("-1 Out") }
                        }
                    }
                } else {
                    ClayGlassCard(accentGlow = AmberWarning) {
                        Text("No product matched \"$raw\"", style = MaterialTheme.typography.titleSmall, color = AmberWarning)
                        Text("Verify the barcode or add this SKU inside Products.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }

        if (scanHistory.isNotEmpty()) {
            item {
                Text("Recent Scans", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(scanHistory) { code ->
                        OutlinedButton(onClick = { handleDetected(code) }) {
                            Text(code, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}
