package com.yunshu.zhixue.modules.interview.dto;

import com.yunshu.zhixue.modules.ai.dto.InterviewDimension;
import com.yunshu.zhixue.modules.ai.dto.InterviewImproveCard;
import com.yunshu.zhixue.modules.ai.dto.InterviewStrength;
import com.yunshu.zhixue.modules.ai.dto.InterviewWeakness;

import java.time.LocalDateTime;
import java.util.List;

/** P-I05 / P-I06 面试报告详情。 */
public record PortalInterviewReportResponse(
        Long reportId,
        Long recordId,
        Long subjectId,
        String subjectName,
        Integer difficulty,
        int questionCount,
        double overallScore,
        Integer totalDuration,
        LocalDateTime completedAt,
        Double trendDelta,
        List<InterviewDimension> dimensions,
        List<InterviewStrength> strengths,
        List<InterviewWeakness> weaknesses,
        List<String> suggestions,
        List<InterviewImproveCard> improveCards,
        List<PortalInterviewQuestionReview> questionReviews,
        List<InterviewTranscriptTurn> transcript,
        int aiCoverage,
        boolean degraded
) {
}
