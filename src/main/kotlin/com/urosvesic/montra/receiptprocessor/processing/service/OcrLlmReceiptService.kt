package com.urosvesic.montra.receiptprocessor.processing.service

import com.urosvesic.montra.receiptprocessor.llm.client.BedrockReceiptClient
import com.urosvesic.montra.receiptprocessor.llm.mapper.toFiscalReceipt
import com.urosvesic.montra.receiptprocessor.ocr.client.RekognitionTextClient
import com.urosvesic.montra.receiptprocessor.receipt.client.UploadZoneClient
import com.urosvesic.montra.receiptprocessor.receipt.model.FiscalReceipt
import com.urosvesic.montra.receiptprocessor.receipt.model.ReceiptUpload
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

/**
 * OCR (Rekognition) + structured extraction (Bedrock).
 * Errors are thrown; the caller decides between retry and FAILED.
 */
@Service
class OcrLlmReceiptService(
    private val ocr: RekognitionTextClient,
    private val llm: BedrockReceiptClient,
    private val uploadZonesClient: UploadZoneClient,
) {

    private val log = LoggerFactory.getLogger(javaClass)

    /** Reads the image with OCR. Null if no text was found. */
    fun extractFromImage(upload: ReceiptUpload): FiscalReceipt? {
        val lines = ocr.detectLines(upload.bucket, upload.s3Key)
        log.info("OCR key={} lines={}", upload.s3Key, lines.size)
        if (lines.isEmpty()) return null
        val text = lines.joinToString("\n")
        val zone = uploadZonesClient.zoneOf(upload.bucket, upload.s3Key)
        return llm.extractReceipt(text).toFiscalReceipt(journal = text, zone = zone)
    }
}
