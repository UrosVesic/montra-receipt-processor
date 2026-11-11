package com.urosvesic.montra.receiptprocessor.handler.dto

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty

// Body of an SQS message sent by an S3 bucket notification.
// S3 also sends a one-off {"Event":"s3:TestEvent",...} when the notification is created.
@JsonIgnoreProperties(ignoreUnknown = true)
data class S3EventNotification(
    @param:JsonProperty("Records") val records: List<S3EventRecord> = emptyList(),
    @param:JsonProperty("Event") val event: String? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class S3EventRecord(
    val eventName: String,
    val eventTime: String? = null,
    val s3: S3Entity,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class S3Entity(
    val bucket: S3Bucket,
    @param:JsonProperty("object") val obj: S3Object,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class S3Bucket(val name: String)

@JsonIgnoreProperties(ignoreUnknown = true)
data class S3Object(
    val key: String,
    val size: Long? = null,
)
