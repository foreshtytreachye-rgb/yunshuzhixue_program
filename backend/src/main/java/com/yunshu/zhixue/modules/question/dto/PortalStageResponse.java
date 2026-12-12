package com.yunshu.zhixue.modules.question.dto;

/** 学员端题库阶段（P-B02，D4-27 增补 icon）。 */
public record PortalStageResponse(
        Long id,
        String name,
        String icon,
        long questionCount,
        Integer sortOrder
) {
}
