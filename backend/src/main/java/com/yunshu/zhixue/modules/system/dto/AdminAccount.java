package com.yunshu.zhixue.modules.system.dto;

import java.util.List;

/** 后台账号与角色权限快照（供认证与身份装载复用）。 */
public record AdminAccount(
        Long id,
        String username,
        String passwordHash,
        Integer status,
        Integer isBuiltin,
        Long roleId,
        String roleName,
        String roleCode,
        List<String> permissions
) {
}
