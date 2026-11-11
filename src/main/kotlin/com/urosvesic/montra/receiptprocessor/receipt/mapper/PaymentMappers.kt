package com.urosvesic.montra.receiptprocessor.receipt.mapper

import com.urosvesic.montra.receiptprocessor.receipt.model.Payment

/** Shape stored in receipts.payments (jsonb): [{"type":"CARD","amount":149.40}] */
fun List<Payment>.toJsonRows(): List<Map<String, Any>> =
    map { mapOf("type" to it.type.name, "amount" to it.amount) }
