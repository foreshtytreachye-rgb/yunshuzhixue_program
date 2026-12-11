package com.yunshu.zhixue.modules.auth.service;

import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.modules.auth.dto.SmsCodeResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * 短信验证码（04 2.12）：
 * 6 位数字、5 分钟一次性；60 秒冷却、每日 10 次、连续校验失败 5 次作废。
 * 开发态使用模拟通道，响应中回显 devCode 并打印日志。
 */
@Service
public class SmsCodeService {

    private static final Logger log = LoggerFactory.getLogger(SmsCodeService.class);
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final Duration CODE_TTL = Duration.ofMinutes(5);
    private static final Duration COOLDOWN = Duration.ofSeconds(60);
    private static final int DAILY_LIMIT = 10;
    private static final int MAX_VERIFY_FAILURES = 5;
    private static final String CODE_PREFIX = "sms:code:";
    private static final String COOLDOWN_PREFIX = "sms:cooldown:";
    private static final String DAYCOUNT_PREFIX = "sms:daycount:";
    private static final String FAIL_PREFIX = "sms:fail:";

    private final StringRedisTemplate redis;
    private final Environment environment;
    private final SecureRandom random = new SecureRandom();

    public SmsCodeService(StringRedisTemplate redis, Environment environment) {
        this.redis = redis;
        this.environment = environment;
    }

    public SmsCodeResponse send(String mobile, String type) {
        if (Boolean.TRUE.equals(redis.hasKey(COOLDOWN_PREFIX + mobile))) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "验证码发送过于频繁，请 60 秒后重试");
        }

        Long dailyCount = redis.opsForValue().increment(DAYCOUNT_PREFIX + mobile);
        if (dailyCount != null && dailyCount == 1) {
            redis.expire(DAYCOUNT_PREFIX + mobile, secondsUntilNextShanghaiDay());
        }
        if (dailyCount != null && dailyCount > DAILY_LIMIT) {
            throw new BusinessException(ErrorCode.SMS_DAILY_LIMIT);
        }

        String code = String.format("%06d", random.nextInt(1_000_000));
        redis.opsForValue().set(codeKey(type, mobile), code, CODE_TTL);
        redis.delete(failKey(type, mobile));
        redis.opsForValue().set(COOLDOWN_PREFIX + mobile, "1", COOLDOWN);

        boolean dev = environment.acceptsProfiles(Profiles.of("dev"));
        if (dev) {
            log.info("开发态短信验证码：type={}, mobile={}, code={}", type, mobile, code);
        }
        return new SmsCodeResponse((int) CODE_TTL.toSeconds(), dev ? code : null);
    }

    /** 校验并消费验证码；连续失败 5 次立即作废。 */
    public void verify(String mobile, String type, String code) {
        String key = codeKey(type, mobile);
        String stored = redis.opsForValue().get(key);
        if (stored == null) {
            throw new BusinessException(ErrorCode.SMS_CODE_INVALID);
        }
        if (!stored.equals(code)) {
            Long failures = redis.opsForValue().increment(failKey(type, mobile));
            redis.expire(failKey(type, mobile), CODE_TTL);
            if (failures != null && failures >= MAX_VERIFY_FAILURES) {
                redis.delete(key);
                redis.delete(failKey(type, mobile));
            }
            throw new BusinessException(ErrorCode.SMS_CODE_INVALID);
        }
        redis.delete(key);
        redis.delete(failKey(type, mobile));
    }

    private String codeKey(String type, String mobile) {
        return CODE_PREFIX + type + ":" + mobile;
    }

    private String failKey(String type, String mobile) {
        return FAIL_PREFIX + type + ":" + mobile;
    }

    /** 距离上海时区次日 0 点的秒数。 */
    private Duration secondsUntilNextShanghaiDay() {
        ZonedDateTime now = ZonedDateTime.now(SHANGHAI);
        ZonedDateTime nextDay = LocalDate.now(SHANGHAI).plusDays(1).atStartOfDay(SHANGHAI);
        return Duration.between(now, nextDay);
    }
}
