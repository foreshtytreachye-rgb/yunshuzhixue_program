package com.yunshu.zhixue.modules.route.dto;

import java.util.List;

/** 路线详情 + 课程管理表格（A-R06）。 */
public record RouteDetailResponse(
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
        List<RouteCoursePreview> coursePreview,
        List<RouteCourseDetail> courses
) {
}
