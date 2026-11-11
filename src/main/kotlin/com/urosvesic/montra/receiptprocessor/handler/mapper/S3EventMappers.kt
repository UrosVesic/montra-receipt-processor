package com.urosvesic.montra.receiptprocessor.handler.mapper

import com.urosvesic.montra.receiptprocessor.handler.dto.S3EventRecord
import com.urosvesic.montra.receiptprocessor.receipt.model.ReceiptUpload
import java.net.URLDecoder

/** Expects keys of the form receipts/<userId>/<fileId>. */
fun S3EventRecord.toReceiptUpload(): ReceiptUpload {
    // keys in S3 events are URL-encoded ("+" for spaces)
    val key = URLDecoder.decode(s3.obj.key, Charsets.UTF_8)
    val parts = key.split("/")
    require(parts.size == 3 && parts[0] == "receipts") { "Unexpected key: $key" }
    return ReceiptUpload(
        userId = parts[1],
        fileId = parts[2],
        bucket = s3.bucket.name,
        s3Key = key,
        sizeBytes = s3.obj.size,
    )
}
