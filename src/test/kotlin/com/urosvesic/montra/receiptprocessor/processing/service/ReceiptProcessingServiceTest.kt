package com.urosvesic.montra.receiptprocessor.processing.service

import com.urosvesic.montra.receiptprocessor.category.model.ReceiptCategory
import com.urosvesic.montra.receiptprocessor.category.service.ReceiptCategorizationService
import com.urosvesic.montra.receiptprocessor.receipt.model.FiscalReceipt
import com.urosvesic.montra.receiptprocessor.receipt.model.ReceiptHeader
import com.urosvesic.montra.receiptprocessor.receipt.model.ReceiptItem
import com.urosvesic.montra.receiptprocessor.receipt.model.ReceiptStatus
import com.urosvesic.montra.receiptprocessor.receipt.model.ReceiptUpload
import com.urosvesic.montra.receiptprocessor.receipt.model.SavedReceipt
import com.urosvesic.montra.receiptprocessor.receipt.service.ReceiptService
import com.urosvesic.montra.receiptprocessor.receipt.service.ReceiptUploadService
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import java.math.BigDecimal
import java.util.UUID
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import software.amazon.awssdk.awscore.exception.AwsErrorDetails
import software.amazon.awssdk.core.exception.SdkClientException
import software.amazon.awssdk.services.rekognition.model.InvalidImageFormatException
import software.amazon.awssdk.services.rekognition.model.ThrottlingException

class ReceiptProcessingServiceTest {

    private val ocrLlm = mockk<OcrLlmReceiptService>()
    private val receipts = mockk<ReceiptService>()
    private val uploads = mockk<ReceiptUploadService>()
    private val categorization = mockk<ReceiptCategorizationService>()
    private val service = ReceiptProcessingService(ocrLlm, ReceiptValidationService(), categorization, receipts, uploads)

    private val upload = ReceiptUpload("user-1", "f.jpg", "bucket", "receipts/user-1/f.jpg", 100)
    private val item = ReceiptItem(name = "Hleb", quantity = BigDecimal.ONE, unitPrice = BigDecimal("100"), total = BigDecimal("100"))
    private val receipt = FiscalReceipt(
        header = ReceiptHeader(
            taxId = "123", businessName = "Shop", locationName = null, address = null, city = null,
            posTime = null, invoiceNumber = "INV-1", totalAmount = BigDecimal("100"), sdcTime = null,
        ),
        items = listOf(item),
        journal = "ocr text",
    )

    private val saved = slot<FiscalReceipt>()
    private val savedStatus = slot<ReceiptStatus>()

    init {
        every { categorization.categorize(any()) } returns ReceiptCategory.GROCERIES
        every { receipts.saveForUpload(upload, capture(saved), capture(savedStatus), ReceiptCategory.GROCERIES) } returns
            SavedReceipt(UUID.randomUUID(), created = true)
        every { uploads.markFailed(any(), any()) } just runs
    }

    @Test
    fun `extracted receipt is saved`() {
        every { ocrLlm.extractFromImage(upload) } returns receipt

        service.process(upload)

        assertEquals(receipt, saved.captured)
        assertEquals(ReceiptStatus.COMPLETE, savedStatus.captured)
    }

    @Test
    fun `items not adding up need review`() {
        every { ocrLlm.extractFromImage(upload) } returns
            receipt.copy(header = receipt.header.copy(totalAmount = BigDecimal("250")))

        service.process(upload)

        assertEquals(ReceiptStatus.NEEDS_REVIEW, savedStatus.captured)
    }

    @Test
    fun `no text at all marks the upload failed`() {
        every { ocrLlm.extractFromImage(upload) } returns null

        service.process(upload)

        verify { uploads.markFailed(upload.s3Key, "NO_TEXT") }
        verify(exactly = 0) { receipts.saveForUpload(any(), any(), any(), any()) }
    }

    @Test
    fun `permanent aws error marks the upload failed`() {
        every { ocrLlm.extractFromImage(upload) } throws
            InvalidImageFormatException.builder().statusCode(400).message("bad image").build()

        service.process(upload)

        verify { uploads.markFailed(upload.s3Key, match { it.startsWith("InvalidImageFormatException") }) }
    }

    @Test
    fun `jev errors are rethrown for an sqs retry and nothing is saved`() {
        every { ocrLlm.extractFromImage(upload) } returns receipt
        every { categorization.categorize(receipt) } throws IllegalStateException("jev down")

        assertThrows<IllegalStateException> { service.process(upload) }

        verify(exactly = 0) { receipts.saveForUpload(any(), any(), any(), any()) }
        verify(exactly = 0) { uploads.markFailed(any(), any()) }
    }

    @Test
    fun `throttling and network errors are rethrown for an sqs retry`() {
        // as Rekognition returns it: HTTP 400 with error code ThrottlingException
        every { ocrLlm.extractFromImage(upload) } throws
            ThrottlingException.builder()
                .statusCode(400)
                .awsErrorDetails(AwsErrorDetails.builder().errorCode("ThrottlingException").build())
                .message("slow down")
                .build()
        assertThrows<ThrottlingException> { service.process(upload) }

        every { ocrLlm.extractFromImage(upload) } throws SdkClientException.create("timeout")
        assertThrows<SdkClientException> { service.process(upload) }

        verify(exactly = 0) { uploads.markFailed(any(), any()) }
    }
}
