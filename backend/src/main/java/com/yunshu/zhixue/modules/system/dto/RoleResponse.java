package com.yunshu.zhixue.modules.system.dto;

import java.util.List;

/** A-L01 角色卡片。 */
public record RoleResponse(
        Long id,
        String name,
        String code,
        String description,
        long userCount,
        boolean isSuperAdmin,
        List<String> permissions
) {
}
