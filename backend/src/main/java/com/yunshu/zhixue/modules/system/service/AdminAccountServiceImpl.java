package com.yunshu.zhixue.modules.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yunshu.zhixue.modules.system.dto.AdminAccount;
import com.yunshu.zhixue.modules.system.entity.AdminUser;
import com.yunshu.zhixue.modules.system.entity.Role;
import com.yunshu.zhixue.modules.system.mapper.AdminUserMapper;
import com.yunshu.zhixue.modules.system.mapper.PermissionMapper;
import com.yunshu.zhixue.modules.system.mapper.RoleMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class AdminAccountServiceImpl implements AdminAccountService {

    private static final Logger log = LoggerFactory.getLogger(AdminAccountServiceImpl.class);
    private static final String BUILTIN_USERNAME = "admin";
    private static final String SUPER_ADMIN = "super_admin";
    private static final Pattern BCRYPT_PATTERN = Pattern.compile("^\\$2[aby]\\$\\d{2}\\$.{53}$");

    private final AdminUserMapper adminUserMapper;
    private final RoleMapper roleMapper;
    private final PermissionMapper permissionMapper;
    private final PasswordEncoder passwordEncoder;

    public AdminAccountServiceImpl(AdminUserMapper adminUserMapper,
                                   RoleMapper roleMapper,
                                   PermissionMapper permissionMapper,
                                   PasswordEncoder passwordEncoder) {
        this.adminUserMapper = adminUserMapper;
        this.roleMapper = roleMapper;
        this.permissionMapper = permissionMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public Optional<AdminAccount> findByAccount(String account) {
        String value = account == null ? "" : account.trim();
        if (value.isEmpty()) {
            return Optional.empty();
        }
        AdminUser user = adminUserMapper.selectOne(Wrappers.<AdminUser>lambdaQuery()
                .eq(AdminUser::getUsername, value)
                .last("LIMIT 1"));
        if (user == null) {
            user = adminUserMapper.selectOne(Wrappers.<AdminUser>lambdaQuery()
                    .eq(AdminUser::getMobile, value)
                    .last("LIMIT 1"));
        }
        return Optional.ofNullable(user).map(this::toAccount);
    }

    @Override
    public Optional<AdminAccount> findById(Long id) {
        return Optional.ofNullable(adminUserMapper.selectById(id)).map(this::toAccount);
    }

    @Override
    public void updateLastLogin(Long id) {
        AdminUser update = new AdminUser();
        update.setId(id);
        update.setLastLoginAt(LocalDateTime.now(ZoneOffset.UTC));
        adminUserMapper.updateById(update);
    }

    @Override
    @Transactional
    public void initializeBuiltinPassword(String rawPassword) {
        if (rawPassword == null || rawPassword.isBlank()) {
            log.warn("未配置 app.default-password，跳过内置管理员初始化；该账号在配置前无法登录");
            return;
        }
        AdminUser admin = adminUserMapper.selectOne(Wrappers.<AdminUser>lambdaQuery()
                .eq(AdminUser::getUsername, BUILTIN_USERNAME)
                .eq(AdminUser::getIsBuiltin, 1)
                .last("LIMIT 1"));
        if (admin == null) {
            log.warn("未找到内置管理员账号 {}，跳过密码初始化", BUILTIN_USERNAME);
            return;
        }
        if (admin.getPasswordHash() != null && BCRYPT_PATTERN.matcher(admin.getPasswordHash()).matches()) {
            log.debug("内置管理员密码哈希已初始化，跳过");
            return;
        }
        AdminUser update = new AdminUser();
        update.setId(admin.getId());
        update.setPasswordHash(passwordEncoder.encode(rawPassword));
        update.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        adminUserMapper.updateById(update);
        log.info("内置管理员 {} 已按 app.default-password 初始化密码哈希", BUILTIN_USERNAME);
    }

    private AdminAccount toAccount(AdminUser user) {
        Role role = user.getRoleId() == null ? null : roleMapper.selectById(user.getRoleId());
        String roleCode = role == null ? null : role.getCode();
        List<String> permissions;
        if (SUPER_ADMIN.equals(roleCode)) {
            permissions = permissionMapper.selectAllLeafCodes();
        } else if (role != null) {
            permissions = permissionMapper.selectLeafCodesByRoleId(role.getId());
        } else {
            permissions = List.of();
        }
        return new AdminAccount(
                user.getId(),
                user.getUsername(),
                user.getPasswordHash(),
                user.getStatus(),
                user.getIsBuiltin(),
                role == null ? null : role.getId(),
                role == null ? null : role.getName(),
                roleCode,
                permissions);
    }
}
