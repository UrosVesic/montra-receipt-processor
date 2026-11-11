package com.urosvesic.montra.receiptprocessor.receipt.model


/** One uploaded receipt image (S3 object). */
data class ReceiptUpload(
    val userId: String,
    val fileId: String,
    val bucket: String,
    val s3Key: String,
    val sizeBytes: Long?,
)

enum class UploadStatus { RECEIVED, PROCESSED, FAILED }

/** How the receipt data was obtained from an upload. */
enum class ExtractionMethod { OCR_LLM }
