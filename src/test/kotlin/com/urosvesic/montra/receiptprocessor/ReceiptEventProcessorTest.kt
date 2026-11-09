package com.urosvesic.montra.receiptprocessor

import com.amazonaws.services.lambda.runtime.events.SQSEvent
import com.urosvesic.montra.receiptprocessor.upload.ReceiptUpload
import com.urosvesic.montra.receiptprocessor.upload.ReceiptUploadRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ReceiptEventProcessorTest {

    private val saved = mutableListOf<ReceiptUpload>()
    private val processor = ReceiptEventProcessor(object : ReceiptUploadRepository {
        override fun save(upload: ReceiptUpload): Boolean = saved.add(upload)
    })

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
        val event = SQSEvent().apply {
            records = listOf(
                message("ok", s3Body),
                message("test", """{"Service":"Amazon S3","Event":"s3:TestEvent"}"""),
                message("bad", "not json"),
                message("bad-key", s3Body.replace("receipts/abc-123/", "other/")),
            )
        }

        val response = processor.process(event)

        assertEquals(listOf("bad", "bad-key"), response.batchItemFailures.map { it.itemIdentifier })
        assertEquals(
            listOf(
                ReceiptUpload(
                    userId = "abc-123",
                    fileId = "0b1c2d3e-0000-4000-8000-000000000000.jpg",
                    bucket = "montra-receipts-288761758415",
                    s3Key = "receipts/abc-123/0b1c2d3e-0000-4000-8000-000000000000.jpg",
                    sizeBytes = 1234,
                ),
            ),
            saved,
        )
    }
}
