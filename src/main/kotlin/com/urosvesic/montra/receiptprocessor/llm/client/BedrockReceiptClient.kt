package com.urosvesic.montra.receiptprocessor.llm.client

import com.urosvesic.montra.receiptprocessor.llm.config.BedrockProperties
import com.urosvesic.montra.receiptprocessor.llm.dto.LlmReceipt
import org.slf4j.LoggerFactory
import org.springframework.core.io.ClassPathResource
import org.springframework.stereotype.Component
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient
import software.amazon.awssdk.services.bedrockruntime.model.ContentBlock
import software.amazon.awssdk.services.bedrockruntime.model.ConversationRole
import software.amazon.awssdk.services.bedrockruntime.model.ConverseRequest
import software.amazon.awssdk.services.bedrockruntime.model.InferenceConfiguration
import software.amazon.awssdk.services.bedrockruntime.model.JsonSchemaDefinition
import software.amazon.awssdk.services.bedrockruntime.model.Message
import software.amazon.awssdk.services.bedrockruntime.model.OutputConfig
import software.amazon.awssdk.services.bedrockruntime.model.OutputFormat
import software.amazon.awssdk.services.bedrockruntime.model.OutputFormatStructure
import software.amazon.awssdk.services.bedrockruntime.model.OutputFormatType
import software.amazon.awssdk.services.bedrockruntime.model.SystemContentBlock
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.readValue

/**
 * Structured extraction with Bedrock's native structured output (Converse outputConfig):
 * the response text is constrained to the JSON schema in llm/receipt-schema.json.
 */
@Component
class BedrockReceiptClient(
    private val bedrock: BedrockRuntimeClient,
    private val properties: BedrockProperties,
    private val jsonMapper: JsonMapper,
) {
    private val log = LoggerFactory.getLogger(javaClass)


    private val systemPrompt = ClassPathResource("llm/receipt-system-prompt.txt").getContentAsString(Charsets.UTF_8)

    private val outputConfig: OutputConfig = OutputConfig.builder()
        .textFormat(
            OutputFormat.builder()
                .type(OutputFormatType.JSON_SCHEMA)
                .structure(
                    OutputFormatStructure.builder()
                        .jsonSchema(
                            JsonSchemaDefinition.builder()
                                .name("receipt")
                                .schema(ClassPathResource("llm/receipt-schema.json").getContentAsString(Charsets.UTF_8))
                                .build(),
                        )
                        .build(),
                )
                .build(),
        )
        .build()

    fun extractReceipt(receiptText: String): LlmReceipt {
        val request = ConverseRequest.builder()
            .modelId(properties.modelId)
            .system(SystemContentBlock.fromText(systemPrompt))
            .messages(
                Message.builder()
                    .role(ConversationRole.USER)
                    .content(ContentBlock.fromText(receiptText))
                    .build(),
            )
            .outputConfig(outputConfig)
            .inferenceConfig(InferenceConfiguration.builder().maxTokens(properties.maxTokens).build())
            .build()

        val response = bedrock.converse(request)
        log.info(
            "Bedrock converse latencyMs={} inputTokens={} outputTokens={} stopReason={}",
            response.metrics()?.latencyMs(),
            response.usage()?.inputTokens(),
            response.usage()?.outputTokens(),
            response.stopReasonAsString(),
        )

        val text = response.output().message().content()
            .firstNotNullOfOrNull { it.text() }
            ?: error("Model returned no text")

        return jsonMapper.readValue(text)
    }
}
