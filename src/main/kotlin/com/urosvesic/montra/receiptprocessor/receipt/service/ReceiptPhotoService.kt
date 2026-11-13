package com.urosvesic.montra.receiptprocessor.receipt.service

import com.urosvesic.montra.receiptprocessor.receipt.model.PhotoAttachment
import com.urosvesic.montra.receiptprocessor.receipt.repository.ReceiptAttachmentRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

@Service
class ReceiptPhotoService(private val attachments: ReceiptAttachmentRepository) {

    private val log = LoggerFactory.getLogger(javaClass)

    /**
     * Records a photo uploaded through montra-api's presigned URL. Idempotent: S3 events are
     * delivered at least once and montra-api's confirm call may already have inserted the row.
     * If the receipt no longer exists (or isn't the user's), the message is dropped, not retried.
     */
    fun register(photo: PhotoAttachment) {
        if (attachments.insertPhotoIfAbsent(photo)) {
            log.info("Photo attached key={} receiptId={}", photo.s3Key, photo.receiptId)
        } else if (attachments.photoExists(photo.s3Key)) {
            log.info("Photo already attached key={}", photo.s3Key)
        } else {
            log.warn("Dropping photo for missing receipt key={} receiptId={}", photo.s3Key, photo.receiptId)
        }
    }
}
