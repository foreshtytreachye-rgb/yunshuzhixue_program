package com.yunshu.zhixue.modules.subject.dto;

/** A-S02 学科卡片内的阶段项（管理端返回全部未删除阶段）。 */
public record StageResponse(
        Long id,
        String name,
        String icon,
        Integer sortOrder,
        Integer status,
        long questionCount
) {
}
