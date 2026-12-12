package com.yunshu.zhixue.modules.question.dto;

import java.util.List;

/**
 * 学员端题目详情（P-B04）：未登录不返回 answer/analysis（D4-2）；
 * type/tags/学科阶段名为 D4-27 增补。
 */
public record PortalQuestionDetailResponse(
        Long id,
        Integer type,
        Integer difficulty,
        String content,
        Long subjectId,
        String subjectName,
        Long stageId,
        String stageName,
        String tags,
        List<PortalQuestionOption> options,
        String answer,
        String analysis,
        boolean inWrongBook
) {
}
