package com.urosvesic.montra.receiptprocessor

import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse
import com.amazonaws.services.lambda.runtime.events.SQSEvent
import com.urosvesic.montra.receiptprocessor.handler.SqsReceiptHandler
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication
import org.springframework.context.annotation.Bean
import java.util.function.Function

@SpringBootApplication
@ConfigurationPropertiesScan
class ReceiptProcessorApplication {

    // Function bean invoked by FunctionInvoker (spring.cloud.function.definition: processReceipts)
    @Bean
    fun processReceipts(handler: SqsReceiptHandler): Function<SQSEvent, SQSBatchResponse> =
        Function { event -> handler.handle(event) }
}

fun main(args: Array<String>) {
    runApplication<ReceiptProcessorApplication>(*args)
}
