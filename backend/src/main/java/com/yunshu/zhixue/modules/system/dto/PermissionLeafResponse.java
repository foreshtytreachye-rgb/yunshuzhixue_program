package com.yunshu.zhixue.modules.system.dto;

/** A-L04 权限树叶子。 */
public record PermissionLeafResponse(
        Long id,
        String name,
        String code,
        boolean checked
) {
}
