package com.yunshu.zhixue.modules.route.dto;

import java.time.LocalDateTime;

/** 学员端路线摘要（P-R01：学科节点内的路线 Tab）。 */
public record PortalRouteSummary(
        Long id,
        String name,
        String targetEducation,
        String description,
        long courseCount,
        long completedCourseCount,
        int progress,
        LocalDateTime lastCompletedAt
) {
}
