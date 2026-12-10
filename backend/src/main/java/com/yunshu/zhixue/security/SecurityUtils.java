package com.yunshu.zhixue.security;

import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

/** 当前登录用户上下文。 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static Optional<LoginUser> currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof LoginUser user) {
            return Optional.of(user);
        }
        return Optional.empty();
    }

    public static LoginUser requireUser() {
        return currentUser().orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
    }

    /** 角色管理仅超级管理员可访问。 */
    public static void requireSuperAdmin() {
        if (!requireUser().isSuperAdmin()) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }
}
