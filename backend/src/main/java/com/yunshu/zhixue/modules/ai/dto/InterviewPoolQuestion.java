package com.yunshu.zhixue.modules.ai.dto;

/** 供 AI 选题的剩余题池项。 */
public record InterviewPoolQuestion(int index, String content, String topic, String tags) {
}
