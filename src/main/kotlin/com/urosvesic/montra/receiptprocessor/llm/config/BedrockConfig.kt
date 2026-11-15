package com.urosvesic.montra.receiptprocessor.llm.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient
import java.time.Duration

/** No Spring Cloud AWS starter for Bedrock; region and credentials come from the default chains. */
@Configuration
class BedrockConfig {

    @Bean(destroyMethod = "close")
    fun bedrockRuntimeClient(): BedrockRuntimeClient =
        BedrockRuntimeClient.builder()
            // an LLM call takes seconds, not milliseconds; keep well below the Lambda timeout
            .overrideConfiguration(ClientOverrideConfiguration.builder().apiCallTimeout(Duration.ofSeconds(22)).build())
            .build()
}
