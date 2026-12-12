package com.yunshu.zhixue.modules.study.service;

/** 判分完成后的落库入参。 */
public record GradedAnswer(
        Long questionId,
        boolean correct,
        String rawAnswer,
        Integer durationSeconds
) {
}
