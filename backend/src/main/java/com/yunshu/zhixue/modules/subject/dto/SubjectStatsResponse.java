package com.yunshu.zhixue.modules.subject.dto;

/** A-S01 学科统计卡。 */
public record SubjectStatsResponse(
        long subjectCount,
        long hasStageSubjectCount,
        long stageCount,
        long questionCount
) {
}
