package com.example.ragdemo.service;

import com.example.ragdemo.config.RagProperties;
import com.example.ragdemo.util.EnvFiles;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;

@Service
public class DeepSeekClient {
    private final RagProperties properties;
    private final RestClient.Builder restClientBuilder;

    public DeepSeekClient(RagProperties properties, RestClient.Builder restClientBuilder) {
        this.properties = properties;
        this.restClientBuilder = restClientBuilder;
    }

    public String chat(List<Message> messages) {
        String apiKey = configuredApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("缺少 DEEPSEEK_API_KEY，请在项目根目录 .env 或系统环境变量中配置");
        }

        RestClient client = restClientBuilder
                .baseUrl(properties.getDeepseek().getBaseUrl())
                .build();

        DeepSeekResponse response = client.post()
                .uri("/chat/completions")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + apiKey)
                .body(new DeepSeekRequest(properties.getDeepseek().getModel(), messages, 0.2))
                .retrieve()
                .body(DeepSeekResponse.class);

        if (response == null || response.choices() == null || response.choices().isEmpty()) {
            throw new IllegalStateException("DeepSeek 返回为空");
        }
        return response.choices().get(0).message().content();
    }

    private String configuredApiKey() {
        String fromConfig = properties.getDeepseek().getApiKey();
        if (fromConfig != null && !fromConfig.isBlank()) {
            return fromConfig;
        }
        return EnvFiles.get("DEEPSEEK_API_KEY").orElse("");
    }

    public record Message(String role, String content) {
    }

    private record DeepSeekRequest(
            String model,
            List<Message> messages,
            double temperature
    ) {
    }

    private record DeepSeekResponse(List<Choice> choices) {
    }

    private record Choice(Message message) {
    }
}
