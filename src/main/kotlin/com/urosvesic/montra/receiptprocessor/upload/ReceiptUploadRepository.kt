package com.urosvesic.montra.receiptprocessor.upload

import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository

data class ReceiptUpload(
    val userId: String,
    val fileId: String,
    val bucket: String,
    val s3Key: String,
    val sizeBytes: Long?,
)

interface ReceiptUploadRepository {
    /** Returns false if the key was already stored (SQS can deliver a message twice). */
    fun save(upload: ReceiptUpload): Boolean
}

@Repository
class JdbcReceiptUploadRepository(private val jdbc: JdbcClient) : ReceiptUploadRepository {

    override fun save(upload: ReceiptUpload): Boolean =
        jdbc.sql(
            """
            insert into montra.receipt_uploads (user_id, file_id, bucket, s3_key, size_bytes)
            values (:userId, :fileId, :bucket, :s3Key, :sizeBytes)
            on conflict (s3_key) do nothing
            """.trimIndent(),
        )
            .param("userId", upload.userId)
            .param("fileId", upload.fileId)
            .param("bucket", upload.bucket)
            .param("s3Key", upload.s3Key)
            .param("sizeBytes", upload.sizeBytes)
            .update() == 1
}
