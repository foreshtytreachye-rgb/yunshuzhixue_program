package com.yunshu.zhixue.modules.interview.service;

import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** AI 面试每日配额：Redis 原子计数，次日 0 点重置（04 §2.12）。 */
@Service
public class InterviewQuotaService {

    private static final int DAILY_LIMIT = 5;
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DefaultRedisScript<Long> CONSUME_SCRIPT = new DefaultRedisScript<>(
            """
            local current = tonumber(redis.call('GET', KEYS[1]) or '0')
            if current >= tonumber(ARGV[1]) then
              return 0
            end
            local value = redis.call('INCR', KEYS[1])
            if value == 1 then
              redis.call('EXPIRE', KEYS[1], ARGV[2])
            end
            return 1
            """, Long.class);

    private final StringRedisTemplate redis;

    public InterviewQuotaService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public int remaining(Long studentId) {
        String value = redis.opsForValue().get(key(studentId));
        long used = value == null ? 0 : parse(value);
        return (int) Math.max(0, DAILY_LIMIT - used);
    }

    /** 原子扣减；配额不足抛 20007。 */
    public void consume(Long studentId) {
        Long result = redis.execute(CONSUME_SCRIPT, List.of(key(studentId)),
                String.valueOf(DAILY_LIMIT), String.valueOf(ttlSeconds()));
        if (result == null || result != 1L) {
            throw new BusinessException(ErrorCode.INTERVIEW_QUOTA_EXHAUSTED);
        }
    }

    public int dailyLimit() {
        return DAILY_LIMIT;
    }

    private String key(Long studentId) {
        return "interview:quota:" + studentId + ":" + LocalDateTime.now(SHANGHAI).format(DAY_FORMAT);
    }

    private long ttlSeconds() {
        LocalDateTime now = LocalDateTime.now(SHANGHAI);
        LocalDateTime nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay();
        long seconds = Duration.between(now, nextMidnight).toSeconds() + 5;
        return seconds > 0 ? seconds : 86400;
    }

    private long parse(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ex) {
            return 0;
        }
    }
}
