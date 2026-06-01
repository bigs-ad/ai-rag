package com.example.ragdemo.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "rag")
public class RagProperties {
    private final DeepSeek deepseek = new DeepSeek();

    public DeepSeek getDeepseek() {
        return deepseek;
    }

    public static class DeepSeek {
        private String apiKey;
        private String baseUrl = "https://api.deepseek.com";
        private String model = "deepseek-chat";

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public String getBaseUrl() {
            if (baseUrl == null || baseUrl.isBlank()) {
                return "https://api.deepseek.com";
            }
            return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public String getModel() {
            return model == null || model.isBlank() ? "deepseek-chat" : model;
        }

        public void setModel(String model) {
            this.model = model;
        }
    }
}
