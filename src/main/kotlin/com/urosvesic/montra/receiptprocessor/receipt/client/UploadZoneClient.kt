package com.urosvesic.montra.receiptprocessor.receipt.client

import java.time.ZoneId
import java.time.ZoneOffset
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import software.amazon.awssdk.core.exception.SdkException
import software.amazon.awssdk.services.s3.S3Client

/**
 * The time zone the browser was in when it uploaded the receipt. montra-presigner stores it as
 * object metadata `tz` (sent as `x-amz-meta-tz`); UTC when it is missing, invalid or unreadable.
 */
@Component
class UploadZoneClient(private val s3: S3Client) {

    private val log = LoggerFactory.getLogger(javaClass)

    fun zoneOf(bucket: String, key: String): ZoneId {
        val tz = try {
            s3.headObject { it.bucket(bucket).key(key) }.metadata()[TZ_METADATA]
        } catch (e: SdkException) {
            log.warn("Could not read upload time zone key={}: {}", key, e.message)
            null
        }
        return toZone(tz)
    }

    companion object {
        const val TZ_METADATA = "tz"

        /** Region ids only (e.g. Europe/Berlin); anything else falls back to UTC. */
        fun toZone(tz: String?): ZoneId =
            tz?.trim()?.takeIf { it in ZoneId.getAvailableZoneIds() }?.let(ZoneId::of) ?: ZoneOffset.UTC
    }
}
