package com.yunshu.zhixue.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * AI 能力配置（02 D15）：OpenAI 兼容协议，供应商通过 base-url / model / api-key 切换，不落库。
 * base-url 需包含版本路径（如 https://api.deepseek.com/v1），调用时在其后拼接 /chat/completions。
 */
@ConfigurationProperties(prefix = "app.ai")
public record AiProperties(String baseUrl, String model, String apiKey, Duration timeout) {

    public AiProperties {
        if (timeout == null) {
            timeout = Duration.ofSeconds(40);
        }
    }

    public boolean configured() {
        return hasText(baseUrl) && hasText(model) && hasText(apiKey);
    }

    public String chatCompletionsUrl() {
        String base = baseUrl.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + "/chat/completions";
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
