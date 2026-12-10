package com.yunshu.zhixue.modules.system.dto;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/** A-L05 保存角色权限（叶子 id 全量覆盖）。 */
public record RolePermissionUpdateRequest(
        @NotNull(message = "permissionIds 不能为空")
        List<Long> permissionIds
) {
}
