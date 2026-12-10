package com.yunshu.zhixue.modules.system.service;

import com.yunshu.zhixue.modules.system.dto.AdminAccount;
import com.yunshu.zhixue.security.AdminIdentityProvider;
import com.yunshu.zhixue.security.JwtAudience;
import com.yunshu.zhixue.security.LoginUser;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.Optional;

/** 管理端身份装载实现：账号禁用/删除时返回空，过滤器据此返回 401。 */
@Component
public class AdminIdentityProviderImpl implements AdminIdentityProvider {

    private final AdminAccountService accountService;

    public AdminIdentityProviderImpl(AdminAccountService accountService) {
        this.accountService = accountService;
    }

    @Override
    public Optional<LoginUser> load(Long adminUserId) {
        return accountService.findById(adminUserId)
                .filter(account -> account.status() != null && account.status() == 1)
                .filter(account -> account.roleCode() != null)
                .map(this::toLoginUser);
    }

    private LoginUser toLoginUser(AdminAccount account) {
        return new LoginUser(
                account.id(),
                account.username(),
                JwtAudience.ADMIN,
                account.roleId(),
                account.roleName(),
                account.roleCode(),
                new LinkedHashSet<>(account.permissions()));
    }
}
