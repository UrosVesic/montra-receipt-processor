package com.urosvesic.montra.receiptprocessor.llm.mapper

import com.urosvesic.montra.receiptprocessor.llm.dto.LlmItem
import com.urosvesic.montra.receiptprocessor.llm.dto.LlmPayment
import com.urosvesic.montra.receiptprocessor.llm.dto.LlmReceipt
import com.urosvesic.montra.receiptprocessor.receipt.model.FiscalReceipt
import com.urosvesic.montra.receiptprocessor.receipt.model.Payment
import com.urosvesic.montra.receiptprocessor.receipt.model.PaymentType
import com.urosvesic.montra.receiptprocessor.receipt.model.ReceiptHeader
import com.urosvesic.montra.receiptprocessor.receipt.model.ReceiptItem
import com.urosvesic.montra.receiptprocessor.receipt.model.TransactionType
import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId

/** Receipts without an offset are Serbian local time. */
private val SERBIA: ZoneId = ZoneId.of("Europe/Belgrade")

/** journal: the text the LLM read (official journal or OCR lines), kept as evidence. */
fun LlmReceipt.toFiscalReceipt(journal: String) = FiscalReceipt(
    header = ReceiptHeader(
        taxId = taxId?.trim(),
        businessName = businessName?.trim(),
        locationName = locationName?.trim(),
        address = address?.trim(),
        city = city?.trim(),
        posTime = posTime?.let(::parseReceiptTime),
        transactionType = TransactionType.entries.find { it.name == transactionType } ?: TransactionType.SALE,
        payments = payments.mapNotNull(LlmPayment::toPayment),
        invoiceNumber = invoiceNumber?.trim()?.takeIf(String::isNotEmpty),
        // required by the schema; 0 makes a missing total fail validation instead of crashing
        totalAmount = totalAmount ?: BigDecimal.ZERO,
        sdcTime = null,
    ),
    items = items.map(LlmItem::toReceiptItem),
    journal = journal,
)

fun LlmPayment.toPayment(): Payment? {
    val amount = amount ?: return null
    return Payment(PaymentType.entries.find { it.name == type } ?: PaymentType.OTHER, amount)
}

fun LlmItem.toReceiptItem() = ReceiptItem(
    name = name.trim(),
    quantity = quantity ?: BigDecimal.ONE,
    unitPrice = unitPrice ?: total,
    total = total,
    taxLabel = taxLabel,
    taxRate = taxRate,
    vatAmount = vatAmount,
)

/** Accepts ISO 8601 with or without offset; null if the model returned something else. */
fun parseReceiptTime(value: String): OffsetDateTime? =
    runCatching { OffsetDateTime.parse(value) }.getOrNull()
        ?: runCatching { LocalDateTime.parse(value).atZone(SERBIA).toOffsetDateTime() }.getOrNull()
