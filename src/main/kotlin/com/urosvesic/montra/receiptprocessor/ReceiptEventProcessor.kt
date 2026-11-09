package com.urosvesic.montra.receiptprocessor

import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse
import com.amazonaws.services.lambda.runtime.events.SQSEvent
import com.urosvesic.montra.receiptprocessor.dto.S3EventNotification
import com.urosvesic.montra.receiptprocessor.upload.ReceiptUpload
import com.urosvesic.montra.receiptprocessor.upload.ReceiptUploadRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.jacksonMapperBuilder
import tools.jackson.module.kotlin.readValue
import java.net.URLDecoder

@Component
class ReceiptEventProcessor(private val uploads: ReceiptUploadRepository) {

    private val log = LoggerFactory.getLogger(javaClass)
    private val mapper: JsonMapper = jacksonMapperBuilder().build()

    fun process(event: SQSEvent): SQSBatchResponse {
        //TODO: add one artificial failure to test DLQ (e.g. throw exception for a specific messageId)
        val failures = event.records.orEmpty().mapNotNull { message ->
            try {
                handle(message)
                null
            } catch (e: Exception) {
                log.error("Failed to process messageId={}", message.messageId, e)
                SQSBatchResponse.BatchItemFailure(message.messageId)
            }
        }
        return SQSBatchResponse(failures)
    }

    private fun handle(message: SQSEvent.SQSMessage) {
        val notification = mapper.readValue<S3EventNotification>(message.body)

        if (notification.event == "s3:TestEvent") {
            log.info("Ignoring S3 test event messageId={}", message.messageId)
            return
        }

        notification.records.forEach { record ->
            // keys in S3 events are URL-encoded ("+" for spaces)
            val key = URLDecoder.decode(record.s3.obj.key, Charsets.UTF_8)
            val parts = key.split("/")
            require(parts.size == 3 && parts[0] == "receipts") { "Unexpected key: $key" }

            val upload = ReceiptUpload(
                userId = parts[1],
                fileId = parts[2],
                bucket = record.s3.bucket.name,
                s3Key = key,
                sizeBytes = record.s3.obj.size,
            )
            val inserted = uploads.save(upload)

            log.info(
                "Receipt received messageId={} receiveCount={} event={} key={} userId={} size={} inserted={}",
                message.messageId,
                message.attributes?.get("ApproximateReceiveCount"),
                record.eventName,
                key,
                upload.userId,
                upload.sizeBytes,
                inserted,
            )
        }
    }
}
