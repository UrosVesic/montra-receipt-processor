package com.urosvesic.montra.receiptprocessor

import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse
import com.amazonaws.services.lambda.runtime.events.SQSEvent
import com.urosvesic.montra.receiptprocessor.dto.S3EventNotification
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.context.annotation.Bean
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.jacksonMapperBuilder
import tools.jackson.module.kotlin.readValue
import java.net.URLDecoder
import java.util.function.Function

@SpringBootApplication
class ReceiptProcessorApplication {

    private val log = LoggerFactory.getLogger(javaClass)
    private val mapper: JsonMapper = jacksonMapperBuilder().build()

    // Returning SQSBatchResponse + ReportBatchItemFailures on the event source mapping
    // means only the failed messages are retried (and eventually sent to the DLQ).
    @Bean
    fun processReceipts(): Function<SQSEvent, SQSBatchResponse> = Function { event ->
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
        SQSBatchResponse(failures)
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

            log.info(
                "Receipt received messageId={} receiveCount={} event={} bucket={} key={} userId={} fileId={} size={}",
                message.messageId,
                message.attributes?.get("ApproximateReceiveCount"),
                record.eventName,
                record.s3.bucket.name,
                key,
                parts[1],
                parts[2],
                record.s3.obj.size,
            )
        }
    }
}

fun main(args: Array<String>) {
    runApplication<ReceiptProcessorApplication>(*args)
}
