package com.yunshu.zhixue.security;

import com.yunshu.zhixue.security.JwtService.JwtClaims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;
import java.util.Set;

/**
 * JWT 认证过滤器基类：按端解析访问令牌并建立认证上下文。
 * 令牌无效/缺失时不阻断请求，交由 SecurityFilterChain 的 EntryPoint 返回 401。
 */
public abstract class AbstractJwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final JwtAudience audience;
    private final TokenBlacklistService blacklistService;

    protected AbstractJwtAuthenticationFilter(JwtService jwtService,
                                              JwtAudience audience,
                                              TokenBlacklistService blacklistService) {
        this.jwtService = jwtService;
        this.audience = audience;
        this.blacklistService = blacklistService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        bearerToken(request).ifPresent(token -> authenticate(token, request));
        filterChain.doFilter(request, response);
    }

    private void authenticate(String token, HttpServletRequest request) {
        try {
            JwtClaims claims = jwtService.parseAccess(audience, token);
            if (blacklistService.isBlacklisted(claims.jti())) {
                return;
            }
            LoginUser user = loadUser(claims);
            var authentication = new UsernamePasswordAuthenticationToken(
                    user, null, user.authorities());
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);
        } catch (Exception ex) {
            SecurityContextHolder.clearContext();
        }
    }

    /** 子类可覆写：管理端需在每次请求按 sub 装载角色与叶子权限（04 §2.8 X9）。 */
    protected LoginUser loadUser(JwtClaims claims) {
        return new LoginUser(claims.userId(), claims.account(), audience, null, null, null, Set.of());
    }

    private Optional<String> bearerToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            String token = header.substring(BEARER_PREFIX.length()).trim();
            return token.isEmpty() ? Optional.empty() : Optional.of(token);
        }
        return Optional.empty();
    }
}
