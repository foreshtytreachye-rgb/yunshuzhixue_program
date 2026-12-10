package com.yunshu.zhixue.modules.system.dto;

import java.util.List;

/** A-L04 权限树分组。 */
public record PermissionGroupResponse(
        Long id,
        String name,
        String code,
        List<PermissionLeafResponse> permissions
) {
}
