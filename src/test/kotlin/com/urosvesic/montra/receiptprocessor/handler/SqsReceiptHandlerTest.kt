package com.urosvesic.montra.receiptprocessor.handler

import com.amazonaws.services.lambda.runtime.events.SQSEvent
import com.urosvesic.montra.receiptprocessor.processing.service.ReceiptProcessingService
import com.urosvesic.montra.receiptprocessor.receipt.model.PhotoAttachment
import com.urosvesic.montra.receiptprocessor.receipt.model.ReceiptUpload
import com.urosvesic.montra.receiptprocessor.receipt.service.ReceiptPhotoService
import com.urosvesic.montra.receiptprocessor.receipt.service.ReceiptUploadService
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tools.jackson.module.kotlin.jacksonMapperBuilder

class SqsReceiptHandlerTest {

    private val uploadService = mockk<ReceiptUploadService>()
    private val processingService = mockk<ReceiptProcessingService>()
    private val photoService = mockk<ReceiptPhotoService>()
    private val handler =
        SqsReceiptHandler(uploadService, processingService, photoService, jacksonMapperBuilder().build())

    private fun message(id: String, body: String) = SQSEvent.SQSMessage().apply {
        messageId = id
        this.body = body
        attributes = mapOf("ApproximateReceiveCount" to "1")
    }

    private val s3Body = """
        {"Records":[{"eventName":"ObjectCreated:Put","eventTime":"2026-11-08T10:00:00.000Z",
          "s3":{"bucket":{"name":"montra-receipts-288761758415"},
                "object":{"key":"receipts/abc-123/0b1c2d3e-0000-4000-8000-000000000000.jpg","size":1234}}}]}
    """.trimIndent()

    @Test
    fun `valid, test and malformed messages`() {
        every { uploadService.register(any()) } returns true
        every { processingService.process(any()) } just runs

        val event = SQSEvent().apply {
            records = listOf(
                message("ok", s3Body),
                message("test", """{"Service":"Amazon S3","Event":"s3:TestEvent"}"""),
                message("bad", "not json"),
                message("bad-key", s3Body.replace("receipts/abc-123/", "receipts/abc-123/x/")),
                message("other-prefix", s3Body.replace("receipts/abc-123/", "other/")),
            )
        }

        val response = handler.handle(event)

        assertEquals(listOf("bad", "bad-key"), response.batchItemFailures.map { it.itemIdentifier })
        verify(exactly = 1) {
            uploadService.register(
                ReceiptUpload(
                    userId = "abc-123",
                    fileId = "0b1c2d3e-0000-4000-8000-000000000000.jpg",
                    bucket = "montra-receipts-288761758415",
                    s3Key = "receipts/abc-123/0b1c2d3e-0000-4000-8000-000000000000.jpg",
                    sizeBytes = 1234,
                ),
            )
        }
    }

    @Test
    fun `attachments prefix is routed to the photo service`() {
        every { photoService.register(any()) } just runs
        val receiptId = "7f3a1c2e-0000-4000-8000-000000000001"
        val body = s3Body.replace(
            "receipts/abc-123/0b1c2d3e-0000-4000-8000-000000000000.jpg",
            "attachments/abc-123/$receiptId/9d8e7f6a-0000-4000-8000-000000000002.png",
        )

        val response = handler.handle(SQSEvent().apply { records = listOf(message("photo", body)) })

        assertEquals(emptyList<String>(), response.batchItemFailures.map { it.itemIdentifier })
        verify(exactly = 1) {
            photoService.register(
                PhotoAttachment(
                    userId = "abc-123",
                    receiptId = java.util.UUID.fromString(receiptId),
                    bucket = "montra-receipts-288761758415",
                    s3Key = "attachments/abc-123/$receiptId/9d8e7f6a-0000-4000-8000-000000000002.png",
                    sizeBytes = 1234,
                    contentType = "image/png",
                ),
            )
        }
        verify(exactly = 0) { uploadService.register(any()) }
    }

    @Test
    fun `malformed attachment key fails the message`() {
        val body = s3Body.replace("receipts/abc-123/0b1c2d3e-0000-4000-8000-000000000000.jpg", "attachments/abc-123/not-a-uuid/f.jpg")

        val response = handler.handle(SQSEvent().apply { records = listOf(message("bad", body)) })

        assertEquals(listOf("bad"), response.batchItemFailures.map { it.itemIdentifier })
    }
}
