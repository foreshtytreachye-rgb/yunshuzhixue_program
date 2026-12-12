package com.yunshu.zhixue.modules.study.dto;

/** P-P01 开始练习入参。 */
public record PortalPracticeStartRequest(
        String source,
        Long questionId,
        Long subjectId,
        Long stageId,
        Integer type,
        Integer difficulty,
        Integer count,
        Integer mode,
        String practiceId
) {
}
