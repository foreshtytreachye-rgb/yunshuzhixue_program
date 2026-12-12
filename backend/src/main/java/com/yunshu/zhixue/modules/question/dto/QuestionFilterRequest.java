package com.yunshu.zhixue.modules.question.dto;

/** 题库批量操作筛选范围（不含状态：由具体操作强制目标状态）。 */
public record QuestionFilterRequest(
        String keyword,
        Long subjectId,
        Long stageId,
        Integer type,
        Integer difficulty
) {
}
