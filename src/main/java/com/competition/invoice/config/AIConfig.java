package com.competition.invoice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestTemplate;

import java.util.Collections;

/**
 * AI 服务配置 - Anthropic Claude API
 */
@Configuration
public class AIConfig {

    @Bean
    @ConfigurationProperties(prefix = "ai.anthropic")
    public AnthropicProperties anthropicProperties() {
        return new AnthropicProperties();
    }

    @Bean
    public RestTemplate restTemplate() {
        RestTemplate restTemplate = new RestTemplate();
        // 不设置默认 headers，每次请求动态设置
        return restTemplate;
    }

    public static class AnthropicProperties {
        private String apiKey;
        private String baseUrl = "https://api.deepseek.com/anthropic";
        private String model = "deepseek-v4-pro";
        private int maxTokens = 4096;

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public String getModel() {
            return model;
        }

        public void setModel(String model) {
            this.model = model;
        }

        public int getMaxTokens() {
            return maxTokens;
        }

        public void setMaxTokens(int maxTokens) {
            this.maxTokens = maxTokens;
        }

        public boolean isDemoMode() {
            return "demo-key".equals(apiKey) || apiKey == null || apiKey.isBlank();
        }
    }
}
