package com.yunshu.zhixue.modules.interview.dto;

/** P-I03 一轮对话结果：AI 过渡语 + 追问/下一主问题/结束（不含评分）。 */
public record PortalInterviewTurnResponse(
        String action,
        String reply,
        PortalInterviewTurnQuestion question,
        int answeredMain,
        int questionCount,
        boolean completed,
        boolean degraded
) {
}
