package com.yunshu.zhixue.modules.ai.dto;

/** AI 面试官对当前轮次的决策：过渡语 + 追问/下一主问题/结束。 */
public record InterviewTurnDecision(
        String reply,
        String action,
        Integer questionIndex,
        String followUpQuestion,
        boolean degraded
) {
    public static final String ACTION_FOLLOW_UP = "follow_up";
    public static final String ACTION_NEXT_QUESTION = "next_question";
    public static final String ACTION_FINISH = "finish";
}
