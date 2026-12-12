package com.yunshu.zhixue.modules.study.dto;

/** P-P02 单题作答。 */
public record PortalPracticeAnswerItem(
        Long questionId,
        String answer,
        Integer durationSeconds
) {
}
