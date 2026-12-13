package com.yunshu.zhixue.modules.interview.dto;

/** Redis 会话中的剩余主问题题池项（含参考答案，仅服务端使用）。 */
public record InterviewPoolQuestionSnapshot(
        Long questionId,
        String content,
        String referenceAnswer,
        String source,
        String topic,
        String tags
) {
}
