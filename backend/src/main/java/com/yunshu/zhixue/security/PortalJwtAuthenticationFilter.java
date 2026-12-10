package com.yunshu.zhixue.security;

import org.springframework.stereotype.Component;

/** 学员端 JWT 过滤器（aud: portal）。 */
@Component
public class PortalJwtAuthenticationFilter extends AbstractJwtAuthenticationFilter {

    public PortalJwtAuthenticationFilter(JwtService jwtService, TokenBlacklistService blacklistService) {
        super(jwtService, JwtAudience.PORTAL, blacklistService);
    }
}
