package com.urosvesic.montra.receiptprocessor.receipt.repository

import com.urosvesic.montra.receiptprocessor.receipt.model.ExtractionMethod
import com.urosvesic.montra.receiptprocessor.receipt.model.PhotoAttachment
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

    /**
     * Marks the photo ATTACHED. montra-api creates the row as PENDING together with the presigned
     * URL, so this normally flips it and fills in the size; if that row is missing it is inserted
     * (unless the receipt is gone / belongs to another user). An already ATTACHED row is left
     * untouched (redelivery). Returns true if a row was written; false means there is nothing
     * left to do for this message.
     */
    fun insertPhotoIfAbsent(photo: PhotoAttachment): Boolean =
        jdbc.sql(
            """
            insert into montra.receipt_attachments
                (user_id, receipt_id, bucket, s3_key, size_bytes, content_type, kind, status)
            select :userId, r.id, :bucket, :s3Key, :sizeBytes, :contentType, 'PHOTO', 'ATTACHED'
            from montra.receipts r
            where r.id = :receiptId and r.user_id = :userId
            on conflict (s3_key) do update
                set status = 'ATTACHED',
                    size_bytes = excluded.size_bytes,
                    content_type = coalesce(montra.receipt_attachments.content_type, excluded.content_type)
                where montra.receipt_attachments.status = 'PENDING'
            """.trimIndent(),
        )
            .param("userId", photo.userId)
            .param("receiptId", photo.receiptId)
            .param("bucket", photo.bucket)
            .param("s3Key", photo.s3Key)
            .param("sizeBytes", photo.sizeBytes)
            .param("contentType", photo.contentType)
            .update() > 0

    fun photoExists(s3Key: String): Boolean =
        jdbc.sql("select exists (select 1 from montra.receipt_attachments where s3_key = :s3Key)")
            .param("s3Key", s3Key)
            .query(Boolean::class.java)
            .single()
}
