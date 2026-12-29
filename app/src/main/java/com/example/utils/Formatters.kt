package com.example.utils

import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale

private val inrFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
    maximumFractionDigits = 2
}

private val inrCompact = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
    maximumFractionDigits = 0
}

private val dateTimeFormat = SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH)
private val dateOnlyFormat = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)

fun formatInr(amount: Double): String = inrFormat.format(amount)

fun formatInrCompact(amount: Double): String = inrCompact.format(amount)

fun formatTimestamp(ts: Timestamp?): String =
    ts?.toDate()?.let { dateTimeFormat.format(it) } ?: "Syncing..."

fun formatDate(ts: Timestamp?): String =
    ts?.toDate()?.let { dateOnlyFormat.format(it) } ?: "Today"
