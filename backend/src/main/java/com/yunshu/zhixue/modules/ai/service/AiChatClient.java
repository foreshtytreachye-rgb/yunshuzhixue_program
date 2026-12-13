package com.yunshu.zhixue.modules.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunshu.zhixue.config.properties.AiProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * OpenAI 兼容协议的同步对话客户端（02 D15）。
 * 仅负责一次完整调用与 content 抽取；提示词、结果解析与降级由调用方负责。
 */
@Component
public class AiChatClient {

    private final AiProperties properties;
    private final ObjectMapper objectMapper;

    public AiChatClient(AiProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public boolean configured() {
        return properties.configured();
    }

    public String complete(String systemPrompt, String userPrompt) {
        return complete(systemPrompt, userPrompt, 0.2);
    }

    public String complete(String systemPrompt, String userPrompt, double temperature) {
        if (!configured()) {
            throw new IllegalStateException("AI 未配置");
        }
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("model", properties.model());
        request.put("temperature", temperature);
        request.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt)));

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        int timeoutMillis = Math.toIntExact(properties.timeout().toMillis());
        requestFactory.setConnectTimeout(timeoutMillis);
        requestFactory.setReadTimeout(timeoutMillis);

        String body = RestClient.builder()
                .requestFactory(requestFactory)
                .build()
                .post()
                .uri(properties.chatCompletionsUrl())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.apiKey().trim())
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(String.class);
        return extractContent(body);
    }

    private String extractContent(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            if (content.isTextual()) {
                return content.asText();
            }
            if (content.isArray()) {
                StringBuilder text = new StringBuilder();
                for (JsonNode part : content) {
                    if (part.isTextual()) {
                        text.append(part.asText());
                    } else if (part.path("text").isTextual()) {
                        text.append(part.path("text").asText());
                    }
                }
                return text.toString();
            }
            throw new IllegalStateException("AI 响应缺少 message.content");
        } catch (IOException ex) {
            throw new IllegalStateException("AI 响应解析失败", ex);
        }
    }
}
