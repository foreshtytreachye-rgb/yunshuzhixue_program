package com.yunshu.zhixue.modules.auth.dto;

import java.util.List;

/** A-A04 当前管理员信息（04 §5.1）。 */
public record AdminProfileResponse(
        Long id,
        String account,
        Long roleId,
        String roleName,
        String roleCode,
        List<String> permissions
) {
}
