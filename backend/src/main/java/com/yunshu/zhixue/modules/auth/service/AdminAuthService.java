package com.yunshu.zhixue.modules.auth.service;

import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.modules.auth.dto.AdminLoginRequest;
import com.yunshu.zhixue.modules.auth.dto.AdminProfileResponse;
import com.yunshu.zhixue.modules.auth.dto.TokenPairResponse;
import com.yunshu.zhixue.modules.system.dto.AdminAccount;
import com.yunshu.zhixue.modules.system.service.AdminAccountService;
import com.yunshu.zhixue.modules.system.service.OperationLogPublisher;
import com.yunshu.zhixue.security.JwtAudience;
import com.yunshu.zhixue.security.JwtService;
import com.yunshu.zhixue.security.LoginUser;
import com.yunshu.zhixue.security.SecurityUtils;
import com.yunshu.zhixue.security.TokenBlacklistService;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

/** 管理端认证：登录、刷新、登出、当前管理员信息（A-A01~A-A04）。 */
@Service
public class AdminAuthService {

    private static final String FAIL_PREFIX = "admin:login:fail:";
    private static final String LOCK_PREFIX = "admin:login:lock:";
    private static final String REFRESH_PREFIX = "admin:refresh:";
    private static final int MAX_FAILURES = 5;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(5);

    private final AdminAccountService accountService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final StringRedisTemplate redis;
    private final TokenBlacklistService blacklistService;
    private final OperationLogPublisher operationLogPublisher;

    public AdminAuthService(AdminAccountService accountService,
                            PasswordEncoder passwordEncoder,
                            JwtService jwtService,
                            StringRedisTemplate redis,
                            TokenBlacklistService blacklistService,
                            OperationLogPublisher operationLogPublisher) {
        this.accountService = accountService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.redis = redis;
        this.blacklistService = blacklistService;
        this.operationLogPublisher = operationLogPublisher;
    }

    public TokenPairResponse login(AdminLoginRequest request) {
        String account = request.account().trim();
        if (Boolean.TRUE.equals(redis.hasKey(LOCK_PREFIX + account))) {
            throw new BusinessException(ErrorCode.ADMIN_LOCKED);
        }

        AdminAccount admin = accountService.findByAccount(account).orElse(null);
        if (admin == null) {
            registerFailure(account);
            throw new BusinessException(ErrorCode.ADMIN_BAD_CREDENTIALS);
        }
        if (admin.status() == null || admin.status() != 1) {
            throw new BusinessException(ErrorCode.ADMIN_DISABLED);
        }
        if (admin.roleCode() == null) {
            throw new BusinessException(ErrorCode.ADMIN_BAD_CREDENTIALS);
        }
        if (!passwordEncoder.matches(request.password(), admin.passwordHash())) {
            registerFailure(account);
            throw new BusinessException(ErrorCode.ADMIN_BAD_CREDENTIALS);
        }

        clearFailures(account);
        JwtService.TokenPair pair = jwtService.issue(JwtAudience.ADMIN, admin.id(), admin.username());
        storeRefreshToken(pair.refreshToken(), admin.id());
        accountService.updateLastLogin(admin.id());
        operationLogPublisher.publish(admin.id(), admin.username(), "登录", "登录会话", admin.username());
        return TokenPairResponse.of(pair);
    }

    public TokenPairResponse refresh(String refreshToken) {
        JwtService.JwtClaims claims = parseRefresh(refreshToken);
        String key = REFRESH_PREFIX + claims.jti();
        String storedUserId = redis.opsForValue().get(key);
        if (storedUserId == null || !storedUserId.equals(String.valueOf(claims.userId()))) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        AdminAccount admin = accountService.findById(claims.userId())
                .filter(item -> item.status() != null && item.status() == 1)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));

        redis.delete(key);
        JwtService.TokenPair pair = jwtService.issue(JwtAudience.ADMIN, admin.id(), admin.username());
        storeRefreshToken(pair.refreshToken(), admin.id());
        return TokenPairResponse.of(pair);
    }

    /** 幂等登出：黑名单访问令牌、删除刷新令牌；无效令牌不报错。 */
    public void logout(String authorizationHeader, String refreshTokenHeader) {
        String accessToken = stripBearer(authorizationHeader);
        if (accessToken != null) {
            try {
                JwtService.JwtClaims claims = jwtService.parseAccess(JwtAudience.ADMIN, accessToken);
                blacklistService.blacklist(claims.jti(), claims.expiresAt());
            } catch (Exception ignored) {
                // 令牌已失效时仍需完成本地登出
            }
        }
        if (refreshTokenHeader != null && !refreshTokenHeader.isBlank()) {
            try {
                JwtService.JwtClaims claims = jwtService.parseRefresh(JwtAudience.ADMIN, refreshTokenHeader);
                redis.delete(REFRESH_PREFIX + claims.jti());
            } catch (Exception ignored) {
                // 幂等
            }
        }
        operationLogPublisher.publishCurrent("登出", "登录会话", SecurityUtils.currentUser()
                .map(LoginUser::account)
                .orElse("未知账号"));
    }

    public AdminProfileResponse profile() {
        LoginUser user = SecurityUtils.requireUser();
        return new AdminProfileResponse(
                user.id(),
                user.account(),
                user.roleId(),
                user.roleName(),
                user.roleCode(),
                user.permissions().stream().sorted().toList());
    }

    private JwtService.JwtClaims parseRefresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        try {
            return jwtService.parseRefresh(JwtAudience.ADMIN, refreshToken);
        } catch (Exception ex) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
    }

    private void storeRefreshToken(String refreshToken, Long userId) {
        JwtService.JwtClaims claims = jwtService.parseRefresh(JwtAudience.ADMIN, refreshToken);
        long ttlSeconds = Math.max(1, Duration.between(Instant.now(), claims.expiresAt()).toSeconds());
        redis.opsForValue().set(
                REFRESH_PREFIX + claims.jti(),
                String.valueOf(userId),
                Duration.ofSeconds(ttlSeconds));
    }

    private void registerFailure(String account) {
        String failKey = FAIL_PREFIX + account;
        Long count = redis.opsForValue().increment(failKey);
        redis.expire(failKey, LOCK_DURATION);
        if (count != null && count >= MAX_FAILURES) {
            redis.opsForValue().set(LOCK_PREFIX + account, "1", LOCK_DURATION);
            redis.delete(failKey);
            throw new BusinessException(ErrorCode.ADMIN_LOCKED);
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
