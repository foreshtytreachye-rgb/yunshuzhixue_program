package com.yunshu.zhixue.modules.route.dto;

import java.util.List;

/** 路线卡片（A-R01）。 */
public record RouteCardResponse(
        Long id,
        String name,
        String icon,
        Long subjectId,
        String subjectName,
        String targetEducation,
        String description,
        Integer status,
        String statusLabel,
        long courseCount,
        long totalDurationMinutes,
        List<RouteCoursePreview> coursePreview
) {
}
