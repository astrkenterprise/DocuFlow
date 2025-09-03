package com.docuflow.config;

import com.theokanning.openai.service.OpenAiService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration
@Slf4j
public class OpenAIConfig {
    
    @Value("${docuflow.openai.api-key}")
    private String apiKey;
    
    @Bean
    public OpenAiService openAiService() {
        if ("your-openai-api-key-here".equals(apiKey)) {
            log.warn("OpenAI API key not configured. AI features will not work.");
            return null;
        }
        return new OpenAiService(apiKey, Duration.ofSeconds(60));
    }
}