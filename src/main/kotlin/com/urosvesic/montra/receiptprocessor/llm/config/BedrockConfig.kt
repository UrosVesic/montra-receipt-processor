package com.urosvesic.montra.receiptprocessor.llm.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import software.amazon.awssdk.awscore.retry.AwsRetryStrategy
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient
import java.time.Duration

/** No Spring Cloud AWS starter for Bedrock; region and credentials come from the default chains. */
@Configuration
class BedrockConfig {

    @Bean(destroyMethod = "close")
    fun bedrockRuntimeClient(): BedrockRuntimeClient =
        BedrockRuntimeClient.builder()
            .overrideConfiguration(
                ClientOverrideConfiguration.builder()
                    // Adaptive retry backs off on 429s and rate-limits this client, so a throttled call
                    // usually succeeds within the same invocation instead of waiting for an SQS redelivery.
                    .retryStrategy(AwsRetryStrategy.adaptiveRetryStrategy().toBuilder().maxAttempts(MAX_ATTEMPTS).build())
                    // one LLM call takes seconds; cap each attempt
                    .apiCallAttemptTimeout(Duration.ofSeconds(15))
                    // all attempts together must finish well within the 30 s Lambda timeout
                    .apiCallTimeout(Duration.ofSeconds(22))
                    .build(),
            )
            .build()

    private companion object {
        const val MAX_ATTEMPTS = 8
    }
}
