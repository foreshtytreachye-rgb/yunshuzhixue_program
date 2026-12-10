package com.yunshu.zhixue.modules.system.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 后台用户详情 + 最近操作（A-M08）。 */
public record UserDetailResponse(
        Long id,
        String username,
        String mobile,
        String email,
        Long roleId,
        String roleName,
        String roleCode,
        Integer status,
        Integer isBuiltin,
        LocalDateTime lastLoginAt,
        LocalDateTime createdAt,
        String avatarUrl,
        List<RecentOperationResponse> recentOperations
) {
}
