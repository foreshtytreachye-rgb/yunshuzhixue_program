package com.yunshu.zhixue.modules.question.dto;

/** 学员端题库学科（P-B01，D4-27 增补 icon/themeColor）。 */
public record PortalSubjectResponse(
        Long id,
        String name,
        String description,
        String icon,
        String themeColor,
        long stageCount,
        Integer sortOrder
) {
}
