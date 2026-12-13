package com.yunshu.zhixue.modules.ai.dto;

import java.util.List;

/** 面试逐题评分结果。 */
public record InterviewAnswerGrade(
        double score,
        String feedback,
        boolean degraded,
        List<String> referencePoints
) {
}
