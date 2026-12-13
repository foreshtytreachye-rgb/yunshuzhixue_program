package com.yunshu.zhixue.modules.interview.dto;

/** 完整面试对话中的一轮（落库 transcript_json / P-I05 回放）。 */
public record InterviewTranscriptTurn(
        String role,
        String type,
        String content,
        Integer mainOrder,
        Long questionId,
        String source,
        Integer durationSeconds,
        String time
) {
}
