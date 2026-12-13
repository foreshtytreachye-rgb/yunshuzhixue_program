package com.yunshu.zhixue.modules.ai.dto;

/** 报告生成用的单题问答与得分。 */
public record InterviewAnswerItem(
        int order,
        String question,
        String referenceAnswer,
        String studentAnswer,
        double score,
        String feedback
) {
}
