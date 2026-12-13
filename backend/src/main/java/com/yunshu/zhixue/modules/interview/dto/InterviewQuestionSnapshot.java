package com.yunshu.zhixue.modules.interview.dto;

/** Redis 面试会话中的题目快照（含参考答案，不下发给前端）。 */
public record InterviewQuestionSnapshot(
        int order,
        Long questionId,
        String questionText,
        String referenceAnswer,
        String source,
        Long subjectId,
        Integer difficulty
) {
}
