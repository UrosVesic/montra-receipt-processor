package com.urosvesic.montra.receiptprocessor.handler

import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse
import com.amazonaws.services.lambda.runtime.events.SQSEvent
import com.amazonaws.services.lambda.runtime.events.models.s3.S3EventNotification
import com.amazonaws.services.lambda.runtime.events.models.s3.S3EventNotification.S3EventNotificationRecord
import com.amazonaws.services.lambda.runtime.serialization.events.LambdaEventSerializers
import com.urosvesic.montra.receiptprocessor.handler.mapper.toPhotoAttachment
import com.urosvesic.montra.receiptprocessor.handler.mapper.toReceiptUpload
import com.urosvesic.montra.receiptprocessor.processing.service.ReceiptProcessingService
import com.urosvesic.montra.receiptprocessor.receipt.service.ReceiptPhotoService
import com.urosvesic.montra.receiptprocessor.receipt.service.ReceiptUploadService
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

/**
 * SQS concerns only: parse S3 event messages, route each record by key prefix (receipts/ -> OCR + LLM,
 * attachments/ -> photo registration) and report failed messages so only those are retried
 * (ReportBatchItemFailures).
 */
@Component
class SqsReceiptHandler(
    private val uploadService: ReceiptUploadService,
    private val processingService: ReceiptProcessingService,
    private val photoService: ReceiptPhotoService,
) {

    private val log = LoggerFactory.getLogger(javaClass)

    /** Same serializer the Lambda runtime uses for S3 events (Jackson mix-ins for the AWS event classes). */
    private val s3EventSerializer =
        LambdaEventSerializers.serializerFor(S3EventNotification::class.java, javaClass.classLoader)

    fun handle(event: SQSEvent): SQSBatchResponse {
        val failures = event.records.orEmpty().mapNotNull { message ->
            try {
                handleMessage(message)
                null
            } catch (e: Exception) {
                log.error("Failed to process messageId={}", message.messageId, e)
                SQSBatchResponse.BatchItemFailure(message.messageId)
            }
        }
        return SQSBatchResponse(failures)
    }

    private fun handleMessage(message: SQSEvent.SQSMessage) {
        val notification = s3EventSerializer.fromJson(message.body)

        // records is null for the one-off s3:TestEvent message
        notification.records.orEmpty().forEach { record ->
            val key = record.s3.`object`.key
            when {
                key.startsWith("receipts/") -> handleScan(message, record)
                key.startsWith("attachments/") -> photoService.register(record.toPhotoAttachment())
                else -> log.warn("Ignoring object with unexpected prefix messageId={} key={}", message.messageId, key)
            }
        }
    }

    private fun handleScan(message: SQSEvent.SQSMessage, record: S3EventNotificationRecord) {
        val upload = record.toReceiptUpload()
        uploadService.register(upload)
            .also { needsProcessing ->
                log.info(
                    "Receipt received messageId={} receiveCount={} event={} key={} userId={} size={} needsProcessing={}",
                    message.messageId,
                    message.attributes?.get("ApproximateReceiveCount"),
                    record.eventName,
                    upload.s3Key,
                    upload.userId,
                    upload.sizeBytes,
                    needsProcessing,
                )
            }
            .takeIf { it }
            ?.let { processingService.process(upload) }
    }
}
