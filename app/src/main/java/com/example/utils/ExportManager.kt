package com.example.utils

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.AuditLog
import com.example.data.Expense
import com.example.data.Invoice
import com.example.data.LedgerEntry
import com.example.data.Party
import com.example.data.Product
import com.example.data.Purchase
import com.example.data.StockTransaction
import com.example.data.Tenant
import java.io.File
import java.io.FileOutputStream

/** Generates real downloadable/shareable CSV (Excel-compatible) reports and PDF invoices via FileProvider. */
object ExportManager {

    private fun exportDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    private fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    private fun csv(value: Any?): String {
        val s = value?.toString().orEmpty().replace("\"", "\"\"")
        return "\"$s\""
    }

    fun exportFullWorkbookCsv(
        context: Context,
        tenant: Tenant,
        products: List<Product>,
        stockTxs: List<StockTransaction>,
        invoices: List<Invoice>,
        purchases: List<Purchase>,
        parties: List<Party>,
        ledger: List<LedgerEntry>,
        expenses: List<Expense>,
        auditLogs: List<AuditLog>
    ) {
        val sb = StringBuilder()
        sb.appendLine("NEXORA ERP FULL EXPORT - ${tenant.name} (INR)")
        sb.appendLine()
        sb.appendLine("=== PRODUCT MASTER ===")
        sb.appendLine("Name,SKU,Barcode,Category,HSN,BuyPrice,SellPrice,MRP,GSTRate,Stock,MinStock,Status")
        products.forEach {
            sb.appendLine(
                listOf(it.name, it.sku, "'${it.barcode}", it.category, it.hsnCode, it.purchasePrice, it.sellingPrice, it.mrp, it.gstRate, it.currentStock, it.minStock, it.status).joinToString(",") { v -> csv(v) }
            )
        }
        sb.appendLine()
        sb.appendLine("=== SALES REGISTER ===")
        sb.appendLine("InvoiceNo,Customer,Mode,Status,Subtotal,Discount,Tax,GrandTotal,Paid,Due,Date")
        invoices.forEach {
            sb.appendLine(
                listOf(it.invoiceNumber, it.customerName, it.paymentMode, it.paymentStatus, it.subtotal, it.discountAmount, it.taxAmount, it.grandTotal, it.amountPaid, it.balanceDue, formatDate(it.createdAt)).joinToString(",") { v -> csv(v) }
            )
        }
        sb.appendLine()
        sb.appendLine("=== STOCK TRANSACTIONS ===")
        sb.appendLine("Product,SKU,Type,PrevQty,Added,Reduced,NewQty,Ref,Notes,Date")
        stockTxs.forEach {
            sb.appendLine(
                listOf(it.productName, it.sku, it.txType, it.previousQty, it.addedQty, it.reducedQty, it.newQty, it.referenceId, it.notes, formatTimestamp(it.createdAt)).joinToString(",") { v -> csv(v) }
            )
        }
        sb.appendLine()
        sb.appendLine("=== PURCHASES ===")
        sb.appendLine("PONumber,Supplier,Product,Qty,UnitCost,GSTRate,Total,Status")
        purchases.forEach {
            sb.appendLine(
                listOf(it.poNumber, it.supplierName, it.productName, it.quantity, it.unitCost, it.gstRate, it.totalAmount, it.status).joinToString(",") { v -> csv(v) }
            )
        }
        sb.appendLine()
        sb.appendLine("=== CUSTOMERS & SUPPLIERS ===")
        sb.appendLine("Type,Name,Company,Phone,Email,GSTIN,Balance")
        parties.forEach {
            sb.appendLine(
                listOf(it.partyType, it.name, it.company, it.phone, it.email, it.gstin, it.balance).joinToString(",") { v -> csv(v) }
            )
        }
        sb.appendLine()
        sb.appendLine("=== DOUBLE-ENTRY LEDGER ===")
        sb.appendLine("EntryNo,DebitAccount,CreditAccount,Amount,RefType,RefId,Narration,Date")
        ledger.forEach {
            sb.appendLine(
                listOf(it.entryNumber, it.accountDebit, it.accountCredit, it.amount, it.referenceType, it.referenceId, it.narration, formatTimestamp(it.createdAt)).joinToString(",") { v -> csv(v) }
            )
        }
        sb.appendLine()
        sb.appendLine("=== EXPENSES ===")
        sb.appendLine("Category,Description,Amount,Method,Status,Date")
        expenses.forEach {
            sb.appendLine(
                listOf(it.category, it.description, it.amount, it.paymentMethod, it.status, formatDate(it.createdAt)).joinToString(",") { v -> csv(v) }
            )
        }
        sb.appendLine()
        sb.appendLine("=== IMMUTABLE AUDIT TRAIL ===")
        sb.appendLine("Timestamp,TenantId,UserId,UserEmail,Role,Action,EntityType,EntityId,Severity,Summary,Details")
        auditLogs.forEach {
            sb.appendLine(
                listOf(formatTimestamp(it.timestamp), it.tenantId, it.userId, it.userEmail, it.actorRole, it.action, it.entityType, it.entityId, it.severity, it.summary, it.details).joinToString(",") { v -> csv(v) }
            )
        }

        val file = File(exportDir(context), "nexora_erp_export_${tenant.invoicePrefix}.csv")
        file.writeText(sb.toString())
        shareFile(context, file, "text/csv", "Export Nexora ERP Workbook (CSV)")
    }

    fun exportAuditCsv(context: Context, tenantName: String, logs: List<AuditLog>) {
        val sb = StringBuilder()
        sb.appendLine("Timestamp,TenantId,UserId,Email,Role,Action,EntityType,EntityId,Severity,Summary,Details")
        logs.forEach {
            sb.appendLine(
                listOf(formatTimestamp(it.timestamp), it.tenantId, it.userId, it.userEmail, it.actorRole, it.action, it.entityType, it.entityId, it.severity, it.summary, it.details).joinToString(",") { v -> csv(v) }
            )
        }
        val file = File(exportDir(context), "nexora_audit_trail.csv")
        file.writeText(sb.toString())
        shareFile(context, file, "text/csv", "Export Audit Trail — $tenantName")
    }

    fun exportInvoicePdf(context: Context, tenant: Tenant, invoice: Invoice) {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val c: Canvas = page.canvas

        val titlePaint = Paint().apply { color = Color.parseColor("#0A1020"); textSize = 22f; isFakeBoldText = true }
        val boldPaint = Paint().apply { color = Color.parseColor("#0F172A"); textSize = 12f; isFakeBoldText = true }
        val textPaint = Paint().apply { color = Color.parseColor("#334155"); textSize = 11f }
        val accentPaint = Paint().apply { color = Color.parseColor("#3B82F6"); textSize = 14f; isFakeBoldText = true }
        val linePaint = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 1.5f }

        var y = 56f
        c.drawText(tenant.name.ifBlank { "Nexora ERP Business" }, 40f, y, titlePaint)
        y += 20f
        c.drawText(
            listOf(tenant.city, tenant.state, tenant.phone).filter { it.isNotBlank() }.joinToString(" • "),
            40f, y, textPaint
        )
        y += 16f
        if (tenant.gstin.isNotBlank()) {
            c.drawText("GSTIN: ${tenant.gstin}", 40f, y, boldPaint)
            y += 18f
        }
        c.drawText("TAX INVOICE  #${invoice.invoiceNumber}", 360f, 56f, accentPaint)
        c.drawText("Date: ${formatDate(invoice.createdAt)}", 360f, 76f, textPaint)
        c.drawText("Status: ${invoice.paymentStatus}", 360f, 92f, boldPaint)

        y += 14f
        c.drawLine(40f, y, 555f, y, linePaint)
        y += 24f

        c.drawText("Billed To: ${invoice.customerName}", 40f, y, boldPaint)
        y += 16f
        if (invoice.customerPhone.isNotBlank()) {
            c.drawText("Phone: ${invoice.customerPhone}", 40f, y, textPaint); y += 15f
        }
        if (invoice.customerGstin.isNotBlank()) {
            c.drawText("Customer GSTIN: ${invoice.customerGstin}", 40f, y, textPaint); y += 15f
        }
        y += 14f
        c.drawText("Items Summary", 40f, y, boldPaint)
        y += 18f
        invoice.itemsSummary.chunked(78).forEach { chunk ->
            c.drawText(chunk, 40f, y, textPaint)
            y += 16f
        }

        y += 16f
        c.drawLine(40f, y, 555f, y, linePaint)
        y += 22f

        fun drawRow(label: String, value: String, strong: Boolean = false) {
            c.drawText(label, 340f, y, if (strong) boldPaint else textPaint)
            c.drawText(value, 470f, y, if (strong) boldPaint else textPaint)
            y += 20f
        }

        drawRow("Subtotal", formatInr(invoice.subtotal))
        if (invoice.discountAmount > 0.0) drawRow("Discount", "- ${formatInr(invoice.discountAmount)}")
        if (invoice.interState) {
            drawRow("IGST", formatInr(invoice.igstAmount))
        } else {
            drawRow("CGST", formatInr(invoice.cgstAmount))
            drawRow("SGST", formatInr(invoice.sgstAmount))
        }
        drawRow("Grand Total", formatInr(invoice.grandTotal), strong = true)
        drawRow("Amount Paid (${invoice.paymentMode})", formatInr(invoice.amountPaid))
        if (invoice.balanceDue > 0.0) {
            drawRow("Balance Due", formatInr(invoice.balanceDue), strong = true)
        }

        y += 40f
        c.drawText("Generated by Nexora ERP • Auditable GST Invoice", 40f, y, textPaint)

        doc.finishPage(page)
        val file = File(exportDir(context), "invoice_${invoice.invoiceNumber}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        shareFile(context, file, "application/pdf", "Share Invoice ${invoice.invoiceNumber}")
    }
}
