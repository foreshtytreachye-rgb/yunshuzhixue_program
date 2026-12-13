package com.yunshu.zhixue.modules.interview.dto;

/** 已问出的一道主问题。 */
public record InterviewMainQuestion(
        int order,
        Long questionId,
        String content,
        String referenceAnswer,
        String source
) {
}
