package com.urosvesic.montra.receiptprocessor.receipt.model

import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.OffsetDateTime

/**
 * A receipt in the shape of the Serbian fiscal system (suf.purs.gov.rs).
 * Produced here by OCR + LLM; QR-scanned receipts come from the frontend via the web API.
 */
data class FiscalReceipt(
    val header: ReceiptHeader,
    val items: List<ReceiptItem>,
    val journal: String?,
    val verificationUrl: String? = null,
)

/** invoiceRequest + invoiceResult */
data class ReceiptHeader(
    val taxId: String?,
    val businessName: String?,
    val locationName: String?,
    val address: String?,
    val city: String?,
    /** exact purchase instant; null when the receipt shows no readable time */
    val posTime: OffsetDateTime?,
    /** wall-clock purchase time where it was bought; months and FX dates come from it */
    val purchaseLocal: LocalDateTime? = null,
    val invoiceType: InvoiceType = InvoiceType.NORMAL,
    val transactionType: TransactionType = TransactionType.SALE,
    val payments: List<Payment> = emptyList(),
    val invoiceNumber: String,
    val totalAmount: BigDecimal,
    val currency: String = Currency.DEFAULT,
    val sdcTime: OffsetDateTime?,
)

data class Payment(val type: PaymentType, val amount: BigDecimal)

/** /specifications item */
data class ReceiptItem(
    val name: String,
    val gtin: String? = null,
    val quantity: BigDecimal,
    val unitPrice: BigDecimal,
    val total: BigDecimal,
    val taxLabel: String? = null,
    val taxRate: BigDecimal? = null,
    val taxBaseAmount: BigDecimal? = null,
    val vatAmount: BigDecimal? = null,
)

/** created = false when the receipt already existed (same user + invoice number). */
data class SavedReceipt(val id: java.util.UUID, val created: Boolean)

// SUF numeric codes -> readable names (ordinal == SUF code)
enum class InvoiceType { NORMAL, PROFORMA, COPY, TRAINING, ADVANCE }

enum class TransactionType { SALE, REFUND }

enum class PaymentType { OTHER, CASH, CARD, CHECK, WIRE_TRANSFER, VOUCHER, MOBILE_MONEY }

/** Where the receipt data came from. */
enum class ReceiptSource { OCR_LLM, FRONTEND_QR }

/** COMPLETE: items add up to the total; NEEDS_REVIEW otherwise. */
enum class ReceiptStatus { COMPLETE, NEEDS_REVIEW }
