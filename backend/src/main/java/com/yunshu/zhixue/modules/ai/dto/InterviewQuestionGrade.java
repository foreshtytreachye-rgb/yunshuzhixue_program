package com.yunshu.zhixue.modules.ai.dto;

import java.util.List;

/** 结束面试时批量评分得到的单道主问题得分。 */
public record InterviewQuestionGrade(
        int order,
        double score,
        String feedback,
        boolean degraded,
        List<String> referencePoints
) {
}
