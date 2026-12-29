package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiAiService"
private const val AI_TIMEOUT_MS = 25_000L

/**
 * Low-latency ERP AI assistant backed by Firebase AI Logic using gemini-3.5-flash-lite
 * with ThinkingLevel.MINIMAL for instant operational insights.
 */
class GeminiAiService {
    private val fastModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = content {
                text(
                    "You are Nexora Copilot, an ultra-concise enterprise inventory, POS, GST, " +
                        "accounting, and audit-compliance analyst. Respond in plain crisp bullets " +
                        "under 120 words using INR (₹) formatting when citing currency. Never invent " +
                        "missing data; base insights strictly on the provided business snapshot."
                )
            }
        )
    }

    fun streamInsight(prompt: String): Flow<String> = flow {
        val accumulated = StringBuilder()
        try {
            withTimeout(AI_TIMEOUT_MS) {
                fastModel.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
            }
            if (accumulated.isBlank()) {
                throw IllegalStateException("Model returned an empty response.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini flash-lite request timed out", e)
            throw IllegalStateException("AI request timed out. Please try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini flash-lite streaming failed", e)
            throw e
        }
    }

    fun buildOperationalPrompt(
        tenantName: String,
        products: List<Product>,
        invoices: List<Invoice>,
        alerts: List<AppNotification>,
        auditLogs: List<AuditLog>,
        question: String? = null
    ): String {
        val lowStock = products.filter { it.currentStock <= it.minStock }
        val totalSales = invoices.sumOf { it.grandTotal }
        val unpaidTotal = invoices.sumOf { it.balanceDue }
        val stockValue = products.sumOf { it.currentStock * it.purchasePrice }
        val unreadAlerts = alerts.count { !it.readStatus }

        val lowList = lowStock.take(6).joinToString("; ") {
            "${it.name} (${it.currentStock}/${it.minStock} ${it.unit})"
        }.ifBlank { "None" }

        val recentAudits = auditLogs.take(5).joinToString("; ") {
            "${it.action}: ${it.summary}"
        }.ifBlank { "None" }

        val focus = question?.takeIf { it.isNotBlank() }
            ?: "Give 3 sharp action bullets: restock priority, revenue/receivables health, and audit risk."

        return """
Business: $tenantName
SKUs: ${products.size}, Low/Out-of-Stock: ${lowStock.size} [$lowList]
Inventory Cost Value: ₹${"%.0f".format(stockValue)}
Invoices: ${invoices.size}, Gross Sales: ₹${"%.0f".format(totalSales)}, Unpaid Due: ₹${"%.0f".format(unpaidTotal)}
Unread Stock Alerts: $unreadAlerts
Recent Audit Events: $recentAudits

Task: $focus
        """.trimIndent()
    }
}
