package com.yunshu.zhixue.modules.interview.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunshu.zhixue.modules.interview.dto.InterviewSessionState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/** 面试临时会话 Redis 存储：interview:temp:{sessionId}，TTL 24h（D4-4）。 */
@Component
public class InterviewSessionStore {

    private static final Logger log = LoggerFactory.getLogger(InterviewSessionStore.class);
    private static final String PREFIX = "interview:temp:";
    private static final Duration TTL = Duration.ofHours(24);

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public InterviewSessionStore(StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    public void save(String sessionId, InterviewSessionState state) {
        try {
            redis.opsForValue().set(PREFIX + sessionId, objectMapper.writeValueAsString(state), TTL);
        } catch (Exception ex) {
            throw new IllegalStateException("面试会话保存失败", ex);
        }
    }

    public InterviewSessionState get(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return null;
        }
        String raw = redis.opsForValue().get(PREFIX + sessionId);
        if (raw == null) {
            return null;
        }
        try {
            return objectMapper.readValue(raw, InterviewSessionState.class);
        } catch (Exception ex) {
            log.warn("面试会话反序列化失败: {}", ex.getMessage());
            return null;
        }
    }

    public void delete(String sessionId) {
        redis.delete(PREFIX + sessionId);
    }
}
