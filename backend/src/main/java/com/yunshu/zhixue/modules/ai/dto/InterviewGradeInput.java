package com.yunshu.zhixue.modules.ai.dto;

/** 批量评分入参：一道已问主问题及其回答。 */
public record InterviewGradeInput(
        int order,
        String question,
        String referenceAnswer,
        String studentAnswer
) {
}
