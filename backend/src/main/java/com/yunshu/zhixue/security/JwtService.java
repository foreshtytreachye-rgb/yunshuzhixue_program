package com.yunshu.zhixue.security;

import com.yunshu.zhixue.config.properties.AppJwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * JWT 签发与校验：两端独立密钥与 iss/aud（D13）。
 * 访问令牌仅携带 sub / aud / account / jti / typ；角色与权限不写入令牌（04 §2.8 X9）。
 */
@Service
public class JwtService {

    private static final String CLAIM_ACCOUNT = "account";
    private static final String CLAIM_TYPE = "typ";
    private static final String TYPE_ACCESS = "access";
    private static final String TYPE_REFRESH = "refresh";
    private static final int MIN_SECRET_BYTES = 32;

    private final AppJwtProperties properties;

    public JwtService(AppJwtProperties properties) {
        this.properties = properties;
    }

    public TokenPair issue(JwtAudience audience, Long userId, String account) {
        AppJwtProperties.JwtDomain domain = domain(audience);
        Instant now = Instant.now();
        String access = buildToken(audience, domain, userId, account, TYPE_ACCESS, now, domain.accessTtl());
        String refresh = buildToken(audience, domain, userId, account, TYPE_REFRESH, now, domain.refreshTtl());
        return new TokenPair(access, refresh,
                domain.accessTtl().toSeconds(), domain.refreshTtl().toSeconds());
    }

    public JwtClaims parseAccess(JwtAudience audience, String token) {
        return parse(audience, token, TYPE_ACCESS);
    }

    public JwtClaims parseRefresh(JwtAudience audience, String token) {
        return parse(audience, token, TYPE_REFRESH);
    }

    private String buildToken(JwtAudience audience, AppJwtProperties.JwtDomain domain,
                              Long userId, String account, String type, Instant now, Duration ttl) {
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .audience().add(audience.claim()).and()
                .claim(CLAIM_ACCOUNT, account)
                .claim(CLAIM_TYPE, type)
                .id(UUID.randomUUID().toString())
                .issuer(domain.issuer())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(key(domain.secret()))
                .compact();
    }

    private JwtClaims parse(JwtAudience audience, String token, String expectedType) {
        AppJwtProperties.JwtDomain domain = domain(audience);
        Claims claims = Jwts.parser()
                .verifyWith(key(domain.secret()))
                .requireAudience(audience.claim())
                .requireIssuer(domain.issuer())
                .build()
                .parseSignedClaims(token)
                .getPayload();

        String type = claims.get(CLAIM_TYPE, String.class);
        if (!expectedType.equals(type)) {
            throw new JwtException("令牌类型不匹配");
        }
        return new JwtClaims(
                Long.valueOf(claims.getSubject()),
                claims.get(CLAIM_ACCOUNT, String.class),
                audience,
                claims.getId(),
                type,
                claims.getExpiration().toInstant());
    }

    private AppJwtProperties.JwtDomain domain(JwtAudience audience) {
        return audience == JwtAudience.PORTAL ? properties.portal() : properties.admin();
    }

    private SecretKey key(String secret) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT 密钥缺失或长度不足 32 字节，请检查环境变量配置");
        }
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public record TokenPair(String accessToken, String refreshToken,
                            long accessExpiresIn, long refreshExpiresIn) {
    }

    public record JwtClaims(Long userId, String account, JwtAudience audience,
                            String jti, String tokenType, Instant expiresAt) {
    }
}
