package com.yunshu.zhixue.security;

import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.stereotype.Component;

/** 权限切面：超管放行，其余按 LoginUser 装载的叶子权限码校验。 */
@Aspect
@Component
public class PermissionAspect {

    @Before("@annotation(requirePermission)")
    public void checkMethod(RequirePermission requirePermission) {
        check(requirePermission.value());
    }

    @Before("@within(requirePermission) && execution(public * *(..))")
    public void checkType(RequirePermission requirePermission) {
        check(requirePermission.value());
    }

    private void check(String permissionCode) {
        LoginUser user = SecurityUtils.currentUser()
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        if (!user.hasPermission(permissionCode)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }
}
