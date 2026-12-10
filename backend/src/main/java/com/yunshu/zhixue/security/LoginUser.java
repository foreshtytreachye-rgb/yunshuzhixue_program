package com.yunshu.zhixue.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 当前登录用户（令牌精简，权限由服务端按请求装载 —— 04 §2.8 X9）。
 */
public record LoginUser(
        Long id,
        String account,
        JwtAudience audience,
        Long roleId,
        String roleName,
        String roleCode,
        Set<String> permissions
) {

    public static final String ROLE_SUPER_ADMIN = "super_admin";

    public boolean isSuperAdmin() {
        return ROLE_SUPER_ADMIN.equals(roleCode);
    }

    public boolean hasPermission(String permissionCode) {
        return isSuperAdmin() || permissions.contains(permissionCode);
    }

    public Collection<? extends GrantedAuthority> authorities() {
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_" + audience.name()));
        if (roleCode != null && !roleCode.isBlank()) {
            authorities.add(new SimpleGrantedAuthority("ROLE_" + roleCode.toUpperCase(Locale.ROOT)));
        }
        permissions.forEach(code -> authorities.add(new SimpleGrantedAuthority(code)));
        return authorities;
    }
}
