package com.urosvesic.montra.receiptprocessor.receipt.client

import io.mockk.every
import io.mockk.mockk
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.function.Consumer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.HeadObjectRequest
import software.amazon.awssdk.services.s3.model.HeadObjectResponse
import software.amazon.awssdk.services.s3.model.NoSuchKeyException

class UploadZoneClientTest {

    private val s3 = mockk<S3Client>()
    private val client = UploadZoneClient(s3)

    private fun metadata(vararg pairs: Pair<String, String>) {
        every { s3.headObject(any<Consumer<HeadObjectRequest.Builder>>()) } returns
            HeadObjectResponse.builder().metadata(mapOf(*pairs)).build()
    }

    @Test
    fun `uses the tz metadata`() {
        metadata("tz" to "America/New_York")
        assertEquals(ZoneId.of("America/New_York"), client.zoneOf("b", "k"))
    }

    @Test
    fun `falls back to UTC when tz is missing or invalid`() {
        metadata()
        assertEquals(ZoneOffset.UTC, client.zoneOf("b", "k"))
        metadata("tz" to "Mars/Base")
        assertEquals(ZoneOffset.UTC, client.zoneOf("b", "k"))
    }

    @Test
    fun `falls back to UTC when S3 fails`() {
        every { s3.headObject(any<Consumer<HeadObjectRequest.Builder>>()) } throws
            NoSuchKeyException.builder().message("gone").build()
        assertEquals(ZoneOffset.UTC, client.zoneOf("b", "k"))
    }
}
