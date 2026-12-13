package com.yunshu.zhixue.modules.interview.dto;

/** P-I02 返回的面试题（不含参考答案）。 */
public record PortalInterviewQuestion(
        int order,
        Long subjectId,
        Integer difficulty,
        String content,
        String source
) {
}
