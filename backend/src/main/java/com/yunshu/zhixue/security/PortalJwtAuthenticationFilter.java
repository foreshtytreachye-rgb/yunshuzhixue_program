package com.yunshu.zhixue.security;

import com.yunshu.zhixue.security.JwtService.JwtClaims;
import org.springframework.stereotype.Component;

/** 学员端 JWT 过滤器（aud: portal）：按 sub 回查学员状态（禁用/删除即时生效）。 */
@Component
public class PortalJwtAuthenticationFilter extends AbstractJwtAuthenticationFilter {

    private final PortalIdentityProvider identityProvider;

    public PortalJwtAuthenticationFilter(JwtService jwtService,
                                         TokenBlacklistService blacklistService,
                                         PortalIdentityProvider identityProvider) {
        super(jwtService, JwtAudience.PORTAL, blacklistService);
        this.identityProvider = identityProvider;
    }

    @Override
    protected LoginUser loadUser(JwtClaims claims) {
        return identityProvider.load(claims.userId())
                .orElseThrow(() -> new IllegalStateException("学员不存在或已禁用"));
    }
}
