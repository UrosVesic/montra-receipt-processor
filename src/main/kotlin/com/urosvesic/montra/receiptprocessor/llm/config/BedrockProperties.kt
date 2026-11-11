package com.urosvesic.montra.receiptprocessor.llm.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("montra.bedrock")
data class BedrockProperties(
    /** Inference profile id; the eu. prefix keeps requests in EU regions. */
    val modelId: String,
    val maxTokens: Int = 4096,
)
