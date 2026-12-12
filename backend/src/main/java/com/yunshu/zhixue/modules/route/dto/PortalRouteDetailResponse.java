package com.yunshu.zhixue.modules.route.dto;

import java.util.List;

/** 学员端路线详情（P-R02）。 */
public record PortalRouteDetailResponse(
        Long id,
        String name,
        Long subjectId,
        String targetEducation,
        String description,
        List<PortalRouteCourseItem> courses
) {
}
