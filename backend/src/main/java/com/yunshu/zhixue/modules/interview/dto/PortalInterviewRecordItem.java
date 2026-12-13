package com.yunshu.zhixue.modules.interview.dto;

import java.time.LocalDateTime;

/** P-I07 面试记录项。 */
public record PortalInterviewRecordItem(
        Long recordId,
        Long reportId,
        Long subjectId,
        String subjectName,
        Integer difficulty,
        int questionCount,
        Double overallScore,
        Integer totalDuration,
        LocalDateTime completedAt,
        boolean hasReport
) {
}
