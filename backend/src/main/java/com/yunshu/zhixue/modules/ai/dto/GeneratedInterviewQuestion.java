package com.yunshu.zhixue.modules.ai.dto;

/** AI 补生成的面试题快照。 */
public record GeneratedInterviewQuestion(
        String content,
        String referenceAnswer,
        String topic,
        String tags
) {
}
