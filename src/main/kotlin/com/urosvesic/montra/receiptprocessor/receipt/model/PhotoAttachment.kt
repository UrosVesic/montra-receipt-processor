package com.urosvesic.montra.receiptprocessor.receipt.model

import java.util.UUID

/** A photo the user attached to a saved receipt (S3 object under attachments/). */
data class PhotoAttachment(
    val userId: String,
    val receiptId: UUID,
    val bucket: String,
    val s3Key: String,
    val sizeBytes: Long?,
    val contentType: String?,
)
