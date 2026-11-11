package com.urosvesic.montra.receiptprocessor.ocr.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import software.amazon.awssdk.services.rekognition.RekognitionClient

/** No Spring Cloud AWS starter for Rekognition; region and credentials come from the default chains. */
@Configuration
class RekognitionConfig {

    @Bean(destroyMethod = "close")
    fun rekognitionClient(): RekognitionClient = RekognitionClient.create()
}
