package com.urosvesic.montra.receiptprocessor

import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse
import com.amazonaws.services.lambda.runtime.events.SQSEvent
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.context.annotation.Bean
import java.util.function.Function

@SpringBootApplication
class ReceiptProcessorApplication {

    // Returning SQSBatchResponse + ReportBatchItemFailures on the event source mapping
    // means only the failed messages are retried (and eventually sent to the DLQ).
    @Bean
    fun processReceipts(processor: ReceiptEventProcessor): Function<SQSEvent, SQSBatchResponse> =
        Function { event -> processor.process(event) }
}

fun main(args: Array<String>) {
    runApplication<ReceiptProcessorApplication>(*args)
}
