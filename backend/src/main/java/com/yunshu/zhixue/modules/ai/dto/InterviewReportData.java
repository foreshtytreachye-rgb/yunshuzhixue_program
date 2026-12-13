package com.yunshu.zhixue.modules.ai.dto;

import java.util.List;

/** 面试报告的结构化内容（AI 或规则降级生成）。 */
public record InterviewReportData(
        List<InterviewDimension> dimensions,
        List<InterviewStrength> strengths,
        List<InterviewWeakness> weaknesses,
        List<String> suggestions,
        List<InterviewImproveCard> improveCards,
        boolean degraded
) {
}
