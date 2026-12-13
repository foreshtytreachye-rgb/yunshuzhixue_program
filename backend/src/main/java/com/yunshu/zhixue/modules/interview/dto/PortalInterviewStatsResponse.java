package com.yunshu.zhixue.modules.interview.dto;

/** P-I08 面试统计。 */
public record PortalInterviewStatsResponse(
        long interviewTotal,
        Double avgScore,
        Double maxScore,
        long totalDuration
) {
}
