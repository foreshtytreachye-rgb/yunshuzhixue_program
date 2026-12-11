package com.yunshu.zhixue.modules.question.dto;

import java.time.LocalDateTime;

/** 题目列表行（A-Q02）。 */
public record QuestionRowResponse(
        Long id,
        String content,
        String tags,
        Integer type,
        Integer difficulty,
        Integer status,
        Long stageId,
        String stageName,
        Long subjectId,
        String subjectName,
        LocalDateTime createdAt
) {
}
