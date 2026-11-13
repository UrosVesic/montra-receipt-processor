package com.urosvesic.montra.receiptprocessor.receipt.service

import com.urosvesic.montra.receiptprocessor.receipt.model.PhotoAttachment
import com.urosvesic.montra.receiptprocessor.receipt.repository.ReceiptAttachmentRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

@Service
class ReceiptPhotoService(private val attachments: ReceiptAttachmentRepository) {

    private val log = LoggerFactory.getLogger(javaClass)

    /**
     * Marks a photo uploaded through montra-api's presigned URL as ATTACHED (montra-api created
     * the row PENDING). Idempotent: S3 events are delivered at least once.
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
