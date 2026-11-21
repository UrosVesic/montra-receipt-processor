package com.urosvesic.montra.receiptprocessor.processing.service

import com.urosvesic.montra.receiptprocessor.llm.client.BedrockReceiptClient
import com.urosvesic.montra.receiptprocessor.llm.config.BedrockConfig
import com.urosvesic.montra.receiptprocessor.llm.config.BedrockProperties
import com.urosvesic.montra.receiptprocessor.ocr.client.RekognitionTextClient
import com.urosvesic.montra.receiptprocessor.ocr.config.RekognitionConfig
import com.urosvesic.montra.receiptprocessor.receipt.client.UploadZoneClient
import com.urosvesic.montra.receiptprocessor.receipt.model.ReceiptUpload
import java.math.BigDecimal
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import software.amazon.awssdk.services.s3.S3Client
import tools.jackson.module.kotlin.jacksonMapperBuilder

/**
 * Calls real Rekognition + Bedrock (costs ~1 cent). Off by default; run with:
 *   MONTRA_LIVE_TESTS=true AWS_REGION=eu-central-1 mvn test -Dtest=OcrLlmReceiptServiceLiveTest
 * Needs test/gorivo.jpeg in the receipts bucket.
 */
@EnabledIfEnvironmentVariable(named = "MONTRA_LIVE_TESTS", matches = "true")
class OcrLlmReceiptServiceLiveTest {

    private val service = OcrLlmReceiptService(
        RekognitionTextClient(RekognitionConfig().rekognitionClient()),
        BedrockReceiptClient(
            BedrockConfig().bedrockRuntimeClient(),
            BedrockProperties(modelId = "eu.anthropic.claude-haiku-4-5-20251001-v1:0"),
            jacksonMapperBuilder().build(),
        ),
        UploadZoneClient(S3Client.create()),
    )

    @Test
    fun `extracts the gorivo receipt`() {
        val upload = ReceiptUpload("test-user", "wolt.png", "montra-receipts-288761758415", "test/wolt.png", null)

        val receipt = checkNotNull(service.extractFromImage(upload))
        println(receipt)

        assertEquals(0, BigDecimal("7522.20").compareTo(receipt.header.totalAmount))
        assertEquals("K4U698N4-K4U698N4-809", receipt.header.invoiceNumber)
        assertEquals(0, BigDecimal("41.79").compareTo(receipt.items.single().quantity))
    }
}
