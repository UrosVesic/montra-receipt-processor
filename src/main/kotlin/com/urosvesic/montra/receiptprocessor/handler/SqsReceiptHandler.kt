package com.urosvesic.montra.receiptprocessor.handler

import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse
import com.amazonaws.services.lambda.runtime.events.SQSEvent
import com.urosvesic.montra.receiptprocessor.handler.dto.S3EventNotification
import com.urosvesic.montra.receiptprocessor.handler.mapper.toReceiptUpload
import com.urosvesic.montra.receiptprocessor.processing.service.ReceiptProcessingService
import com.urosvesic.montra.receiptprocessor.receipt.service.ReceiptUploadService
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.readValue

/**
 * SQS concerns only: parse S3 event messages, hand each upload to the services, and report
 * failed messages so only those are retried (ReportBatchItemFailures).
 */
@Component
class SqsReceiptHandler(
    private val uploadService: ReceiptUploadService,
    private val processingService: ReceiptProcessingService,
    private val mapper: JsonMapper,
) {

    private val log = LoggerFactory.getLogger(javaClass)

    fun handle(event: SQSEvent): SQSBatchResponse {
        //TODO: add one artificial failure to test DLQ (e.g. throw exception for a specific messageId)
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
        val notification = mapper.readValue<S3EventNotification>(message.body)

        if (notification.event == "s3:TestEvent") {
            log.info("Ignoring S3 test event messageId={}", message.messageId)
            return
        }

        notification.records.forEach { record ->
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
}
