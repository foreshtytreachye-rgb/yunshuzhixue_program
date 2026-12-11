package com.yunshu.zhixue.modules.question.dto;

/** 题目选项（详情）。 */
public record QuestionOptionResponse(
        String key,
        String text,
        boolean correct,
        Integer sortOrder
) {
}
