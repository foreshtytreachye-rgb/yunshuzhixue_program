package com.yunshu.zhixue.modules.stats.dto;

/**
 * A-D01 数据看板统计卡。
 *
 * <p>前 7 个字段为计数，{@code interviewGrowthRate} 为 AI 面试次数近 7 天环比；
 * 上一周期无数据时返回 {@code null}，前端展示「较上周 —」。</p>
 */
public record DashboardOverviewResponse(
        long subjectCount,
        long subjectAddedLast30Days,
        long questionCount,
        long questionAddedThisWeek,
        long studentCount,
        long studentAddedLast7Days,
        long interviewCount,
        Double interviewGrowthRate
) {
}
