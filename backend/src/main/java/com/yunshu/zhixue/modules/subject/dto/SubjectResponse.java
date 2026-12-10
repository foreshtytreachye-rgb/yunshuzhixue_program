package com.yunshu.zhixue.modules.subject.dto;

import java.util.List;

/** A-S02 学科卡片。 */
public record SubjectResponse(
        Long id,
        String name,
        String icon,
        String description,
        String themeColor,
        Integer sortOrder,
        long courseCount,
        long routeCount,
        long questionCount,
        List<StageResponse> stages
) {
}
