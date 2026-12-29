package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.SurfaceNavy
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun BusinessOnboardingDialog(
    dismissible: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (
        name: String,
        businessType: String,
        city: String,
        state: String,
        phone: String,
        gstin: String,
        invoicePrefix: String,
        defaultGstRate: Double
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("Retail & Wholesale") }
    var city by remember { mutableStateOf("") }
    var state by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var gstin by remember { mutableStateOf("") }
    var prefix by remember { mutableStateOf("NX") }
    var gstRate by remember { mutableStateOf("18") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (dismissible && !isBusy) onDismiss() },
        containerColor = SurfaceNavy,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Icon(Icons.Rounded.Business, contentDescription = null, tint = ElectricBlue)
        },
        title = {
            Text(
                text = if (dismissible) "Create New Business" else "Welcome to Nexora ERP",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Each business runs as an isolated multi-tenant workspace with its own warehouses, GST invoicing, stock alerts, and immutable audit trail.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Business Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("business_name_input")
                )
                OutlinedTextField(
                    value = type,
                    onValueChange = { type = it },
                    label = { Text("Business Type") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text("City") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = state,
                        onValueChange = { state = it },
                        label = { Text("State") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = gstin,
                    onValueChange = { gstin = it },
                    label = { Text("GSTIN (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = prefix,
                        onValueChange = { prefix = it.take(10) },
                        label = { Text("Invoice Prefix") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = gstRate,
                        onValueChange = { gstRate = it },
                        label = { Text("Default GST %") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(Modifier.height(4.dp))
                PrimaryGradientButton(
                    text = if (isBusy) "Creating..." else "Launch Workspace (INR ₹)",
                    enabled = !isBusy,
                    tag = "create_business_button",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        if (name.trim().length < 2) {
                            error = "Please enter a business name (min 2 chars)."
                        } else {
                            onCreate(
                                name, type, city, state, phone, gstin,
                                prefix.ifBlank { "NX" },
                                gstRate.toDoubleOrNull() ?: 18.0
                            )
                        }
                    }
                )
            }
        },
        confirmButton = {},
        dismissButton = if (dismissible) {
            {
                TextButton(onClick = onDismiss, enabled = !isBusy) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        } else null
    )
}
