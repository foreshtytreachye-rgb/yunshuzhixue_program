package com.yunshu.zhixue.modules.question.dto;

import java.util.List;

/**
 * 错题本题目视图（P-W02）：保留题目历史资产，不做上架/逻辑删除过滤（03 A7）。
 */
public record PortalWrongBookQuestionView(
        Long id,
        Integer type,
        Integer difficulty,
        String content,
        Long subjectId,
        String subjectName,
        Long stageId,
        String stageName,
        List<PortalQuestionOption> options,
        String answer,
        String analysis
) {
}
