package com.yunshu.zhixue.modules.auth.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.modules.auth.dto.PasswordLoginRequest;
import com.yunshu.zhixue.modules.auth.dto.RegisterRequest;
import com.yunshu.zhixue.modules.auth.dto.SmsCodeRequest;
import com.yunshu.zhixue.modules.auth.dto.SmsCodeResponse;
import com.yunshu.zhixue.modules.auth.dto.SmsLoginRequest;
import com.yunshu.zhixue.modules.auth.dto.TokenPairResponse;
import com.yunshu.zhixue.modules.student.entity.Student;
import com.yunshu.zhixue.modules.student.mapper.StudentMapper;
import com.yunshu.zhixue.security.JwtAudience;
import com.yunshu.zhixue.security.JwtService;
import com.yunshu.zhixue.security.TokenBlacklistService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

/** 学员端认证：验证码、注册、密码/验证码登录、刷新、退出（P-A01~P-A04、P-A07、P-A08）。 */
@Service
public class PortalAuthService {

    private static final String REFRESH_PREFIX = "portal:refresh:";
    private static final String FAIL_PREFIX = "login:fail:";
    private static final String LOCK_PREFIX = "login:lock:";
    private static final int MAX_FAILURES = 5;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(5);

    private final StudentMapper studentMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final StringRedisTemplate redis;
    private final TokenBlacklistService blacklistService;
    private final SmsCodeService smsCodeService;

    public PortalAuthService(StudentMapper studentMapper,
                             PasswordEncoder passwordEncoder,
                             JwtService jwtService,
                             StringRedisTemplate redis,
                             TokenBlacklistService blacklistService,
                             SmsCodeService smsCodeService) {
        this.studentMapper = studentMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.redis = redis;
        this.blacklistService = blacklistService;
        this.smsCodeService = smsCodeService;
    }

    /* ---------------- P-A01 发送验证码 ---------------- */

    public SmsCodeResponse sendSmsCode(SmsCodeRequest request) {
        String mobile = request.mobile().trim();
        String type = request.type();
        if ("register".equals(type) && studentMapper.countByMobileAny(mobile) > 0) {
            throw new BusinessException(ErrorCode.STUDENT_CONTACT_TAKEN, "该手机号已被注册");
        }
        if ("reset".equals(type) && studentMapper.selectByMobile(mobile) == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "该手机号尚未注册");
        }
        return smsCodeService.send(mobile, type);
    }

    /* ---------------- P-A02 注册 ---------------- */

    @Transactional
    public TokenPairResponse register(RegisterRequest request) {
        String mobile = request.mobile().trim();
        if (studentMapper.countByMobileAny(mobile) > 0) {
            throw new BusinessException(ErrorCode.STUDENT_CONTACT_TAKEN, "该手机号已被注册");
        }
        validatePassword(request.password());
        smsCodeService.verify(mobile, "register", request.code());

        Student student = new Student();
        student.setMobile(mobile);
        student.setPasswordHash(passwordEncoder.encode(request.password()));
        student.setNickname("用户" + mobile.substring(mobile.length() - 4));
        student.setGender(0);
        student.setGuideFinished(0);
        student.setStatus(1);
        student.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        student.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        try {
            studentMapper.insert(student);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(ErrorCode.STUDENT_CONTACT_TAKEN, "该手机号已被注册");
        }
        return completeLogin(student);
    }

    /* ---------------- P-A03 密码登录 ---------------- */

    public TokenPairResponse loginByPassword(PasswordLoginRequest request) {
        String account = request.account().trim();
        if (Boolean.TRUE.equals(redis.hasKey(LOCK_PREFIX + account))) {
            throw new BusinessException(ErrorCode.STUDENT_LOCKED);
        }

        List<Student> matches = studentMapper.selectByAccount(account);
        if (matches.size() != 1) {
            registerFailure(account);
            throw new BusinessException(ErrorCode.STUDENT_BAD_CREDENTIALS);
        }
        Student student = matches.get(0);
        if (student.getStatus() == null || student.getStatus() != 1) {
            throw new BusinessException(ErrorCode.STUDENT_DISABLED);
        }
        if (!passwordEncoder.matches(request.password(), student.getPasswordHash())) {
            registerFailure(account);
            throw new BusinessException(ErrorCode.STUDENT_BAD_CREDENTIALS);
        }

        clearFailures(account);
        return completeLogin(student);
    }

    /* ---------------- P-A04 验证码登录 ---------------- */

    public TokenPairResponse loginBySms(SmsLoginRequest request) {
        String mobile = request.mobile().trim();
        smsCodeService.verify(mobile, "login", request.code());

        Student student = studentMapper.selectByMobile(mobile);
        if (student == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "该手机号尚未注册，请先注册");
        }
        if (student.getStatus() == null || student.getStatus() != 1) {
            throw new BusinessException(ErrorCode.STUDENT_DISABLED);
        }
        return completeLogin(student);
    }

    /* ---------------- P-A07 刷新令牌 ---------------- */

    public TokenPairResponse refresh(String refreshToken) {
        JwtService.JwtClaims claims = parseRefresh(refreshToken);
        String key = REFRESH_PREFIX + claims.jti();
        String storedUserId = redis.opsForValue().get(key);
        if (storedUserId == null || !storedUserId.equals(String.valueOf(claims.userId()))) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        Student student = studentMapper.selectById(claims.userId());
        if (student == null || student.getStatus() == null || student.getStatus() != 1) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        redis.delete(key);
        JwtService.TokenPair pair = jwtService.issue(JwtAudience.PORTAL, student.getId(), student.getMobile());
        storeRefreshToken(pair.refreshToken(), student.getId());
        return TokenPairResponse.of(pair);
    }

    /* ---------------- P-A08 退出 ---------------- */

    /** 幂等退出：黑名单访问令牌、删除刷新令牌；无效令牌不报错。 */
    public void logout(String authorizationHeader, String refreshTokenHeader) {
        String accessToken = stripBearer(authorizationHeader);
        if (accessToken != null) {
            try {
                JwtService.JwtClaims claims = jwtService.parseAccess(JwtAudience.PORTAL, accessToken);
                blacklistService.blacklist(claims.jti(), claims.expiresAt());
            } catch (Exception ignored) {
                // 令牌已失效时仍需完成本地登出
            }
        }
        if (refreshTokenHeader != null && !refreshTokenHeader.isBlank()) {
            try {
                JwtService.JwtClaims claims = jwtService.parseRefresh(JwtAudience.PORTAL, refreshTokenHeader);
                redis.delete(REFRESH_PREFIX + claims.jti());
            } catch (Exception ignored) {
                // 幂等
            }
        }
    }

    private TokenPairResponse completeLogin(Student student) {
        JwtService.TokenPair pair = jwtService.issue(JwtAudience.PORTAL, student.getId(), student.getMobile());
        storeRefreshToken(pair.refreshToken(), student.getId());
        studentMapper.update(null, Wrappers.<Student>lambdaUpdate()
                .eq(Student::getId, student.getId())
                .set(Student::getLastLoginAt, LocalDateTime.now(ZoneOffset.UTC)));
        return TokenPairResponse.of(pair);
    }

    private void storeRefreshToken(String refreshToken, Long studentId) {
        JwtService.JwtClaims claims = jwtService.parseRefresh(JwtAudience.PORTAL, refreshToken);
        long ttlSeconds = Math.max(1, Duration.between(Instant.now(), claims.expiresAt()).toSeconds());
        redis.opsForValue().set(
                REFRESH_PREFIX + claims.jti(),
                String.valueOf(studentId),
                Duration.ofSeconds(ttlSeconds));
    }

    private JwtService.JwtClaims parseRefresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        try {
            return jwtService.parseRefresh(JwtAudience.PORTAL, refreshToken);
        } catch (Exception ex) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
    }

    private void validatePassword(String password) {
        if (password == null || password.isBlank() || password.length() < 6 || password.length() > 20) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "密码长度需为 6-20 位");
        }
    }

    private void registerFailure(String account) {
        String failKey = FAIL_PREFIX + account;
        Long count = redis.opsForValue().increment(failKey);
        redis.expire(failKey, LOCK_DURATION);
        if (count != null && count >= MAX_FAILURES) {
            redis.opsForValue().set(LOCK_PREFIX + account, "1", LOCK_DURATION);
            redis.delete(failKey);
            throw new BusinessException(ErrorCode.STUDENT_LOCKED);
        }
    }

    private void clearFailures(String account) {
        redis.delete(FAIL_PREFIX + account);
        redis.delete(LOCK_PREFIX + account);
    }

    private String stripBearer(String header) {
        if (header == null || !header.startsWith("Bearer ")) {
            return null;
        }
        String token = header.substring("Bearer ".length()).trim();
        return token.isEmpty() ? null : token;
    }
}
