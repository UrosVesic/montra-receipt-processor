package com.urosvesic.montra.receiptprocessor.llm.dto

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.urosvesic.montra.receiptprocessor.receipt.model.PaymentType
import java.math.BigDecimal

/**
 * What the LLM returns (structured output, resources/llm/receipt-schema.json).
 * Flat and forgiving on purpose: everything the model might not find is nullable.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
data class LlmReceipt(
    val businessName: String? = null,
    val taxId: String? = null,
    val locationName: String? = null,
    val address: String? = null,
    val city: String? = null,
    /** ISO 8601, e.g. 2024-12-22T13:50:21 (local time) or with offset. */
    val posTime: String? = null,
    val invoiceNumber: String? = null,
    /** SALE or REFUND */
    val transactionType: String? = null,
    val payments: List<LlmPayment> = emptyList(),
    val totalAmount: BigDecimal? = null,
    /** ISO 4217, e.g. RSD, EUR */
    val currency: String? = null,
    val items: List<LlmItem> = emptyList(),
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class LlmPayment(
    /** One of the PaymentType names, e.g. CARD, CASH */
    val type: String? = null,
    val amount: BigDecimal? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class LlmItem(
    val name: String,
    val quantity: BigDecimal? = null,
    val unitPrice: BigDecimal? = null,
    val total: BigDecimal,
    val taxLabel: String? = null,
    val taxRate: BigDecimal? = null,
    val vatAmount: BigDecimal? = null,
)
