package com.urosvesic.montra.receiptprocessor.receipt.service

import com.urosvesic.montra.receiptprocessor.category.model.ReceiptCategory
import com.urosvesic.montra.receiptprocessor.receipt.mapper.toJsonRows
import com.urosvesic.montra.receiptprocessor.receipt.model.ExtractionMethod
import com.urosvesic.montra.receiptprocessor.receipt.model.FiscalReceipt
import com.urosvesic.montra.receiptprocessor.receipt.model.ReceiptSource
import com.urosvesic.montra.receiptprocessor.receipt.model.ReceiptStatus
import com.urosvesic.montra.receiptprocessor.receipt.model.ReceiptUpload
import com.urosvesic.montra.receiptprocessor.receipt.model.SavedReceipt
import com.urosvesic.montra.receiptprocessor.receipt.repository.ReceiptRepository
import com.urosvesic.montra.receiptprocessor.receipt.repository.ReceiptAttachmentRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.json.JsonMapper

@Service
class ReceiptService(
    private val receiptRepository: ReceiptRepository,
    private val receiptAttachmentRepository: ReceiptAttachmentRepository,
    private val jsonMapper: JsonMapper,
) {

    /**
     * Saves the receipt and marks the upload PROCESSED in one transaction, so a crash in
     * between can't leave a saved receipt with an unfinished upload (the SQS retry would
     * then save it again).
     */
    @Transactional
    fun saveForUpload(
        upload: ReceiptUpload,
        receipt: FiscalReceipt,
        status: ReceiptStatus,
        category: ReceiptCategory,
    ): SavedReceipt {
        val saved = save(upload.userId, ReceiptSource.OCR_LLM, status, category, receipt)
        receiptAttachmentRepository.updateProcessed(upload.s3Key, ExtractionMethod.OCR_LLM, saved.id, error = null)
        return saved
    }

    /**
     * Saves the receipt and its items in one transaction. If the user already has a receipt
     * with the same invoice number, nothing is written and the existing id is returned.
     */
    @Transactional
    fun save(
        userId: String,
        source: ReceiptSource,
        status: ReceiptStatus,
        category: ReceiptCategory?,
        receipt: FiscalReceipt,
    ): SavedReceipt {
        val paymentsJson = jsonMapper.writeValueAsString(receipt.header.payments.toJsonRows())

        // Cheap read first so the common duplicate case does no write. A concurrent insert
        // between this read and the upsert is still handled correctly by the upsert.
        receipt.header.invoiceNumber
            ?.let { receiptRepository.findIdByInvoiceNumber(userId, it) }
            ?.let { return SavedReceipt(it, created = false) }

        val saved = receiptRepository.upsert(userId, source, status, category, receipt, paymentsJson)
        if (saved.created) {
            receipt.items.forEachIndexed { index, item -> receiptRepository.insertItem(saved.id, index + 1, item) }
        }
        return saved
    }
}
