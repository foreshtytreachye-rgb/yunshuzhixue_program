package com.yunshu.zhixue.modules.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.config.properties.AiProperties;
import com.yunshu.zhixue.modules.ai.dto.ShortAnswerGradeResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 简答批改（04 P-P02）：OpenAI 兼容协议同步调用；未配置、超时或返回不可解析时降级为关键词判分。
 * 本题无参考答案等确实无法批改的情况返回 20010。
 */
@Service
public class ShortAnswerGradingService {

    private static final Logger log = LoggerFactory.getLogger(ShortAnswerGradingService.class);

    private static final int MAX_SCORE = 10;
    private static final int PASS_SCORE = 6;
    private static final int MAX_KEY_POINTS = 6;
    private static final Pattern PHRASE_SEPARATOR =
            Pattern.compile("[，。；、,.;:：!！?？\\n\\r\\t（）()【】\\[\\]“”\"'|/]+");

    private final AiProperties properties;
    private final ObjectMapper objectMapper;
    private final String systemPrompt;

    public ShortAnswerGradingService(AiProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.systemPrompt = loadPrompt();
    }

    public ShortAnswerGradeResult grade(String question, String referenceAnswer, String studentAnswer,
                                        String tags) {
        String reference = referenceAnswer == null ? "" : referenceAnswer.trim();
        if (reference.isEmpty()) {
            throw new BusinessException(ErrorCode.AI_UNAVAILABLE, "该题缺少参考答案，暂无法批改");
        }
        if (!properties.configured()) {
            return fallback(reference, studentAnswer, tags);
        }
        try {
            return callModel(question, reference, studentAnswer, tags);
        } catch (Exception ex) {
            log.warn("AI 简答批改失败，降级为关键词判分: {}", ex.getMessage());
            return fallback(reference, studentAnswer, tags);
        }
    }

    /* ---------------- AI 调用 ---------------- */

    private ShortAnswerGradeResult callModel(String question, String reference, String studentAnswer,
                                             String tags) throws IOException {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("model", properties.model());
        request.put("temperature", 0.2);
        request.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt(question, reference, studentAnswer, tags))));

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

        String content = extractContent(body);
        ShortAnswerGradeResult result = parseContent(content, reference);
        if (result == null) {
            throw new IllegalStateException("AI 返回内容不可解析");
        }
        return result;
    }

    private String userPrompt(String question, String reference, String studentAnswer, String tags) {
        return """
                题干：
                %s

                参考答案：
                %s

                学员答案：
                %s

                题目标签：%s
                """.formatted(nullToDash(question), reference, studentAnswer, nullToDash(tags));
    }

    private String extractContent(String responseBody) throws IOException {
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
    }

    private ShortAnswerGradeResult parseContent(String content, String reference) {
        if (content == null) {
            return null;
        }
        int start = content.indexOf('{');
        int end = content.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(content.substring(start, end + 1));
            Integer score = scoreOf(node.path("score"));
            if (score == null) {
                return null;
            }
            String feedback = node.path("feedback").isTextual()
                    ? node.path("feedback").asText().trim()
                    : "";
            if (feedback.isEmpty()) {
                feedback = "AI 已完成批改，请结合参考答案复盘关键知识点。";
            }
            List<String> keyPoints = keyPointsOf(node.path("keyPoints"));
            if (keyPoints.isEmpty()) {
                keyPoints = List.of("对照参考答案复盘答题要点");
            }
            return new ShortAnswerGradeResult(clampScore(score), feedback, keyPoints, reference, false);
        } catch (IOException ex) {
            return null;
        }
    }

    private Integer scoreOf(JsonNode node) {
        if (node.isNumber()) {
            return node.asInt();
        }
        if (node.isTextual()) {
            try {
                return (int) Math.round(Double.parseDouble(node.asText().trim()));
            } catch (NumberFormatException ex) {
                return null;
            }
        }
        return null;
    }

    private List<String> keyPointsOf(JsonNode node) {
        List<String> points = new ArrayList<>();
        if (node.isArray()) {
            for (JsonNode item : node) {
                if (item.isTextual() && !item.asText().isBlank()) {
                    points.add(item.asText().trim());
                }
            }
        } else if (node.isTextual() && !node.asText().isBlank()) {
            points.add(node.asText().trim());
        }
        return points;
    }

    /* ---------------- 关键词降级判分 ---------------- */

    private ShortAnswerGradeResult fallback(String reference, String studentAnswer, String tags) {
        List<String> phrases = extractPhrases(reference, tags);
        if (phrases.isEmpty()) {
            throw new BusinessException(ErrorCode.AI_UNAVAILABLE, "该题缺少可用的参考答案要点，暂无法批改");
        }
        String normalizedAnswer = studentAnswer.toLowerCase(Locale.ROOT);
        List<String> keyPoints = new ArrayList<>(phrases.size());
        int hit = 0;
        for (String phrase : phrases) {
            boolean matched = normalizedAnswer.contains(phrase.toLowerCase(Locale.ROOT));
            if (matched) {
                hit++;
            }
            keyPoints.add((matched ? "✓ " : "✗ ") + phrase);
        }
        int score = (int) Math.round(hit * 10.0 / phrases.size());
        if (studentAnswer.trim().length() < 10) {
            score = Math.min(score, 5);
        }
        score = Math.max(0, Math.min(MAX_SCORE, score));
        String feedback = "AI 批改暂不可用，已按关键点命中度给出参考评分（命中 %d / %d 个要点），仅供参考，建议人工复核。"
                .formatted(hit, phrases.size());
        return new ShortAnswerGradeResult(score, feedback, keyPoints, reference, true);
    }

    /**
     * 关键词优先从参考答案中提取；标签只是知识点分类，不参与命中计分。
     * 仅当参考答案无法切分出要点时，才退回使用标签作为参考要点。
     */
    private List<String> extractPhrases(String reference, String tags) {
        Set<String> phrases = new LinkedHashSet<>();
        Arrays.stream(PHRASE_SEPARATOR.split(reference))
                .map(value -> value.trim())
                .filter(value -> value.length() >= 2)
                .map(value -> value.length() > 40 ? value.substring(0, 40) : value)
                .forEach(phrases::add);
        if (phrases.isEmpty() && tags != null) {
            Arrays.stream(tags.split("[,，、;；]"))
                    .map(value -> value.trim())
                    .filter(value -> !value.isEmpty() && value.length() <= 30)
                    .forEach(phrases::add);
        }
        if (phrases.isEmpty()) {
            phrases.add(reference.length() > 40 ? reference.substring(0, 40) : reference);
        }
        return phrases.stream().limit(MAX_KEY_POINTS).toList();
    }

    private int clampScore(int score) {
        return Math.max(0, Math.min(MAX_SCORE, score));
    }

    public boolean passed(int score) {
        return score >= PASS_SCORE;
    }

    private static String nullToDash(String value) {
        return value == null || value.isBlank() ? "（无）" : value;
    }

    private String loadPrompt() {
        try {
            return new ClassPathResource("prompts/short-answer-grading.md")
                    .getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("简答批改提示词加载失败", ex);
        }
    }
}
