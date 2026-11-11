package com.urosvesic.montra.receiptprocessor.receipt.service

import com.urosvesic.montra.receiptprocessor.receipt.model.ExtractionMethod
import com.urosvesic.montra.receiptprocessor.receipt.model.ReceiptUpload
import com.urosvesic.montra.receiptprocessor.receipt.model.UploadStatus
import com.urosvesic.montra.receiptprocessor.receipt.repository.ReceiptAttachmentRepository
import java.util.UUID
import org.springframework.stereotype.Service

@Service
class ReceiptUploadService(private val uploads: ReceiptAttachmentRepository) {

    /**
     * Records the upload as RECEIVED. Returns true if it still needs processing: either it's
     * new, or an earlier attempt didn't finish (SQS redelivery after a crash/timeout).
     * Returns false if it was already PROCESSED or FAILED (duplicate message).
     */
    fun register(upload: ReceiptUpload): Boolean =
        uploads.insertOrGetStatus(upload) == UploadStatus.RECEIVED

    fun markFailed(s3Key: String, error: String) = uploads.updateFailed(s3Key, error)
}
