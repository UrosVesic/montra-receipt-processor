package com.urosvesic.montra.receiptprocessor.receipt.repository

import com.urosvesic.montra.receiptprocessor.receipt.model.ExtractionMethod
import com.urosvesic.montra.receiptprocessor.receipt.model.ReceiptUpload
import com.urosvesic.montra.receiptprocessor.receipt.model.UploadStatus
import java.util.UUID
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository

/**
 * Scans (kind SCAN) in montra.receipt_attachments: images uploaded to be read by OCR + LLM.
 * The same table also holds photos attached through montra-api (kind PHOTO); their keys live
 * under attachments/, so they never collide with the receipts/ keys handled here.
 */
@Repository
class ReceiptAttachmentRepository(private val jdbc: JdbcClient) {

    /**
     * Atomically inserts the upload (status RECEIVED) or, if one with this S3 key already
     * exists, leaves it untouched, and returns its current status in a single statement.
     * The no-op `do update` is what makes `returning` yield the existing row on conflict
     * (`do nothing` returns nothing); it also locks the row, so concurrent redeliveries
     * of the same message serialize instead of racing.
     */
    fun insertOrGetStatus(upload: ReceiptUpload): UploadStatus =
        jdbc.sql(
            """
            insert into montra.receipt_attachments (user_id, bucket, s3_key, size_bytes, kind, status)
            values (:userId, :bucket, :s3Key, :sizeBytes, 'SCAN', 'RECEIVED')
            on conflict (s3_key) do update set s3_key = excluded.s3_key
            returning status
            """.trimIndent(),
        )
            .param("userId", upload.userId)
            .param("bucket", upload.bucket)
            .param("s3Key", upload.s3Key)
            .param("sizeBytes", upload.sizeBytes)
            .query(String::class.java)
            .single()
            .let(UploadStatus::valueOf)

    fun updateProcessed(s3Key: String, method: ExtractionMethod, receiptId: UUID, error: String?) {
        jdbc.sql(
            """
            update montra.receipt_attachments
            set status = 'PROCESSED', method = :method, receipt_id = :receiptId,
                error = :error, processed_at = now()
            where s3_key = :s3Key
            """.trimIndent(),
        )
            .param("method", method.name)
            .param("receiptId", receiptId)
            .param("error", error)
            .param("s3Key", s3Key)
            .update()
    }

    fun updateFailed(s3Key: String, error: String) {
        jdbc.sql(
            """
            update montra.receipt_attachments
            set status = 'FAILED', error = :error, processed_at = now()
            where s3_key = :s3Key
            """.trimIndent(),
        )
            .param("error", error)
            .param("s3Key", s3Key)
            .update()
    }
}
