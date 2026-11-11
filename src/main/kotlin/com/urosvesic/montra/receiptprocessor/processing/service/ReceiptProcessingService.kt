package com.urosvesic.montra.receiptprocessor.processing.service

import com.urosvesic.montra.receiptprocessor.category.service.ReceiptCategorizationService
import com.urosvesic.montra.receiptprocessor.receipt.model.ReceiptUpload
import com.urosvesic.montra.receiptprocessor.receipt.service.ReceiptService
import com.urosvesic.montra.receiptprocessor.receipt.service.ReceiptUploadService
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import software.amazon.awssdk.core.exception.SdkClientException
import software.amazon.awssdk.core.exception.SdkServiceException

/**
 * Turns an uploaded image into a saved receipt with OCR (Rekognition) + LLM (Bedrock),
 * then validates, categorizes (Jev) and saves it. Temporary extraction errors are rethrown
 * so SQS retries the message; any other extraction error marks the upload FAILED.
 * Categorization errors are always rethrown (retried, then the DLQ).
 */
@Service
class ReceiptProcessingService(
    private val ocrLlmReceipts: OcrLlmReceiptService,
    private val validation: ReceiptValidationService,
    private val categorization: ReceiptCategorizationService,
    private val receipts: ReceiptService,
    private val uploads: ReceiptUploadService,
) {

    private val log = LoggerFactory.getLogger(javaClass)

    fun process(upload: ReceiptUpload) {
        val receipt = try {
            ocrLlmReceipts.extractFromImage(upload)
        } catch (e: Exception) {
            if (isTransient(e)) throw e
            log.warn("Permanent extraction error key={}", upload.s3Key, e)
            uploads.markFailed(upload.s3Key, "${e.javaClass.simpleName}: ${e.message}".take(MAX_ERROR_LENGTH))
            return
        }

        if (receipt == null) {
            log.info("No receipt found key={}", upload.s3Key)
            uploads.markFailed(upload.s3Key, "NO_TEXT")
            return
        }

        val status = validation.validate(receipt)
        val category = categorization.categorize(receipt)
        val saved = receipts.saveForUpload(upload, receipt, status, category)

        log.info(
            "Receipt saved key={} receiptId={} created={} status={} category={} items={} total={}",
            upload.s3Key, saved.id, saved.created, status, category, receipt.items.size, receipt.header.totalAmount,
        )
    }

    /**
     * Worth retrying via SQS: network errors/timeouts and AWS 5xx or throttling. Everything else
     * during extraction (bad/too large image, missing object, access denied, an LLM answer we
     * can't use) fails the same way again, so the upload is marked FAILED instead.
     * Database errors happen outside extraction and are always retried.
     */
    private fun isTransient(e: Exception): Boolean = when (e) {
        is SdkServiceException -> e.statusCode() >= 500 || e.isThrottlingException
        is SdkClientException -> true
        else -> false
    }

    private companion object {
        const val MAX_ERROR_LENGTH = 500
    }
}
