package com.yunshu.zhixue.security;

import com.yunshu.zhixue.security.JwtService.JwtClaims;
import org.springframework.stereotype.Component;

/** 管理端 JWT 过滤器（aud: admin）：按 sub 装载账号状态、角色与叶子权限（X9）。 */
@Component
public class AdminJwtAuthenticationFilter extends AbstractJwtAuthenticationFilter {

    private final AdminIdentityProvider identityProvider;

    public AdminJwtAuthenticationFilter(JwtService jwtService,
                                        TokenBlacklistService blacklistService,
                                        AdminIdentityProvider identityProvider) {
        super(jwtService, JwtAudience.ADMIN, blacklistService);
        this.identityProvider = identityProvider;
    }

    @Override
    protected LoginUser loadUser(JwtClaims claims) {
        return identityProvider.load(claims.userId())
                .orElseThrow(() -> new IllegalStateException("后台账号不存在或已禁用"));
    }
}
