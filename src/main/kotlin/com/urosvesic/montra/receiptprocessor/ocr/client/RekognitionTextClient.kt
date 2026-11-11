package com.urosvesic.montra.receiptprocessor.ocr.client

import org.springframework.stereotype.Component
import software.amazon.awssdk.services.rekognition.RekognitionClient
import software.amazon.awssdk.services.rekognition.model.TextTypes

/**
 * OCR via Rekognition DetectText. Reads Cyrillic well (unlike Textract), but returns at most
 * 100 words per image, so very long receipts can be cut off.
 */
@Component
class RekognitionTextClient(private val rekognition: RekognitionClient) {

    /** Text lines in reading order (top to bottom). */
    fun detectLines(bucket: String, key: String): List<String> =
        rekognition.detectText { request ->
            request.image { image -> image.s3Object { it.bucket(bucket).name(key) } }
        }
            .textDetections()
            .filter { it.type() == TextTypes.LINE }
            .map { it.detectedText() }
}
