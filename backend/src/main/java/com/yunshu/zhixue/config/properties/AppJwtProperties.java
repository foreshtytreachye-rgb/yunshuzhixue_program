package com.yunshu.zhixue.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** JWT 双端独立配置（D13）：两端密钥、有效期互不通用。 */
@ConfigurationProperties(prefix = "app.jwt")
public record AppJwtProperties(JwtDomain portal, JwtDomain admin) {

    public JwtDomain of(boolean portalAudience) {
        return portalAudience ? portal : admin;
    }

    public record JwtDomain(String secret, Duration accessTtl, Duration refreshTtl, String issuer) {
    }
}
