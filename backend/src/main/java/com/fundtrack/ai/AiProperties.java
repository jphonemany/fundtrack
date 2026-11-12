package com.fundtrack.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Any OpenAI-compatible chat endpoint works: Ollama locally (free), or a hosted model in AWS.
 * Leave base-url empty to use the rule-based analyzer only.
 */
@ConfigurationProperties(prefix = "app.ai")
public record AiProperties(String baseUrl, String model, String apiKey) {

    public boolean enabled() {
        return baseUrl != null && !baseUrl.isBlank() && model != null && !model.isBlank();
    }
}
