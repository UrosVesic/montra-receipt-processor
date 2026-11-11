package com.urosvesic.montra.receiptprocessor.processing.service

import com.urosvesic.montra.receiptprocessor.receipt.model.FiscalReceipt
import com.urosvesic.montra.receiptprocessor.receipt.model.ReceiptStatus
import java.math.BigDecimal
import org.springframework.stereotype.Service

/** COMPLETE only when the receipt is internally consistent; otherwise a human should look at it. */
@Service
class ReceiptValidationService {

    fun validate(receipt: FiscalReceipt): ReceiptStatus {
        val total = receipt.header.totalAmount
        val itemsSum = receipt.items.fold(BigDecimal.ZERO) { sum, item -> sum + item.total }
        val consistent = total.signum() > 0 &&
            receipt.items.isNotEmpty() &&
            (itemsSum - total).abs() <= TOLERANCE
        return if (consistent) ReceiptStatus.COMPLETE else ReceiptStatus.NEEDS_REVIEW
    }

    private companion object {
        /** Rounding of per-item totals on printed receipts. */
        val TOLERANCE = BigDecimal("0.05")
    }
}
