package com.yunshu.zhixue.modules.ai.dto;

import java.util.List;

/** 面试报告生成入参。 */
public record InterviewReportInput(
        String subjectName,
        int difficulty,
        double overallScore,
        List<InterviewAnswerItem> answers,
        String transcriptText
) {
}
