package com.yunshu.zhixue.modules.interview.dto;

/** P-I03 next 事件中的下一轮问题（主问题或追问）。 */
public record PortalInterviewTurnQuestion(
        String type,
        Integer order,
        Long questionId,
        String content,
        String source
) {
}
